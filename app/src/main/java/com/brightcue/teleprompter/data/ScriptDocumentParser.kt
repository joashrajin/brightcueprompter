package com.brightcue.teleprompter.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.w3c.dom.Node

enum class DocumentFormat {
    DOCX,
    MARKDOWN,
    PLAIN_TEXT
}

data class ImportedScript(
    val title: String,
    val body: String,
    val format: DocumentFormat
)

object ScriptDocumentParser {

    const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    const val MIME_MARKDOWN = "text/markdown"
    const val MIME_X_MARKDOWN = "text/x-markdown"
    const val MIME_PLAIN_TEXT = "text/plain"

    private const val MAX_FILE_BYTES = 10 * 1024 * 1024
    private const val MAX_DOCX_XML_BYTES = 5 * 1024 * 1024
    private const val WORDPROCESSING_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    private val PDF_MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)

    private val FRONTMATTER_REGEX = Regex("""\A---\n[\s\S]*?\n(?:---|\.\.\.)(?:\n+|\z)""")
    private val IMAGE_REGEX = Regex("""!\[([^\]]*)\]\([^)]*\)""")
    private val INLINE_LINK_REGEX = Regex("""\[([^\]]+)\]\([^)\s]+(?:\s+"[^"]*")?\)""")
    private val REF_LINK_REGEX = Regex("""\[([^\]]+)\]\[[^\]]*\]""")
    private val REF_DEF_LINE_REGEX = Regex("""(?m)^\s{0,3}\[[^\]]+\]:\s+\S+.*$""")
    private val CODE_FENCE_LINE_REGEX = Regex("""(?m)^\s*(?:```|~~~).*$""")
    private val INLINE_CODE_REGEX = Regex("""`([^`]+)`""")
    private val ATX_HEADING_REGEX = Regex("""(?m)^#{1,6}[ \t]+(.+?)[ \t]*#*$""")
    private val SETEXT_UNDERLINE_REGEX = Regex("""(?m)^[ \t]*(?:={2,}|-{2,})[ \t]*$""")
    private val HORIZONTAL_RULE_REGEX = Regex("""(?m)^[ \t]*(?:([-*_])(?:[ \t]*\1){2,})[ \t]*$""")
    private val BLOCKQUOTE_PREFIX_REGEX = Regex("""(?m)^(?:[ \t]*>[ \t]?)+""")
    private val TASK_LIST_PREFIX_REGEX = Regex("""(?m)^[ \t]*[-*+][ \t]+\[[ xX]\][ \t]+""")
    private val BULLET_LIST_PREFIX_REGEX = Regex("""(?m)^[ \t]*[-*+][ \t]+""")
    private val ORDERED_LIST_PREFIX_REGEX = Regex("""(?m)^[ \t]*\d+[.)][ \t]+""")
    private val BOLD_ASTERISK_REGEX = Regex("""\*\*(.+?)\*\*""")
    private val BOLD_UNDERSCORE_REGEX = Regex("""(?<!\w)__(.+?)__(?!\w)""")
    private val STRIKE_REGEX = Regex("""~~(.+?)~~""")
    private val ITALIC_ASTERISK_REGEX = Regex("""(?<!\*)\*([^*\n]+?)\*(?!\*)""")
    private val ITALIC_UNDERSCORE_REGEX = Regex("""(?<!\w)_([^_\n]+?)_(?!\w)""")
    private val MULTI_BLANK_LINES_REGEX = Regex("""\n{3,}""")

    /** Returns null for any file that cannot be opened, read, or understood. */
    suspend fun parseUri(context: Context, uri: Uri): ImportedScript? = withContext(Dispatchers.IO) {
        runCatching { readAndParse(context, uri) }.getOrNull()
    }

    private fun readAndParse(context: Context, uri: Uri): ImportedScript? {
        val resolver = context.contentResolver
        val displayName = resolveDisplayName(context, uri)
        val mimeType = resolver.getType(uri)
        val bytes = resolver.openInputStream(uri)?.use { input ->
            readBoundedBytes(input, MAX_FILE_BYTES)
        } ?: return null

        return parseBytes(
            bytes = bytes,
            fileName = displayName ?: uri.lastPathSegment,
            mimeType = mimeType
        )
    }

    fun parseBytes(
        bytes: ByteArray,
        fileName: String? = null,
        mimeType: String? = null
    ): ImportedScript? {
        if (bytes.isEmpty()) return null

        val lowerName = fileName?.trim()?.lowercase().orEmpty()
        val lowerMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val isZip = startsWith(bytes, ZIP_MAGIC)

        if (isZip) {
            // A truncated or damaged archive throws while being unzipped.
            return runCatching { parseDocx(bytes, fileName) }.getOrNull()
        }
        if (lowerMime == MIME_DOCX || lowerName.endsWith(".docx")) {
            return null
        }

        if (startsWith(bytes, PDF_MAGIC) || containsNulByte(bytes)) {
            return null
        }

        val rawText = bytes.toString(Charsets.UTF_8)
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        val isMarkdown = lowerMime == MIME_MARKDOWN ||
            lowerMime == MIME_X_MARKDOWN ||
            lowerName.endsWith(".md") ||
            lowerName.endsWith(".markdown")

        val baseTitle = deriveTitleFromFileName(fileName)

        return if (isMarkdown) {
            val (headingTitle, cleanedBody) = cleanMarkdown(rawText)
            if (cleanedBody.isBlank()) return null
            val title = baseTitle.ifBlank { headingTitle }.ifBlank { deriveTitleFromBody(cleanedBody) }
            ImportedScript(title = title, body = cleanedBody, format = DocumentFormat.MARKDOWN)
        } else {
            val cleanedBody = cleanPlainText(rawText)
            if (cleanedBody.isBlank()) return null
            val title = baseTitle.ifBlank { deriveTitleFromBody(cleanedBody) }
            ImportedScript(title = title, body = cleanedBody, format = DocumentFormat.PLAIN_TEXT)
        }
    }

    private fun parseDocx(bytes: ByteArray, fileName: String?): ImportedScript? {
        val documentXmlBytes = extractWordDocumentXml(bytes) ?: return null
        val paragraphs = extractDocxParagraphs(documentXmlBytes) ?: return null
        val body = paragraphs
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
            .trim()
        if (body.isBlank()) return null

        val title = deriveTitleFromFileName(fileName).ifBlank { deriveTitleFromBody(body) }
        return ImportedScript(
            title = title,
            body = body,
            format = DocumentFormat.DOCX
        )
    }

    private fun extractWordDocumentXml(bytes: ByteArray): ByteArray? {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.equals("word/document.xml", ignoreCase = true)) {
                    return readBoundedBytes(zip, MAX_DOCX_XML_BYTES)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return null
    }

    private fun extractDocxParagraphs(xmlBytes: ByteArray): List<String>? {
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val document = factory.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
            val bodyElements = document.getElementsByTagNameNS(WORDPROCESSING_NS, "p")
            val paragraphs = mutableListOf<String>()
            if (bodyElements.length > 0) {
                for (i in 0 until bodyElements.length) {
                    val element = bodyElements.item(i) as? Element ?: continue
                    val sb = StringBuilder()
                    appendWordParagraphText(element, sb)
                    paragraphs += sb.toString()
                }
            } else {
                val fallbackElements = document.getElementsByTagName("w:p")
                for (i in 0 until fallbackElements.length) {
                    val element = fallbackElements.item(i) as? Element ?: continue
                    val sb = StringBuilder()
                    appendWordParagraphText(element, sb)
                    paragraphs += sb.toString()
                }
            }
            paragraphs
        }.getOrNull()
    }

    private fun appendWordParagraphText(node: Node, out: StringBuilder) {
        if (node.nodeType == Node.ELEMENT_NODE) {
            val local = node.localName ?: node.nodeName.substringAfter(':')
            when (local) {
                "instrText", "delText" -> return
                "tab" -> {
                    out.append("    ")
                    return
                }
                "br", "cr" -> {
                    out.append('\n')
                    return
                }
                "t" -> {
                    out.append(node.textContent.orEmpty())
                    return
                }
            }
        }
        val children = node.childNodes
        for (i in 0 until children.length) {
            appendWordParagraphText(children.item(i), out)
        }
    }

    internal fun cleanMarkdown(raw: String): Pair<String, String> {
        var text = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        text = FRONTMATTER_REGEX.replace(text, "")

        val headingTitle = ATX_HEADING_REGEX.find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

        text = IMAGE_REGEX.replace(text) { match -> match.groupValues[1].trim() }
        text = INLINE_LINK_REGEX.replace(text) { match -> match.groupValues[1] }
        text = REF_LINK_REGEX.replace(text) { match -> match.groupValues[1] }
        text = REF_DEF_LINE_REGEX.replace(text, "")
        text = CODE_FENCE_LINE_REGEX.replace(text, "")
        text = INLINE_CODE_REGEX.replace(text) { match -> match.groupValues[1] }
        text = ATX_HEADING_REGEX.replace(text) { match -> match.groupValues[1].trim() }
        text = SETEXT_UNDERLINE_REGEX.replace(text, "")
        text = HORIZONTAL_RULE_REGEX.replace(text, "")
        text = BLOCKQUOTE_PREFIX_REGEX.replace(text, "")
        text = TASK_LIST_PREFIX_REGEX.replace(text, "")
        text = BULLET_LIST_PREFIX_REGEX.replace(text, "")
        text = ORDERED_LIST_PREFIX_REGEX.replace(text, "")
        text = BOLD_ASTERISK_REGEX.replace(text) { match -> match.groupValues[1] }
        text = BOLD_UNDERSCORE_REGEX.replace(text) { match -> match.groupValues[1] }
        text = STRIKE_REGEX.replace(text) { match -> match.groupValues[1] }
        text = ITALIC_ASTERISK_REGEX.replace(text) { match -> match.groupValues[1] }
        text = ITALIC_UNDERSCORE_REGEX.replace(text) { match -> match.groupValues[1] }

        val cleaned = text
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .let { MULTI_BLANK_LINES_REGEX.replace(it, "\n\n") }
            .trim()

        return headingTitle to cleaned
    }

    internal fun cleanPlainText(raw: String): String {
        return raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .let { MULTI_BLANK_LINES_REGEX.replace(it, "\n\n") }
            .trim()
    }

    private fun deriveTitleFromFileName(fileName: String?): String {
        val raw = fileName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.trim()
            .orEmpty()
        if (raw.isBlank()) return ""
        val lower = raw.lowercase()
        val stripped = when {
            lower.endsWith(".markdown") -> raw.dropLast(".markdown".length)
            lower.endsWith(".docx") -> raw.dropLast(".docx".length)
            lower.endsWith(".txt") -> raw.dropLast(".txt".length)
            lower.endsWith(".md") -> raw.dropLast(".md".length)
            else -> raw.substringBeforeLast('.', raw)
        }
        return stripped.trim()
    }

    private fun deriveTitleFromBody(body: String): String {
        val firstLine = body.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
        return if (firstLine.isBlank()) {
            "Imported script"
        } else {
            firstLine.take(64).trimEnd('.', ',', ':', ';', ' ')
                .ifBlank { "Imported script" }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun startsWith(bytes: ByteArray, prefix: ByteArray): Boolean {
        if (bytes.size < prefix.size) return false
        for (i in prefix.indices) {
            if (bytes[i] != prefix[i]) return false
        }
        return true
    }

    private fun containsNulByte(bytes: ByteArray): Boolean {
        for (b in bytes) {
            if (b == 0.toByte()) return true
        }
        return false
    }
}
