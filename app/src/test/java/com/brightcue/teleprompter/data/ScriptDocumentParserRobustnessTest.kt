package com.brightcue.teleprompter.data

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertNull
import org.junit.Test

class ScriptDocumentParserRobustnessTest {

    private fun docx(): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            val text = (1..2000).joinToString("") { "<w:p><w:r><w:t>line $it</w:t></w:r></w:p>" }
            zip.write(
                ("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
                    "<w:body>$text</w:body></w:document>").toByteArray()
            )
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    @Test
    fun truncatedDocxIsRejectedInsteadOfThrowing() {
        val full = docx()
        assertNull(ScriptDocumentParser.parseBytes(full.copyOf(full.size / 2), "cut.docx"))
    }

    @Test
    fun corruptZipHeaderIsRejectedInsteadOfThrowing() {
        val bytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + ByteArray(64) { 0x7F }
        assertNull(ScriptDocumentParser.parseBytes(bytes, "bad.docx"))
    }
}
