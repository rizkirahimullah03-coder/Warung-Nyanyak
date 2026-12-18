package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class StaffModeState(
    val hasPin: Boolean = false,
    val isActive: Boolean = false,
    val alwaysStartInStaffMode: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L
) {
    fun isLockedOut(nowMillis: Long = System.currentTimeMillis()): Boolean =
        lockoutUntilMillis > nowMillis

    fun remainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Long =
        ((lockoutUntilMillis - nowMillis).coerceAtLeast(0L) + 999L) / 1000L
}

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data class Invalid(val remainingAttempts: Int) : PinVerifyResult
    data class LockedOut(val lockoutUntilMillis: Long, val remainingSeconds: Long) : PinVerifyResult
    data object PinNotConfigured : PinVerifyResult
}

/**
 * Mengelola state Mode Staf khusus CEO/Owner secara lokal per akun email.
 * - PIN 6 angka disimpan hanya sebagai salt acak + hash PBKDF2-HMAC-SHA256 (API 26+) / SHA-256 iterative (API 24-25).
 * - Salah 5 kali mengunci verifikasi selama 5 menit secara persisten.
 * - Status Mode Staf aktif dan preferensi "Selalu mulai di Mode Staf" otomatis bertahan saat aplikasi ditutup lalu dibuka.
 */
class StaffModeManager(
    context: Context,
    userEmail: String,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val prefsName: String = PREFS_NAME
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val keyPrefix: String = normalizeKeyPrefix(userEmail)

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<StaffModeState> = _state.asStateFlow()

    private fun key(suffix: String): String = "${keyPrefix}_$suffix"

    private fun loadInitialState(): StaffModeState {
        val hash = prefs.getString(key(KEY_PIN_HASH), null).orEmpty()
        val salt = prefs.getString(key(KEY_PIN_SALT), null).orEmpty()
        val hasPin = hash.isNotBlank() && salt.isNotBlank()
        val alwaysStart = hasPin && prefs.getBoolean(key(KEY_ALWAYS_START), false)
        val persistedActive = hasPin && prefs.getBoolean(key(KEY_IS_ACTIVE), false)
        val now = clockMillis()
        var lockedUntil = prefs.getLong(key(KEY_LOCKOUT_UNTIL), 0L)
        var failed = prefs.getInt(key(KEY_FAILED_ATTEMPTS), 0)
        if (lockedUntil in 1..now) {
            lockedUntil = 0L
            failed = 0
            prefs.edit()
                .putLong(key(KEY_LOCKOUT_UNTIL), 0L)
                .putInt(key(KEY_FAILED_ATTEMPTS), 0)
                .apply()
        }
        val shouldStartActive = persistedActive || alwaysStart
        if (shouldStartActive && !persistedActive) {
            prefs.edit().putBoolean(key(KEY_IS_ACTIVE), true).apply()
        }
        return StaffModeState(
            hasPin = hasPin,
            isActive = shouldStartActive,
            alwaysStartInStaffMode = alwaysStart,
            failedAttempts = failed,
            lockoutUntilMillis = lockedUntil
        )
    }

    fun refreshLockout() {
        val current = _state.value
        val now = clockMillis()
        if (current.lockoutUntilMillis in 1..now) {
            prefs.edit()
                .putLong(key(KEY_LOCKOUT_UNTIL), 0L)
                .putInt(key(KEY_FAILED_ATTEMPTS), 0)
                .apply()
            _state.value = current.copy(failedAttempts = 0, lockoutUntilMillis = 0L)
        }
    }

    fun setPin(pin: String): Result<Unit> {
        if (!isValidSixDigitPin(pin)) {
            return Result.failure(IllegalArgumentException("PIN harus terdiri dari tepat 6 angka."))
        }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(pin, salt)
        prefs.edit()
            .putString(key(KEY_PIN_SALT), encodeBase64(salt))
            .putString(key(KEY_PIN_HASH), encodeBase64(hash))
            .putString(key(KEY_PIN_ALGO), currentAlgorithmId())
            .putInt(key(KEY_FAILED_ATTEMPTS), 0)
            .putLong(key(KEY_LOCKOUT_UNTIL), 0L)
            .apply()
        _state.value = _state.value.copy(
            hasPin = true,
            failedAttempts = 0,
            lockoutUntilMillis = 0L
        )
        return Result.success(Unit)
    }

    fun changePin(oldPin: String, newPin: String): PinVerifyResult {
        val verifyOld = verifyPinInternal(oldPin, unlockOnSuccess = false)
        if (verifyOld !is PinVerifyResult.Success) {
            return verifyOld
        }
        val setResult = setPin(newPin)
        return if (setResult.isSuccess) PinVerifyResult.Success else PinVerifyResult.Invalid(MAX_FAILED_ATTEMPTS)
    }

    fun activateStaffMode(): Boolean {
        if (!_state.value.hasPin) return false
        prefs.edit().putBoolean(key(KEY_IS_ACTIVE), true).apply()
        _state.value = _state.value.copy(isActive = true)
        return true
    }

    fun setAlwaysStartInStaffMode(enabled: Boolean): Boolean {
        if (enabled && !_state.value.hasPin) return false
        prefs.edit().putBoolean(key(KEY_ALWAYS_START), enabled).apply()
        _state.value = _state.value.copy(alwaysStartInStaffMode = enabled)
        return true
    }

    fun verifyPinAndExitStaffMode(pin: String): PinVerifyResult =
        verifyPinInternal(pin, unlockOnSuccess = true)

    fun exitStaffModeWithBiometric(): Boolean {
        refreshLockout()
        val current = _state.value
        if (current.isLockedOut(clockMillis())) return false
        prefs.edit()
            .putBoolean(key(KEY_IS_ACTIVE), false)
            .putInt(key(KEY_FAILED_ATTEMPTS), 0)
            .putLong(key(KEY_LOCKOUT_UNTIL), 0L)
            .apply()
        _state.value = current.copy(
            isActive = false,
            failedAttempts = 0,
            lockoutUntilMillis = 0L
        )
        return true
    }

    private fun verifyPinInternal(pin: String, unlockOnSuccess: Boolean): PinVerifyResult {
        refreshLockout()
        val current = _state.value
        val now = clockMillis()
        if (!current.hasPin) return PinVerifyResult.PinNotConfigured
        if (current.isLockedOut(now)) {
            return PinVerifyResult.LockedOut(
                lockoutUntilMillis = current.lockoutUntilMillis,
                remainingSeconds = current.remainingLockoutSeconds(now)
            )
        }

        val saltStr = prefs.getString(key(KEY_PIN_SALT), null).orEmpty()
        val storedHashStr = prefs.getString(key(KEY_PIN_HASH), null).orEmpty()
        val algo = prefs.getString(key(KEY_PIN_ALGO), currentAlgorithmId()).orEmpty()
        val matched = if (saltStr.isNotBlank() && storedHashStr.isNotBlank()) {
            val salt = decodeBase64(saltStr)
            val expected = decodeBase64(storedHashStr)
            val actual = hashPin(pin, salt, algo)
            MessageDigest.isEqual(expected, actual)
        } else {
            false
        }

        if (matched) {
            val editor = prefs.edit()
                .putInt(key(KEY_FAILED_ATTEMPTS), 0)
                .putLong(key(KEY_LOCKOUT_UNTIL), 0L)
            if (unlockOnSuccess) {
                editor.putBoolean(key(KEY_IS_ACTIVE), false)
            }
            editor.apply()
            _state.value = current.copy(
                isActive = if (unlockOnSuccess) false else current.isActive,
                failedAttempts = 0,
                lockoutUntilMillis = 0L
            )
            return PinVerifyResult.Success
        }

        val nextFailed = current.failedAttempts + 1
        return if (nextFailed >= MAX_FAILED_ATTEMPTS) {
            val until = now + LOCKOUT_DURATION_MILLIS
            prefs.edit()
                .putInt(key(KEY_FAILED_ATTEMPTS), nextFailed)
                .putLong(key(KEY_LOCKOUT_UNTIL), until)
                .apply()
            _state.value = current.copy(
                failedAttempts = nextFailed,
                lockoutUntilMillis = until
            )
            PinVerifyResult.LockedOut(
                lockoutUntilMillis = until,
                remainingSeconds = ((until - now) + 999L) / 1000L
            )
        } else {
            prefs.edit()
                .putInt(key(KEY_FAILED_ATTEMPTS), nextFailed)
                .apply()
            _state.value = current.copy(failedAttempts = nextFailed)
            PinVerifyResult.Invalid(remainingAttempts = (MAX_FAILED_ATTEMPTS - nextFailed).coerceAtLeast(0))
        }
    }

    /**
     * Dipakai saat unit test atau debugging untuk memastikan tidak ada PIN mentah di preferences.
     */
    internal fun rawStoredHashForVerification(): String? = prefs.getString(key(KEY_PIN_HASH), null)

    companion object {
        const val PREFS_NAME = "warung_staff_mode_prefs"
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MILLIS = 5L * 60L * 1000L
        private const val SALT_BYTES = 16
        private const val ITERATIONS = 10_000
        private const val KEY_BITS = 256
        private const val ALGO_PBKDF2 = "PBKDF2"
        private const val ALGO_SHA256 = "SHA256"

        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_ALGO = "pin_algo"
        private const val KEY_IS_ACTIVE = "is_active"
        private const val KEY_ALWAYS_START = "always_start"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"

        fun isValidSixDigitPin(pin: String): Boolean =
            pin.length == 6 && pin.all { it in '0'..'9' }

        private fun normalizeKeyPrefix(email: String): String {
            val cleaned = email.trim().lowercase()
            val digest = MessageDigest.getInstance("SHA-256").digest(cleaned.toByteArray(Charsets.UTF_8))
            return digest.take(8).joinToString("") { "%02x".format(it) }
        }

        private fun currentAlgorithmId(): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ALGO_PBKDF2 else ALGO_SHA256

        private fun hashPin(pin: String, salt: ByteArray, algo: String = currentAlgorithmId()): ByteArray {
            if (algo == ALGO_PBKDF2) {
                try {
                    val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
                    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    return factory.generateSecret(spec).encoded
                } catch (_: Exception) {
                    // Fallback ke SHA-256 berulang jika provider tidak tersedia
                }
            }
            val md = MessageDigest.getInstance("SHA-256")
            md.update(salt)
            var current = md.digest(pin.toByteArray(Charsets.UTF_8))
            repeat(ITERATIONS - 1) {
                md.reset()
                md.update(salt)
                current = md.digest(current)
            }
            return current
        }

        private fun encodeBase64(bytes: ByteArray): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Base64.getEncoder().encodeToString(bytes)
            } else {
                android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            }

        private fun decodeBase64(value: String): ByteArray =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Base64.getDecoder().decode(value)
            } else {
                android.util.Base64.decode(value, android.util.Base64.NO_WRAP)
            }
    }
}

object StaffBiometricHelper {
    fun canAuthenticate(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val hasFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                (context.packageManager.hasSystemFeature(PackageManager.FEATURE_FACE) ||
                    context.packageManager.hasSystemFeature(PackageManager.FEATURE_IRIS)))
        if (!hasFeature) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val bm = context.getSystemService(BiometricManager::class.java) ?: return false
                val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                } else {
                    @Suppress("DEPRECATION")
                    bm.canAuthenticate()
                }
                result == BiometricManager.BIOMETRIC_SUCCESS
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    fun authenticate(
        context: Context,
        title: String = "Verifikasi Mode CEO/Owner",
        subtitle: String = "Gunakan sidik jari untuk kembali dari Mode Staf",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Sidik jari tidak didukung di perangkat ini.")
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onError("Tidak dapat membuka dialog sidik jari.")
            return
        }
        try {
            val cancellationSignal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton("Gunakan PIN", activity.mainExecutor) { _, _ -> }
                .build()
            prompt.authenticate(
                cancellationSignal,
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        super.onAuthenticationError(errorCode, errString)
                        if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        ) {
                            onError(errString?.toString().orEmpty().ifBlank { "Verifikasi sidik jari dibatalkan." })
                        }
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        onError("Sidik jari tidak dikenali, coba lagi atau masukkan PIN.")
                    }
                }
            )
        } catch (_: Exception) {
            onError("Sidik jari tidak tersedia. Silakan masukkan PIN 6 angka.")
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
