package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.model.ALL_CABANG_ID
import com.example.model.Cabang
import com.example.ui.theme.PutihBersih

data class BerandaHeaderState(
    val userDisplayName: String,
    val userPhotoUrl: String?,
    val roleLabel: String,
    val branchLabel: String,
    val canSwitchBranch: Boolean,
    val switchableBranches: List<Cabang>,
    val selectedCabangId: String,
    val isAllBranchesAllowed: Boolean,
    val onSelectCabang: (String) -> Unit,
    val showBell: Boolean,
    val unreadNotificationCount: Int,
    val onOpenNotifications: () -> Unit,
    val isStaffModeActive: Boolean,
    val onExitAction: () -> Unit,
    val exitContentDescription: String,
    val exitTestTag: String,
    val onOpenDrawer: (() -> Unit)? = null
)

/**
 * Header Beranda di atas gradasi vertikal marun -> merah bata -> emas hangat.
 * Berisi baris atas (logo Warung Nyanyak, lonceng + titik merah, ikon keluar)
 * dan baris profil (foto bulat Google / inisial emas + nama + peran • cabang).
 */
@Composable
fun BerandaGradientHeaderContent(
    state: BerandaHeaderState,
    modifier: Modifier = Modifier
) {
    var showBranchMenu by remember { mutableStateOf(false) }
    val onHeaderFg = MaterialTheme.colorScheme.onPrimary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // BARIS ATAS: menu samping (HP), logo Warung Nyanyak + "Warung Nyanyak" (kiri), lonceng + keluar (kanan)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (state.onOpenDrawer != null) {
                    IconButton(
                        onClick = state.onOpenDrawer,
                        modifier = Modifier.testTag("open_side_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = "Buka menu samping",
                            tint = onHeaderFg,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PutihBersih,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, com.example.ui.theme.LocalWarungColors.current.goldAccent.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("topbar_warung_logo")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
                        contentDescription = "Logo Warung Nyanyak",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                            .clip(RoundedCornerShape(9.dp))
                    )
                }

                Text(
                    text = "Warung Nyanyak",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = onHeaderFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                if (state.showBell) {
                    IconButton(
                        onClick = state.onOpenNotifications,
                        modifier = Modifier.testTag("open_notifications_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = if (state.unreadNotificationCount > 0) {
                                    "Notifikasi (${state.unreadNotificationCount} belum dibaca)"
                                } else {
                                    "Notifikasi"
                                },
                                tint = onHeaderFg,
                                modifier = Modifier.size(25.dp)
                            )
                            if (state.unreadNotificationCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(NyanyakPalette.BellDotRed)
                                        .border(1.5.dp, PutihBersih, CircleShape)
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = state.onExitAction,
                    modifier = Modifier.testTag(state.exitTestTag)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = state.exitContentDescription,
                        tint = onHeaderFg,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // BARIS PROFIL: foto bulat Google (atau inisial emas) + nama putih + "Peran • Cabang" (ketuk untuk ganti cabang)
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = state.canSwitchBranch) { showBranchMenu = true }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                    .testTag("header_branch_switcher")
            ) {
                ProfileAvatarCircle(
                    displayName = state.userDisplayName,
                    photoUrl = state.userPhotoUrl
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = state.userDisplayName.ifBlank { state.roleLabel },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = onHeaderFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.isStaffModeActive) {
                            StaffModeBadgePill(label = "Mode Staf")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "${state.roleLabel} • ${state.branchLabel}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = onHeaderFg.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.canSwitchBranch) {
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Pilih cabang",
                                tint = onHeaderFg.copy(alpha = 0.86f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = showBranchMenu && state.canSwitchBranch,
                onDismissRequest = { showBranchMenu = false }
            ) {
                if (state.isAllBranchesAllowed) {
                    DropdownMenuItem(
                        text = { Text("Semua Cabang") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = null
                            )
                        },
                        trailingIcon = if (state.selectedCabangId == ALL_CABANG_ID) {
                            { Icon(Icons.Outlined.Check, contentDescription = null) }
                        } else null,
                        onClick = {
                            state.onSelectCabang(ALL_CABANG_ID)
                            showBranchMenu = false
                        },
                        modifier = Modifier.testTag("branch_option_all")
                    )
                    HorizontalDivider()
                }
                state.switchableBranches.forEach { cabang ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = cabang.displayName,
                                    fontWeight = if (cabang.effectiveId == state.selectedCabangId) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Normal
                                    }
                                )
                                if (!cabang.aktif) {
                                    Text(
                                        text = "Nonaktif",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        },
                        trailingIcon = if (cabang.effectiveId == state.selectedCabangId) {
                            { Icon(Icons.Outlined.Check, contentDescription = null) }
                        } else null,
                        onClick = {
                            state.onSelectCabang(cabang.effectiveId)
                            showBranchMenu = false
                        },
                        modifier = Modifier.testTag("branch_option_${cabang.effectiveId}")
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileAvatarCircle(
    displayName: String,
    photoUrl: String?,
    modifier: Modifier = Modifier
) {
    val initial = remember(displayName) {
        val trimmed = displayName.trim()
        if (trimmed.isEmpty()) "W" else trimmed.first().uppercaseChar().toString()
    }

    Surface(
        shape = CircleShape,
        color = NyanyakPalette.SoftGold,
        border = BorderStroke(1.8.dp, PutihBersih.copy(alpha = 0.85f)),
        shadowElevation = 2.dp,
        modifier = modifier.size(44.dp)
    ) {
        if (!photoUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = photoUrl,
                contentDescription = "Foto profil $displayName",
                contentScale = ContentScale.Crop,
                loading = {
                    InitialAvatarFallback(initial = initial)
                },
                error = {
                    InitialAvatarFallback(initial = initial)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            InitialAvatarFallback(initial = initial)
        }
    }
}

@Composable
private fun InitialAvatarFallback(initial: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NyanyakPalette.SoftGold),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = Color(0xFF4A1816)
        )
    }
}
