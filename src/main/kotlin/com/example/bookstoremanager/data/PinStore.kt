package com.example.bookstoremanager.data

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

sealed class PinResult {
    object Success : PinResult()
    data class Wrong(val attemptsLeftBeforeLock: Int) : PinResult()
    data class Locked(val untilMillis: Long) : PinResult()
}

/**
 * Device-level app lock. The PIN is never stored in plain text: only a salted PBKDF2
 * verifier is kept on this device (it is not synced to the cloud).
 * Brute force is throttled: every 5 wrong attempts lock the screen for a growing delay.
 */
object PinStore {
    const val PIN_LENGTH = 4
    const val AUTO_LOCK_MS = 30_000L

    private const val KEY_ENABLED = "is_pin_enabled"
    private const val KEY_HASH = "pin_hash"
    private const val KEY_LEGACY = "pin_code"
    private const val KEY_FAILS = "pin_fail_count"
    private const val KEY_LOCKED_UNTIL = "pin_locked_until"
    private const val ITERATIONS = 60_000
    private const val SALT_LENGTH = 16
    private const val MAX_FREE_ATTEMPTS = 5
    private const val BASE_LOCK_MS = 30_000L
    private const val MAX_LOCK_MS = 15 * 60_000L

    private fun prefs(context: Context) = SessionStore.currentStorePrefs(context)

    fun isValidFormat(pin: String): Boolean = pin.length == PIN_LENGTH && pin.all { it.isDigit() }

    /** Rejects trivially guessable PINs: repeated digits and straight sequences. */
    fun isWeak(pin: String): Boolean {
        if (!isValidFormat(pin)) return true
        if (pin.all { it == pin[0] }) return true
        val digits = pin.map { it - '0' }
        val ascending = digits.zipWithNext().all { (a, b) -> b - a == 1 }
        val descending = digits.zipWithNext().all { (a, b) -> a - b == 1 }
        return ascending || descending || pin in setOf("1212", "2580", "1122", "6969")
    }

    /** Old builds read a plain-text `pin_code` that nothing ever wrote; never keep it. */
    private fun migrateLegacy(context: Context) {
        val p = prefs(context)
        val legacy = p.getString(KEY_LEGACY, null) ?: return
        val edit = p.edit().remove(KEY_LEGACY)
        if (isValidFormat(legacy) && p.getString(KEY_HASH, null).isNullOrBlank()) {
            try {
                edit.putString(KEY_HASH, createVerifier(legacy))
            } catch (e: Exception) {
                com.example.bookstoremanager.AppLog.e("PinStore", "legacy PIN migration failed", e)
                edit.putBoolean(KEY_ENABLED, false)
            }
        } else if (p.getString(KEY_HASH, null).isNullOrBlank()) {
            edit.putBoolean(KEY_ENABLED, false)
        }
        edit.apply()
    }

    fun isEnabled(context: Context): Boolean {
        migrateLegacy(context)
        val p = prefs(context)
        return p.getBoolean(KEY_ENABLED, false) && !p.getString(KEY_HASH, null).isNullOrBlank()
    }

    fun setPin(context: Context, pin: String): Boolean {
        if (!isValidFormat(pin)) return false
        return try {
            prefs(context).edit()
                .putString(KEY_HASH, createVerifier(pin))
                .putBoolean(KEY_ENABLED, true)
                .putInt(KEY_FAILS, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .remove(KEY_LEGACY)
                .apply()
            true
        } catch (e: Exception) {
            com.example.bookstoremanager.AppLog.e("PinStore", "saving PIN failed", e)
            false
        }
    }

    fun disable(context: Context) {
        prefs(context).edit()
            .remove(KEY_HASH)
            .remove(KEY_LEGACY)
            .putBoolean(KEY_ENABLED, false)
            .putInt(KEY_FAILS, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .apply()
    }

    fun lockedUntil(context: Context): Long = prefs(context).getLong(KEY_LOCKED_UNTIL, 0L)

    /** Heavy (PBKDF2): call from a background dispatcher. */
    fun verify(context: Context, pin: String): PinResult {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val until = p.getLong(KEY_LOCKED_UNTIL, 0L)
        if (now < until) return PinResult.Locked(until)

        val encoded = p.getString(KEY_HASH, null)
        val ok = try {
            !encoded.isNullOrBlank() && verifyVerifier(pin, encoded)
        } catch (e: Exception) {
            com.example.bookstoremanager.AppLog.e("PinStore", "PIN verification failed", e)
            false
        }

        if (ok) {
            p.edit().putInt(KEY_FAILS, 0).putLong(KEY_LOCKED_UNTIL, 0L).apply()
            return PinResult.Success
        }

        val fails = p.getInt(KEY_FAILS, 0) + 1
        val edit = p.edit().putInt(KEY_FAILS, fails)
        if (fails % MAX_FREE_ATTEMPTS == 0) {
            val level = fails / MAX_FREE_ATTEMPTS
            val duration = minOf(MAX_LOCK_MS, BASE_LOCK_MS shl minOf(level - 1, 5))
            val lockUntil = now + duration
            edit.putLong(KEY_LOCKED_UNTIL, lockUntil).apply()
            return PinResult.Locked(lockUntil)
        }
        edit.apply()
        return PinResult.Wrong(MAX_FREE_ATTEMPTS - fails % MAX_FREE_ATTEMPTS)
    }

    // ---------- hashing (PBKDF2; SHA-256 where available, SHA-1 on Android < 8) ----------
    private fun pickAlgorithm(): String = try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        "PBKDF2WithHmacSHA256"
    } catch (_: Exception) {
        "PBKDF2WithHmacSHA1"
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int, bits: Int, algorithm: String): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, bits)
        return try {
            SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun createVerifier(pin: String): String {
        val algorithm = pickAlgorithm()
        val tag = if (algorithm.endsWith("SHA256")) "S256" else "S1"
        val salt = ByteArray(SALT_LENGTH).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt, ITERATIONS, 256, algorithm)
        return "$tag:$ITERATIONS:${Base64.encodeToString(salt, Base64.NO_WRAP)}:${Base64.encodeToString(hash, Base64.NO_WRAP)}"
    }

    private fun verifyVerifier(pin: String, encoded: String): Boolean {
        val parts = encoded.split(":")
        if (parts.size != 4) return false
        val algorithm = when (parts[0]) {
            "S256" -> "PBKDF2WithHmacSHA256"
            "S1" -> "PBKDF2WithHmacSHA1"
            else -> return false
        }
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = Base64.decode(parts[2], Base64.NO_WRAP)
        val expected = Base64.decode(parts[3], Base64.NO_WRAP)
        val actual = derive(pin, salt, iterations, expected.size * 8, algorithm)
        return MessageDigest.isEqual(actual, expected)
    }
}
