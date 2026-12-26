package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ThemeColorMath
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import kotlinx.coroutines.launch

internal fun readableContentColor(background: Color): Color =
    if (ThemeColorMath.relativeLuminance(background) > 0.50) Color(0xFF2B2220) else Color(0xFFFFFFFF)

data class ModernRailItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Slim rounded pill navigation rail with Warung Nyanyak theme gradient
 * (`primaryDark -> primary`), WN logo header, gold active circle highlight,
 * long-press tooltip labels, drawer button, and Keluar button at bottom.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ModernNavRail(
    items: List<ModernRailItem>,
    selectedRoute: String,
    onSelectRoute: (String) -> Unit,
    onOpenFullDrawer: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = palette.primaryDark
    val goldAccent = palette.goldAccent
    val onRail = readableContentColor(primaryDark)
    val onGold = readableContentColor(goldAccent)
    val railShape = RoundedCornerShape(32.dp)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
            .testTag("modern_nav_rail")
    ) {
        Column(
            modifier = Modifier
                .width(72.dp)
                .fillMaxHeight()
                .then(
                    if (lowPower) Modifier else Modifier.shadow(
                        elevation = 8.dp,
                        shape = railShape,
                        ambientColor = primaryDark.copy(alpha = 0.25f),
                        spotColor = primaryDark.copy(alpha = 0.25f)
                    )
                )
                .clip(railShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(primaryDark, primary)
                    )
                )
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Logo WN
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                modifier = Modifier
                    .size(46.dp)
                    .testTag("modern_rail_logo")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
                    contentDescription = "Logo Warung Nyanyak",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Open full side drawer
            RailTooltipIconButton(
                label = "Menu Lengkap",
                icon = Icons.Outlined.Menu,
                selected = false,
                badgeCount = 0,
                activeContainer = goldAccent,
                activeContent = onGold,
                inactiveContent = onRail.copy(alpha = 0.90f),
                testTag = "modern_rail_open_drawer",
                onClick = onOpenFullDrawer
            )

            HorizontalDivider(
                color = onRail.copy(alpha = 0.18f),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )

            // Scrollable navigation items
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items.forEach { item ->
                    val isSelected = item.route == selectedRoute
                    RailTooltipIconButton(
                        label = item.label,
                        icon = item.icon,
                        selected = isSelected,
                        badgeCount = item.badgeCount,
                        activeContainer = goldAccent,
                        activeContent = onGold,
                        inactiveContent = onRail.copy(alpha = 0.88f),
                        testTag = "modern_rail_item_${item.route}",
                        onClick = { onSelectRoute(item.route) }
                    )
                }
            }

            HorizontalDivider(
                color = onRail.copy(alpha = 0.18f),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )

            // Keluar / Akun button
            RailTooltipIconButton(
                label = "Keluar",
                icon = Icons.AutoMirrored.Outlined.Logout,
                selected = false,
                badgeCount = 0,
                activeContainer = goldAccent,
                activeContent = onGold,
                inactiveContent = onRail.copy(alpha = 0.92f),
                testTag = "modern_rail_logout",
                onClick = onLogout
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun RailTooltipIconButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    activeContainer: Color,
    activeContent: Color,
    inactiveContent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val tooltipState = rememberTooltipState()
    val scope = rememberCoroutineScope()

    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                shape = RoundedCornerShape(10.dp),
                shadowElevation = 4.dp
            ) {
                Text(
                    text = label,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        },
        state = tooltipState
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (selected) activeContainer else Color.Transparent)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { scope.launch { tooltipState.show() } }
                )
                .semantics { contentDescription = label }
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            val iconTint = if (selected) activeContent else inactiveContent
            if (badgeCount > 0) {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ) {
                            Text(
                                text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(23.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}
