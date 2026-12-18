package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.auth.PinVerifyResult
import com.example.auth.StaffModeManager
import com.example.auth.StaffModeState
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.WarungColorVars
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import kotlinx.coroutines.delay

@Composable
fun StaffModeBadgePill(
    label: String = "Mode Staf",
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    Surface(
        color = palette.goldAccent,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.testTag("header_staff_mode_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Badge,
                contentDescription = null,
                tint = WarungColorVars.LightTextPrimary,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = WarungColorVars.LightTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ViaStaffModeBadge(modifier: Modifier = Modifier) {
    val palette = LocalWarungColors.current
    Surface(
        color = palette.goldContainer,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.5.dp, palette.goldAccent),
        modifier = modifier
    ) {
        Text(
            text = "via Mode Staf",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.gold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun StaffModePinSetupDialog(
    title: String = "Buat PIN Mode Staf",
    subtitle: String = "Buat PIN 6 angka sebelum masuk Mode Staf. PIN ini dipakai untuk kembali ke mode CEO/Owner.",
    confirmButtonLabel: String = "Simpan PIN",
    onSavePin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 420.dp),
        icon = {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { raw ->
                        pin = raw.filter { it in '0'..'9' }.take(6)
                        errorText = null
                    },
                    label = { Text("PIN Baru (6 angka)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_pin_setup_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { raw ->
                        confirmPin = raw.filter { it in '0'..'9' }.take(6)
                        errorText = null
                    },
                    label = { Text("Ulangi PIN (6 angka)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_pin_setup_confirm_input")
                )
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.expenseText,
                        modifier = Modifier.testTag("staff_pin_setup_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        !StaffModeManager.isValidSixDigitPin(pin) -> {
                            errorText = "PIN wajib tepat 6 angka."
                        }
                        pin != confirmPin -> {
                            errorText = "Konfirmasi PIN tidak sama."
                        }
                        else -> onSavePin(pin)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("staff_pin_setup_save_button")
            ) {
                Text(confirmButtonLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun StaffModeChangePinDialog(
    state: StaffModeState,
    onChangePin: (oldPin: String, newPin: String) -> PinVerifyResult,
    onRefreshLockout: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.lockoutUntilMillis) {
        while (state.lockoutUntilMillis > System.currentTimeMillis()) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
        nowMillis = System.currentTimeMillis()
        onRefreshLockout()
    }

    val isLockedOut = state.isLockedOut(nowMillis)
    val remainingSec = state.remainingLockoutSeconds(nowMillis)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 420.dp),
        icon = {
            Icon(
                imageVector = if (isLockedOut) Icons.Outlined.LockClock else Icons.Outlined.Lock,
                contentDescription = null,
                tint = if (isLockedOut) palette.expense else MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Ganti PIN Mode Staf", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isLockedOut) {
                    LockoutWarningBanner(remainingSeconds = remainingSec)
                } else {
                    Text(
                        text = "Masukkan PIN lama dan PIN baru 6 angka. PIN disimpan terenkripsi (hash).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = oldPin,
                    onValueChange = { raw ->
                        oldPin = raw.filter { it in '0'..'9' }.take(6)
                        errorText = null
                    },
                    enabled = !isLockedOut,
                    label = { Text("PIN Lama (6 angka)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_pin_old_input")
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { raw ->
                        newPin = raw.filter { it in '0'..'9' }.take(6)
                        errorText = null
                    },
                    enabled = !isLockedOut,
                    label = { Text("PIN Baru (6 angka)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_pin_new_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { raw ->
                        confirmPin = raw.filter { it in '0'..'9' }.take(6)
                        errorText = null
                    },
                    enabled = !isLockedOut,
                    label = { Text("Ulangi PIN Baru (6 angka)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_pin_new_confirm_input")
                )
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.expenseText,
                        modifier = Modifier.testTag("staff_pin_change_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isLockedOut,
                onClick = {
                    when {
                        !StaffModeManager.isValidSixDigitPin(oldPin) -> {
                            errorText = "Masukkan PIN lama 6 angka."
                        }
                        !StaffModeManager.isValidSixDigitPin(newPin) -> {
                            errorText = "PIN baru wajib tepat 6 angka."
                        }
                        newPin != confirmPin -> {
                            errorText = "Konfirmasi PIN baru tidak sama."
                        }
                        else -> {
                            when (val res = onChangePin(oldPin, newPin)) {
                                PinVerifyResult.Success -> onDismiss()
                                is PinVerifyResult.Invalid -> {
                                    oldPin = ""
                                    errorText = "PIN lama salah. Sisa percobaan: ${res.remainingAttempts} kali."
                                }
                                is PinVerifyResult.LockedOut -> {
                                    oldPin = ""
                                    errorText = "Salah 5 kali. Terkunci selama 5 menit."
                                }
                                PinVerifyResult.PinNotConfigured -> {
                                    errorText = "PIN belum dibuat."
                                }
                            }
                        }
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("staff_pin_change_save_button")
            ) {
                Text("Simpan PIN Baru")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun StaffModeUnlockDialog(
    targetRoleLabel: String,
    state: StaffModeState,
    biometricAvailable: Boolean,
    onVerifyPin: (String) -> PinVerifyResult,
    onRequestBiometric: ((onError: (String) -> Unit) -> Unit)?,
    onRefreshLockout: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.lockoutUntilMillis) {
        while (state.lockoutUntilMillis > System.currentTimeMillis()) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
        nowMillis = System.currentTimeMillis()
        onRefreshLockout()
    }

    val isLockedOut = state.isLockedOut(nowMillis)
    val remainingSec = state.remainingLockoutSeconds(nowMillis)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 420.dp),
        icon = {
            Icon(
                imageVector = if (isLockedOut) Icons.Outlined.LockClock else Icons.Outlined.Lock,
                contentDescription = null,
                tint = if (isLockedOut) palette.expense else MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Kembali ke Mode $targetRoleLabel", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isLockedOut) {
                    LockoutWarningBanner(remainingSeconds = remainingSec)
                } else {
                    Text(
                        text = "Masukkan PIN 6 angka${if (biometricAvailable) " atau gunakan sidik jari" else ""} untuk keluar dari Mode Staf.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = pin,
                    onValueChange = { raw ->
                        pin = raw.filter { it in '0'..'9' }.take(6)
                        errorText = null
                    },
                    enabled = !isLockedOut,
                    label = { Text("PIN 6 angka") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_unlock_pin_input")
                )

                if (biometricAvailable && onRequestBiometric != null && !isLockedOut) {
                    OutlinedButton(
                        onClick = {
                            errorText = null
                            onRequestBiometric { err -> errorText = err }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("staff_unlock_biometric_button")
                    ) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gunakan Sidik Jari", fontWeight = FontWeight.SemiBold)
                    }
                }

                errorText?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.expenseText,
                        modifier = Modifier.testTag("staff_unlock_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isLockedOut && pin.length == 6,
                onClick = {
                    when (val res = onVerifyPin(pin)) {
                        PinVerifyResult.Success -> onDismiss()
                        is PinVerifyResult.Invalid -> {
                            pin = ""
                            errorText = "PIN salah. Sisa percobaan: ${res.remainingAttempts} kali."
                        }
                        is PinVerifyResult.LockedOut -> {
                            pin = ""
                            errorText = "Terlalu banyak salah (5 kali). Terkunci 5 menit."
                        }
                        PinVerifyResult.PinNotConfigured -> {
                            errorText = "PIN belum diatur."
                        }
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("staff_unlock_submit_button")
            ) {
                Text("Buka")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun LockoutWarningBanner(remainingSeconds: Long) {
    val palette = LocalWarungColors.current
    val mins = remainingSeconds / 60L
    val secs = remainingSeconds % 60L
    val formatted = "%02d:%02d".format(mins, secs)
    Surface(
        color = palette.expenseContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staff_pin_lockout_banner")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "PIN terkunci sementara",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.expenseText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Salah 5 kali berturut-turut. Coba lagi dalam $formatted.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.expenseText
            )
        }
    }
}
