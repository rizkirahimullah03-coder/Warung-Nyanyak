package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Placeholder kerangka (skeleton) ringan tanpa blur/shader berat,
 * agar tampilan langsung terasa responsif saat data dimuat dari cache/jaringan.
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    cornerRadius: Dp = 8.dp
) {
    val color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(color)
    )
}

@Composable
fun TransactionListSkeleton(
    count: Int = 5,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("transaction_list_skeleton")
    ) {
        repeat(count) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.58f), height = 14.dp)
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.38f), height = 11.dp)
                }
                Spacer(Modifier.width(12.dp))
                SkeletonBox(modifier = Modifier.width(74.dp), height = 16.dp)
            }
        }
    }
}

@Composable
fun BerandaCardsSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("beranda_cards_skeleton")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp)
        ) {
            SkeletonBox(modifier = Modifier.width(120.dp), height = 16.dp)
            SkeletonBox(modifier = Modifier.width(180.dp), height = 12.dp)
            Spacer(Modifier.height(6.dp))
            SkeletonBox(modifier = Modifier.width(210.dp), height = 28.dp, cornerRadius = 10.dp)
        }
        TransactionListSkeleton(count = 3)
    }
}

@Composable
fun KasirMenuGridSkeleton(
    rows: Int = 3,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("kasir_grid_skeleton")
    ) {
        repeat(rows) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(2) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(10.dp)
                    ) {
                        SkeletonBox(
                            modifier = Modifier.fillMaxWidth(),
                            height = 88.dp,
                            cornerRadius = 12.dp
                        )
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.75f), height = 14.dp)
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.45f), height = 12.dp)
                    }
                }
            }
        }
    }
}
