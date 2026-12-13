package dev.gaurav.cointrack

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object Archive {
    private val header = "GROVE01".toByteArray()
    private const val MAX_SIZE = 24 * 1024 * 1024
    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(password, salt, 600000, 256)
        val bytes = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        try {
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(bytes,"AES"), GCMParameterSpec(128, iv))
                updateAAD(header)
            }
        } finally { bytes.fill(0) }
    }
    fun encrypt(book: Ledger, password: CharArray): ByteArray {
        require(password.size >= 10)
        book.validate()
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val data = Json.encodeToString(book).toByteArray()
        require(data.size < MAX_SIZE - 64)
        return header + salt + iv + cipher(Cipher.ENCRYPT_MODE, password, salt, iv).doFinal(data)
    }
    fun read(input: InputStream, password: CharArray): Ledger {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(bytes.size() + count <= MAX_SIZE)
            bytes.write(buffer, 0, count)
        }
        val raw = bytes.toByteArray()
        require(raw.size >= header.size + 44 && raw.copyOf(header.size).contentEquals(header))
        val pos = header.size
        val engine = cipher(Cipher.DECRYPT_MODE, password, raw.copyOfRange(pos,pos+16), raw.copyOfRange(pos+16,pos+28))
        val clear = engine.doFinal(raw, pos + 28, raw.size - pos - 28)
        return Json.decodeFromString<Ledger>(String(clear, Charsets.UTF_8)).also { it.validate() }
    }
}
