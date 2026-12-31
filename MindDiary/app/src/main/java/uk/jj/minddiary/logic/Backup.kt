// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.logic

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Backup files, locked with a password. The file holds a random salt, so the password is all that's needed
 * to open it on a new phone. Format: "MINDDYBK", version 1, salt, iterations, IV, then AES-GCM of the gzipped data.
 */
object BackupCrypto {
    private val MAGIC = "MINDDYBK".toByteArray(Charsets.US_ASCII)
    const val ITERATIONS = 120_000
    const val MIN_PASSWORD = 6
    /** The most a backup may unpack to. */
    const val MAX_EXPANDED = 256L * 1024 * 1024

    class WrongPassword : Exception()
    class NotABackup : Exception()

    fun newSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun deriveKey(password: String, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.also { spec.clearPassword() }
    }

    fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
    fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)

    fun seal(plain: ByteArray, key: ByteArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val zipped = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(plain) } }.toByteArray()
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        c.updateAAD(MAGIC)
        val body = c.doFinal(zipped)
        return ByteBuffer.allocate(MAGIC.size + 1 + 1 + salt.size + 4 + 1 + iv.size + body.size).apply {
            put(MAGIC); put(1); put(salt.size.toByte()); put(salt); putInt(iterations); put(iv.size.toByte()); put(iv); put(body)
        }.array()
    }

    data class Header(val salt: ByteArray, val iterations: Int)

    fun header(file: ByteArray): Header {
        if (file.size < MAGIC.size + 8 || !file.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) throw NotABackup()
        val b = ByteBuffer.wrap(file, MAGIC.size, file.size - MAGIC.size)
        if (b.get().toInt() != 1) throw NotABackup()
        val n = b.get().toInt()
        if (n !in 8..64) throw NotABackup()
        val salt = ByteArray(n).also { b.get(it) }
        val iterations = b.int
        // A file can't make the phone work for minutes on end.
        if (iterations !in 10_000..2_000_000) throw NotABackup()
        return Header(salt, iterations)
    }

    fun isBackup(file: ByteArray) = runCatching { header(file) }.isSuccess

    fun open(file: ByteArray, key: ByteArray): ByteArray {
        val h = header(file)
        val b = ByteBuffer.wrap(file)
        b.position(MAGIC.size + 1 + 1 + h.salt.size + 4)
        val iv = ByteArray(b.get().toInt()).also { b.get(it) }
        val body = ByteArray(b.remaining()).also { b.get(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        c.updateAAD(MAGIC)
        val zipped = runCatching { c.doFinal(body) }.getOrElse { throw WrongPassword() }
        // Opened with a limit, so a small file can't unpack into more than the phone can hold.
        return GZIPInputStream(ByteArrayInputStream(zipped)).use { input ->
            val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(64 * 1024); var n = 0L
            while (true) {
                val r = input.read(buf); if (r <= 0) break
                n += r; if (n > MAX_EXPANDED) throw NotABackup()
                out.write(buf, 0, r)
            }
            out.toByteArray()
        }
    }

    fun openWithPassword(file: ByteArray, password: String): ByteArray {
        val h = header(file)
        return open(file, deriveKey(password, h.salt, h.iterations))
    }

    fun hash(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }.take(24)

    /** File name for a backup made on a given day. Uses the name the person gave the app, so it stays discreet. */
    fun fileName(appTitle: String, date: java.time.LocalDate): String =
        appTitle.trim().ifBlank { "Mind Diary" }.replace(Regex("[^\\p{L}\\p{M}\\p{N} ]"), "").trim().replace(Regex(" +"), "-").ifEmpty { "Mind-Diary" } + "-backup-" + date + ".dat"
}

