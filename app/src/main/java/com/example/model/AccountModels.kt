package com.example.model

import java.util.concurrent.atomic.AtomicReference

const val MAX_USER_DISPLAY_NAME_LENGTH = 40

enum class AccountStatus(val label: String) {
    AKTIF("Aktif"),
    BELUM_PERNAH_MASUK("Belum pernah masuk"),
    NONAKTIF("Nonaktif")
}

data class EmailBatchValidationResult(
    val validEmails: List<String>,
    val invalidEmails: List<String>,
    val duplicateExistingEmails: List<String>,
    val duplicateInBatchEmails: List<String>
) {
    val hasErrors: Boolean
        get() = validEmails.isEmpty() ||
            invalidEmails.isNotEmpty() ||
            duplicateExistingEmails.isNotEmpty() ||
            duplicateInBatchEmails.isNotEmpty()

    fun firstErrorMessage(): String? = when {
        invalidEmails.isNotEmpty() ->
            "Format email tidak valid: ${invalidEmails.joinToString(", ")}"
        duplicateExistingEmails.isNotEmpty() ->
            "Email sudah terdaftar: ${duplicateExistingEmails.joinToString(", ")}"
        duplicateInBatchEmails.isNotEmpty() ->
            "Email kembar dalam daftar input: ${duplicateInBatchEmails.joinToString(", ")}"
        validEmails.isEmpty() ->
            "Masukkan minimal satu email Google yang valid."
        else -> null
    }
}

sealed interface DisplayNameValidationResult {
    data class Valid(val cleaned: String) : DisplayNameValidationResult
    data class Invalid(val message: String) : DisplayNameValidationResult
}

object AccountValidation {
    private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun normalizeEmail(raw: String): String = raw.trim().lowercase()

    fun isValidEmailFormat(raw: String): Boolean {
        val cleaned = normalizeEmail(raw)
        return cleaned.length in 5..120 && emailRegex.matches(cleaned)
    }

    /**
     * Memecah teks input email tunggal maupun banyak email (dipisah koma, titik koma,
     * spasi, atau baris baru), lalu memvalidasi format dan mendeteksi duplikat
     * tanpa membedakan huruf besar/kecil.
     */
    fun parseAndValidateEmails(
        rawInput: String,
        existingEmails: Collection<String>
    ): EmailBatchValidationResult {
        val existingSet = existingEmails.map(::normalizeEmail).filter { it.isNotBlank() }.toSet()
        val rawTokens = rawInput
            .split(Regex("[,;\\s\\r\\n]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (rawTokens.isEmpty()) {
            return EmailBatchValidationResult(
                validEmails = emptyList(),
                invalidEmails = emptyList(),
                duplicateExistingEmails = emptyList(),
                duplicateInBatchEmails = emptyList()
            )
        }

        val valid = mutableListOf<String>()
        val invalid = mutableListOf<String>()
        val dupExisting = mutableListOf<String>()
        val dupBatch = mutableListOf<String>()
        val seenInBatch = mutableSetOf<String>()

        for (token in rawTokens) {
            val normalized = normalizeEmail(token)
            when {
                !isValidEmailFormat(normalized) -> invalid += token
                normalized in existingSet -> dupExisting += normalized
                !seenInBatch.add(normalized) -> dupBatch += normalized
                else -> valid += normalized
            }
        }

        return EmailBatchValidationResult(
            validEmails = valid,
            invalidEmails = invalid.distinct(),
            duplicateExistingEmails = dupExisting.distinct(),
            duplicateInBatchEmails = dupBatch.distinct()
        )
    }

    fun validateDisplayName(raw: String): DisplayNameValidationResult {
        val cleaned = raw.trim()
        return when {
            cleaned.isEmpty() -> DisplayNameValidationResult.Invalid("Nama tampilan tidak boleh kosong.")
            cleaned.length > MAX_USER_DISPLAY_NAME_LENGTH ->
                DisplayNameValidationResult.Invalid("Nama tampilan maksimal $MAX_USER_DISPLAY_NAME_LENGTH karakter.")
            else -> DisplayNameValidationResult.Valid(cleaned)
        }
    }

    fun sanitizeGoogleDisplayName(raw: String?): String =
        raw?.trim()?.take(MAX_USER_DISPLAY_NAME_LENGTH).orEmpty()

    fun countActiveCeos(users: Collection<WarungUser>): Int =
        users.count { it.userRole == UserRole.CEO && (it.active || it.email.equals(FIRST_CEO_EMAIL, ignoreCase = true)) }

    fun canDemoteOrDeactivate(target: WarungUser, users: Collection<WarungUser>): Boolean {
        if (target.email.equals(FIRST_CEO_EMAIL, ignoreCase = true)) return false
        if (target.userRole == UserRole.CEO && target.active) {
            return countActiveCeos(users) > 1
        }
        return true
    }

    fun canDeleteUser(target: WarungUser, users: Collection<WarungUser>): Boolean {
        if (target.email.equals(FIRST_CEO_EMAIL, ignoreCase = true)) return false
        if (target.userRole == UserRole.CEO && target.active) {
            return countActiveCeos(users) > 1
        }
        return true
    }
}

/**
 * Cache in-memory ringan untuk nama tampilan aktif dari dokumen Firestore `users/{email}`
 * agar seluruh repositori (struk kasir baru, log aktivitas, transaksi baru) langsung memakai
 * nama terbaru setelah diedit CEO, tanpa mengubah catatan/struk lama.
 */
object ActiveUserDisplayName {
    private val current = AtomicReference<Pair<String, String>?>(null)

    fun update(email: String, displayName: String) {
        val cleanEmail = AccountValidation.normalizeEmail(email)
        val cleanName = displayName.trim().take(MAX_USER_DISPLAY_NAME_LENGTH)
        if (cleanEmail.isBlank()) return
        current.set(cleanEmail to cleanName)
    }

    fun clear() {
        current.set(null)
    }

    fun resolve(authEmail: String?, authDisplayName: String?): String {
        val normalized = authEmail?.let(AccountValidation::normalizeEmail).orEmpty()
        val cached = current.get()
        if (cached != null && normalized.isNotBlank() && cached.first == normalized && cached.second.isNotBlank()) {
            return cached.second
        }
        val fromAuth = authDisplayName?.trim()?.take(MAX_USER_DISPLAY_NAME_LENGTH).orEmpty()
        if (fromAuth.isNotBlank()) return fromAuth
        val prefix = normalized.substringBefore("@")
        return prefix.ifBlank { "Pengguna" }
    }
}
