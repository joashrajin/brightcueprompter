package com.brightcue.teleprompter.data

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptDocumentParserTest {

    @Test
    fun parseDocx_extractsParagraphsBreaksAndStageCues() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:r><w:t>Welcome to BrightCue.</w:t></w:r>
                </w:p>
                <w:p>
                  <w:r><w:t>[PAUSE]</w:t></w:r>
                  <w:r><w:br/></w:r>
                  <w:r><w:t>Keep your pace calm and steady.</w:t></w:r>
                </w:p>
                <w:p>
                  <w:r><w:instrText>HYPERLINK "https://example.com"</w:instrText></w:r>
                  <w:r><w:t>Thank you for watching.</w:t></w:r>
                </w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val docxBytes = buildZip(mapOf("word/document.xml" to xml.toByteArray(Charsets.UTF_8)))
        val result = ScriptDocumentParser.parseBytes(
            bytes = docxBytes,
            fileName = "Keynote Draft.docx",
            mimeType = ScriptDocumentParser.MIME_DOCX
        )

        assertNotNull(result)
        assertEquals(DocumentFormat.DOCX, result!!.format)
        assertEquals("Keynote Draft", result.title)
        assertEquals(
            "Welcome to BrightCue.\n\n[PAUSE]\nKeep your pace calm and steady.\n\nThank you for watching.",
            result.body
        )
    }

    @Test
    fun parseDocx_detectsZipMagicEvenWithOctetStreamAndNoExtension() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>First teleprompter line.</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val docxBytes = buildZip(mapOf("word/document.xml" to xml.toByteArray(Charsets.UTF_8)))
        val result = ScriptDocumentParser.parseBytes(
            bytes = docxBytes,
            fileName = "document",
            mimeType = "application/octet-stream"
        )

        assertNotNull(result)
        assertEquals(DocumentFormat.DOCX, result!!.format)
        assertEquals("First teleprompter line.", result.body)
    }

    @Test
    fun parseMarkdown_stripsFormattingAndFrontmatterWhilePreservingCues() {
        val md = """
            ---
            title: Ignored Frontmatter
            author: Host
            ---
            # Product Launch Opening

            > Read with **warm** confidence and *clear* pacing.

            [PAUSE]

            - Welcome everyone to [BrightCue](https://brightcue.app).
            - Remember to smile [BEAT] before the demo.
            - Check `teleprompter_v2` cues.

            ![Stage cue diagram](https://example.com/diagram.png)
        """.trimIndent()

        val result = ScriptDocumentParser.parseBytes(
            bytes = md.toByteArray(Charsets.UTF_8),
            fileName = null,
            mimeType = ScriptDocumentParser.MIME_MARKDOWN
        )

        assertNotNull(result)
        assertEquals(DocumentFormat.MARKDOWN, result!!.format)
        assertEquals("Product Launch Opening", result.title)
        assertTrue(result.body.contains("[PAUSE]"))
        assertTrue(result.body.contains("[BEAT]"))
        assertTrue(result.body.contains("Read with warm confidence and clear pacing."))
        assertTrue(result.body.contains("Welcome everyone to BrightCue."))
        assertTrue(result.body.contains("Check teleprompter_v2 cues."))
        assertTrue(!result.body.contains("Ignored Frontmatter"))
        assertTrue(!result.body.contains("https://brightcue.app"))
    }

    @Test
    fun parsePlainText_normalizesBomAndCrlf() {
        val raw = "\uFEFFLine one.\r\n\r\n[PAUSE]\r\n\r\n\r\nLine two.   \r\n"
        val result = ScriptDocumentParser.parseBytes(
            bytes = raw.toByteArray(Charsets.UTF_8),
            fileName = "Intro.txt",
            mimeType = ScriptDocumentParser.MIME_PLAIN_TEXT
        )

        assertNotNull(result)
        assertEquals(DocumentFormat.PLAIN_TEXT, result!!.format)
        assertEquals("Intro", result.title)
        assertEquals("Line one.\n\n[PAUSE]\n\nLine two.", result.body)
    }

    @Test
    fun parseBytes_rejectsPdfBinaryAndNulBytes() {
        val pdfBytes = "%PDF-1.7\n1 0 obj\n<<>>".toByteArray(Charsets.US_ASCII)
        assertNull(ScriptDocumentParser.parseBytes(pdfBytes, "script.pdf", "application/pdf"))

        val binaryWithNul = byteArrayOf(0x41, 0x00, 0x42, 0x43)
        assertNull(ScriptDocumentParser.parseBytes(binaryWithNul, "weird.bin", "application/octet-stream"))
    }

    private fun buildZip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
