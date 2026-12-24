package com.anwaa.catchapp

import com.anwaa.catchapp.data.BackupCrypto
import com.anwaa.catchapp.data.KeepImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ExtraTest {
    @Test
    fun keepImport_parsesTitleBodyAndChecklist() {
        val html = """
            <html><head><title>Weekend errands</title></head><body>
            <div class="content">Oats &amp; dates<br><ul class="checklist"><li class="checked">Call the plumber</li><li class="unchecked">Buy coffee</li></ul></div>
            </body></html>
        """.trimIndent()
        val parsed = KeepImporter.parseKeepHtml(html)
        assertNotNull(parsed)
        assertEquals("Weekend errands", parsed!!.first)
        assertTrue(parsed.second.contains("Oats & dates"))
        assertTrue(parsed.second.contains("[x] Call the plumber"))
        assertTrue(parsed.second.contains("[ ] Buy coffee"))
    }

    @Test
    fun keepImport_fallsBackToFirstLineWhenTitleIsGeneric() {
        val html = """<html><head><title>Note</title></head><body><div class="content">Call the dentist<br>Ask about Friday</div></body></html>"""
        val parsed = KeepImporter.parseKeepHtml(html)
        assertNotNull(parsed)
        assertEquals("Call the dentist", parsed!!.first)
        assertEquals("Call the dentist\nAsk about Friday", parsed.second)
    }

    @Test
    fun keepImport_ignoresEmptyNote() {
        val html = """<html><head><title></title></head><body><div class="content">   </div></body></html>"""
        assertNull(KeepImporter.parseKeepHtml(html))
    }

    @Test
    fun backupCrypto_roundTripAndWrongPassphrase() {
        val plain = "this is a zip replacement payload".repeat(50).toByteArray()
        val out = ByteArrayOutputStream()
        BackupCrypto.wrapForEncryption(out, "correct horse").use { it.write(plain) }
        val encrypted = out.toByteArray()
        assertFalse(encrypted.toString(Charsets.UTF_8).contains("zip replacement"))

        val decryptedStream = BackupCrypto.wrapForDecryption(BufferedInputStream(ByteArrayInputStream(encrypted)), "correct horse")
        val decrypted = decryptedStream.use { it.readBytes() }
        assertTrue(plain.contentEquals(decrypted))

        val wrong = runCatching {
            BackupCrypto.wrapForDecryption(BufferedInputStream(ByteArrayInputStream(encrypted)), "wrong pass").use { it.readBytes() }
        }
        assertTrue(wrong.isFailure)

        val missing = runCatching {
            BackupCrypto.wrapForDecryption(BufferedInputStream(ByteArrayInputStream(encrypted)), null)
        }
        assertTrue(missing.isFailure)
    }

    @Test
    fun backupCrypto_plainZipPassesThrough() {
        val plain = ByteArray(64) { it.toByte() }
        val input = BufferedInputStream(ByteArrayInputStream(plain))
        assertFalse(BackupCrypto.isEncrypted(input))
        val output = BackupCrypto.wrapForDecryption(input, null)
        assertTrue(plain.contentEquals(output.readBytes()))
    }
}
