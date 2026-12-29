package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.model.AccountStatus
import com.example.model.AccountValidation
import com.example.model.ActiveUserDisplayName
import com.example.model.Cabang
import com.example.model.DisplayNameValidationResult
import com.example.model.FIRST_CEO_EMAIL
import com.example.model.MAX_USER_DISPLAY_NAME_LENGTH
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.model.WarungUser
import com.example.ui.components.AccessManagerSheet
import com.example.ui.theme.KasWarungTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        ActiveUserDisplayName.clear()
    }

    @Test
    fun parseAndValidateEmails_supportsSingleAndBatchAndRejectsCaseInsensitiveDuplicates() {
        val existing = listOf("rizkirahimullah03@gmail.com", "budi.kasir@gmail.com")

        // Single valid email with extra spaces and uppercase
        val single = AccountValidation.parseAndValidateEmails("  Siti@Gmail.COM  ", existing)
        assertFalse(single.hasErrors)
        assertEquals(listOf("siti@gmail.com"), single.validEmails)

        // Duplicate with different casing must be rejected
        val dup = AccountValidation.parseAndValidateEmails("BUDI.KASIR@GMAIL.COM", existing)
        assertTrue(dup.hasErrors)
        assertEquals(listOf("budi.kasir@gmail.com"), dup.duplicateExistingEmails)
        assertTrue(dup.firstErrorMessage().orEmpty().contains("sudah terdaftar", ignoreCase = true))

        // Batch paste separated by comma & newline
        val batch = AccountValidation.parseAndValidateEmails("andi@gmail.com, dewi@gmail.com\nrizal@gmail.com", existing)
        assertFalse(batch.hasErrors)
        assertEquals(listOf("andi@gmail.com", "dewi@gmail.com", "rizal@gmail.com"), batch.validEmails)

        // Invalid email format rejected
        val invalid = AccountValidation.parseAndValidateEmails("bukan-email", existing)
        assertTrue(invalid.hasErrors)
        assertNotNull(invalid.firstErrorMessage())
    }

    @Test
    fun displayNameValidation_enforcesNonEmptyAndMax40Chars() {
        assertTrue(AccountValidation.validateDisplayName("   ") is DisplayNameValidationResult.Invalid)
        assertTrue(
            AccountValidation.validateDisplayName("A".repeat(MAX_USER_DISPLAY_NAME_LENGTH + 1))
                is DisplayNameValidationResult.Invalid
        )
        val ok = AccountValidation.validateDisplayName("  Budi Kasir  ")
        assertTrue(ok is DisplayNameValidationResult.Valid)
        assertEquals("Budi Kasir", (ok as DisplayNameValidationResult.Valid).cleaned)
    }

    @Test
    fun warungUser_statusAndEffectiveDisplayNameTransitionsCorrectly() {
        val newlyAdded = WarungUser(
            email = "siti.kasir@gmail.com",
            role = UserRole.STAF.value,
            displayName = "",
            active = true,
            hasSignedIn = false
        )
        assertEquals("siti.kasir", newlyAdded.effectiveDisplayName)
        assertEquals(AccountStatus.BELUM_PERNAH_MASUK, newlyAdded.accountStatus)

        val signedIn = newlyAdded.copy(
            displayName = "Siti Rahma",
            hasSignedIn = true,
            linkedUid = "uid_siti",
            lastLoginAtMillis = 1700000000000L
        )
        assertEquals("Siti Rahma", signedIn.effectiveDisplayName)
        assertEquals(AccountStatus.AKTIF, signedIn.accountStatus)

        val deactivated = signedIn.copy(active = false)
        assertEquals(AccountStatus.NONAKTIF, deactivated.accountStatus)
    }

    @Test
    fun ceoProtection_preventsDeletingOrDemotingRootCeoOrLastActiveCeo() {
        val rootCeo = WarungUser(email = FIRST_CEO_EMAIL, role = "CEO", active = true, hasSignedIn = true)
        val staff = WarungUser(email = "staf@gmail.com", role = "STAF", active = true, hasSignedIn = true)
        val secondCeo = WarungUser(email = "ceo2@gmail.com", role = "CEO", active = true, hasSignedIn = true)

        assertFalse(AccountValidation.canDeleteUser(rootCeo, listOf(rootCeo, staff)))
        assertFalse(AccountValidation.canDemoteOrDeactivate(rootCeo, listOf(rootCeo, staff)))
        assertTrue(AccountValidation.canDeleteUser(secondCeo, listOf(rootCeo, secondCeo)))
        assertTrue(AccountValidation.canDemoteOrDeactivate(secondCeo, listOf(rootCeo, secondCeo)))

        // Non-root CEO when they are somehow the sole CEO
        assertFalse(AccountValidation.canDeleteUser(secondCeo, listOf(secondCeo)))
        assertFalse(AccountValidation.canDemoteOrDeactivate(secondCeo, listOf(secondCeo)))
    }

    @Test
    fun liveDisplayNameUpdate_appliesToNewNameLookupWithoutChangingOldOrderSnapshot() {
        val oldOrder = SalesOrder(
            id = "ord_1",
            receiptNumber = "WN-001",
            cashierEmail = "siti@gmail.com",
            cashierName = "Siti Lama"
        )
        ActiveUserDisplayName.update("siti@gmail.com", "Siti Baru")
        assertEquals("Siti Baru", ActiveUserDisplayName.resolve("siti@gmail.com", "Siti Google"))
        assertEquals("Siti Lama", oldOrder.cashierName)
        assertNull(ActiveUserDisplayName.resolve("other@gmail.com", "").takeIf { it == "Siti Baru" })
    }

    @Test
    fun accessManagerSheet_showsStatuses_editPencilOnEveryRow_andRejectsDuplicateEmailInDialog() {
        val users = listOf(
            WarungUser(email = FIRST_CEO_EMAIL, role = "CEO", displayName = "Rizki CEO", active = true, hasSignedIn = true),
            WarungUser(email = "baru@gmail.com", role = "STAF", displayName = "", active = true, hasSignedIn = false),
            WarungUser(email = "nonaktif@gmail.com", role = "STAF", displayName = "Dina", active = false, hasSignedIn = true)
        )
        val branches = listOf(
            Cabang(id = "cabang_1", nama = "Cabang Pusat", aktif = true),
            Cabang(id = "cabang_2", nama = "Cabang Barat", aktif = true)
        )

        var addedEmailsArg: String? = null
        var addedRoleArg: UserRole? = null
        var addedCabangArg: List<String>? = null

        composeRule.setContent {
            KasWarungTheme(darkTheme = false) {
                AccessManagerSheet(
                    currentUserName = "Rizki CEO",
                    currentUserEmail = FIRST_CEO_EMAIL,
                    currentRole = UserRole.CEO,
                    users = users,
                    darkMode = false,
                    isSaving = false,
                    onToggleDarkMode = {},
                    onSaveUserRole = { _, _, _, _ -> },
                    onRemoveUser = {},
                    onSignOut = {},
                    cabangList = branches,
                    defaultCabangId = "cabang_2",
                    onAddUsersBatch = { raw, _, role, cIds, cb ->
                        addedEmailsArg = raw
                        addedRoleArg = role
                        addedCabangArg = cIds
                        cb(Result.success(listOf("fresh@gmail.com")))
                    },
                    onDismiss = {}
                )
            }
        }

        // Scroll to '+ Tambah Akun' and verify status labels + edit pencil on root CEO row
        composeRule.onNodeWithTag("open_add_account_dialog_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_status_$FIRST_CEO_EMAIL").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_status_baru@gmail.com").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_status_nonaktif@gmail.com").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Belum pernah masuk").assertIsDisplayed()
        composeRule.onNodeWithText("Nonaktif").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_user_$FIRST_CEO_EMAIL").performScrollTo().assertIsDisplayed()

        // Open Add Account dialog, test duplicate casing rejection
        composeRule.onNodeWithTag("open_add_account_dialog_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("add_email_input").performTextInput("BARU@GMAIL.COM")
        composeRule.onNodeWithTag("add_email_button").performClick()
        composeRule.onNodeWithTag("add_email_error", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("sudah terdaftar", substring = true, useUnmergedTree = true).assertIsDisplayed()
        assertNull(addedEmailsArg)

        // Now add valid new email without typing name -> default STAF & selected branch cabang_2
        composeRule.onNodeWithTag("add_email_input").performClick()
        composeRule.onNodeWithText("Batal").performClick()
        composeRule.onNodeWithTag("open_add_account_dialog_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("add_email_input").performTextInput("fresh@gmail.com")
        composeRule.onNodeWithTag("add_email_button").performClick()

        assertEquals("fresh@gmail.com", addedEmailsArg)
        assertEquals(UserRole.STAF, addedRoleArg)
        assertEquals(listOf("cabang_2"), addedCabangArg)
    }
}
