package com.anwaa.catchapp.data

import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional passphrase encryption for backup files.
 * Format: "CATCHBK1" + 16-byte salt + 12-byte GCM IV + AES-256-GCM ciphertext of the zip.
 */
object BackupCrypto {
    private val MAGIC = "CATCHBK1".toByteArray(Charsets.US_ASCII)
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun isEncrypted(input: BufferedInputStream): Boolean {
        input.mark(MAGIC.size)
        val header = ByteArray(MAGIC.size)
        val read = input.read(header)
        input.reset()
        return read == MAGIC.size && header.contentEquals(MAGIC)
    }

    fun wrapForEncryption(output: OutputStream, passphrase: String): OutputStream {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        output.write(MAGIC)
        output.write(salt)
        output.write(cipher.iv)
        output.flush()
        return CipherOutputStream(output, cipher)
    }

    fun wrapForDecryption(input: BufferedInputStream, passphrase: String?): InputStream {
        if (!isEncrypted(input)) return input
        if (passphrase.isNullOrBlank()) {
            throw IllegalStateException("This backup is encrypted. Enter its passphrase to restore it.")
        }
        input.skip(MAGIC.size.toLong())
        val salt = ByteArray(SALT_BYTES)
        val iv = ByteArray(IV_BYTES)
        readFully(input, salt)
        readFully(input, iv)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        return CipherInputStream(input, cipher)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun readFully(input: InputStream, buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) throw IllegalStateException("This backup is incomplete or damaged.")
            offset += read
        }
    }
}
