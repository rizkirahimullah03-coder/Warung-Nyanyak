package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ApprovalAuditLog
import com.example.model.AuditReportBuilder
import com.example.model.BackupStatusSettings
import com.example.model.BillingSettings
import com.example.model.BranchTargetSettings
import com.example.model.MenuRecipe
import com.example.model.ProfitAndLossCalculator
import com.example.model.SalesOrder
import com.example.model.StockItem
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.theme.LocalWarungColors
import com.example.util.Formatters
import com.example.util.KitchenTicketPrinter

@Composable
fun LabaRugiSection(
    userRole: UserRole,
    branchLabel: String,
    periodTitle: String,
    periodSubtitle: String,
    transactions: List<WarungTransaction>,
    salesOrders: List<SalesOrder>,
    menuCostsByMenuId: Map<String, Long>,
    recipes: List<MenuRecipe>,
    stockItems: List<StockItem>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (userRole == UserRole.STAF) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.Assessment, contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Laporan Laba Rugi khusus CEO/Owner.")
        }
        return
    }

    val context = LocalContext.current
    val palette = LocalWarungColors.current
    val report = remember(transactions, salesOrders, menuCostsByMenuId, recipes, stockItems, periodTitle, periodSubtitle) {
        ProfitAndLossCalculator.compute(
            periodTitle = periodTitle,
            periodSubtitle = periodSubtitle,
            periodTransactions = transactions,
            periodOrders = salesOrders,
            menuCostsByMenuId = menuCostsByMenuId,
            recipesByMenuId = recipes.associateBy { it.menuId },
            stockById = stockItems.associateBy { it.id }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Laporan Laba Rugi",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "$branchLabel • ${report.periodTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val file = KitchenTicketPrinter.exportProfitAndLossPdf(context, report, branchLabel)
                                KitchenTicketPrinter.shareFileToWhatsAppOrChooser(
                                    context, file, KitchenTicketPrinter.MIME_PDF,
                                    "Laporan Laba Rugi $branchLabel - ${report.periodTitle}"
                                )
                                onNotify("PDF Laba Rugi siap dibagikan.")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pnl_export_pdf")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val file = KitchenTicketPrinter.exportProfitAndLossXlsx(context, report, branchLabel)
                                KitchenTicketPrinter.shareFileToWhatsAppOrChooser(
                                    context, file, KitchenTicketPrinter.MIME_XLSX,
                                    "Excel Laba Rugi $branchLabel - ${report.periodTitle}"
                                )
                                onNotify("Excel Laba Rugi siap dibagikan.")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pnl_export_xlsx")
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Excel")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pendapatan", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    PnlRow("Penjualan Kotor", report.grossSales)
                    PnlRow("Diskon & Promo", -report.discounts, isNegative = report.discounts > 0)
                    PnlRow("Potongan Platform (Makol)", -report.platformFees, isNegative = report.platformFees > 0)
                    PnlRow("Pajak (PPN) Dipungut", report.taxCollected)
                    PnlRow("Biaya Layanan", report.serviceChargeCollected)
                    PnlRow("Pembulatan", report.roundingAdjustment)
                    HorizontalDivider()
                    PnlRow("Penjualan Bersih", report.netSales, bold = true)
                    Spacer(modifier = Modifier.height(6.dp))
                    PnlRow("HPP (Harga Pokok Penjualan)", -report.hpp, isNegative = report.hpp > 0)
                    HorizontalDivider()
                    PnlRow(
                        "Laba Kotor",
                        report.grossProfit,
                        bold = true,
                        highlightColor = if (report.grossProfit >= 0) palette.income else MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Beban Operasional per Kategori", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    if (report.operatingExpensesByCategory.isEmpty()) {
                        Text(
                            "Belum ada pengeluaran operasional.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        report.operatingExpensesByCategory.forEach { (cat, amt) ->
                            PnlRow(cat, -amt, isNegative = true)
                        }
                    }
                    HorizontalDivider()
                    PnlRow("Total Beban Operasional", -report.totalOperatingExpenses, bold = true, isNegative = true)
                    Spacer(modifier = Modifier.height(6.dp))
                    PnlRow(
                        "LABA BERSIH",
                        report.netProfit,
                        bold = true,
                        highlightColor = if (report.netProfit >= 0) palette.income else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun PnlRow(
    label: String,
    amount: Long,
    bold: Boolean = false,
    isNegative: Boolean = false,
    highlightColor: androidx.compose.ui.graphics.Color? = null
) {
    val style = if (bold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    else MaterialTheme.typography.bodyMedium
    val color = highlightColor ?: if (isNegative && amount < 0L) MaterialTheme.colorScheme.error
    else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = style, modifier = Modifier.weight(1f))
        Text(Formatters.formatRupiah(amount), style = style, color = color)
    }
}

@Composable
fun PembatalanDiskonSection(
    userRole: UserRole,
    logs: List<ApprovalAuditLog>,
    modifier: Modifier = Modifier
) {
    if (userRole == UserRole.STAF) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Laporan Pembatalan & Diskon khusus CEO/Owner.")
        }
        return
    }

    val summaries = remember(logs) { AuditReportBuilder.summarizeByCashier(logs) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "Laporan Pembatalan & Diskon",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                "Rekap tindakan yang memerlukan PIN persetujuan per kasir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(summaries, key = { it.cashierName }) { sum ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(sum.cashierName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "Batal: ${sum.cancelCount} (${Formatters.formatRupiah(sum.cancelAmount)}) • Retur: ${sum.returnCount} (${Formatters.formatRupiah(sum.returnAmount)})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Hapus Dapur: ${sum.kitchenDeleteCount} • Diskon Besar: ${sum.largeDiscountCount} (${Formatters.formatRupiah(sum.totalDiscountAmount)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Log Rincian", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }
        if (logs.isEmpty()) {
            item {
                Text(
                    "Belum ada log pembatalan atau diskon besar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(logs, key = { it.id }) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${log.actionEnum.label} • ${log.referenceLabel}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            "Kasir: ${log.cashierName} • Peny.: ${log.approverName} (${log.approverRole})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Alasan: ${log.reason} • ${log.dateKey}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SalesTargetBerandaCard(
    dailySales: Long,
    monthlySales: Long,
    target: BranchTargetSettings,
    modifier: Modifier = Modifier
) {
    if (target.dailyTarget <= 0L && target.monthlyTarget <= 0L) return
    val palette = LocalWarungColors.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Flag, contentDescription = null, tint = palette.gold)
                Text(
                    "Target Penjualan Cabang",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            if (target.dailyTarget > 0L) {
                val pct = (dailySales.toFloat() / target.dailyTarget.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Hari Ini", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${Formatters.formatRupiah(dailySales)} / ${Formatters.formatRupiah(target.dailyTarget)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                }
            }
            if (target.monthlyTarget > 0L) {
                val pct = (monthlySales.toFloat() / target.monthlyTarget.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Bulan Ini", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${Formatters.formatRupiah(monthlySales)} / ${Formatters.formatRupiah(target.monthlyTarget)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RestaurantSettingsCard(
    billing: BillingSettings,
    target: BranchTargetSettings,
    backupStatus: BackupStatusSettings,
    isSaving: Boolean,
    onSaveBilling: (BillingSettings) -> Unit,
    onSaveTarget: (daily: Long, monthly: Long) -> Unit,
    onBackupNow: () -> Unit
) {
    var ppnOn by remember(billing.ppnEnabled) { mutableStateOf(billing.ppnEnabled) }
    var ppnText by remember(billing.ppnPercent) { mutableStateOf(billing.ppnPercent.toString()) }
    var svcOn by remember(billing.serviceChargeEnabled) { mutableStateOf(billing.serviceChargeEnabled) }
    var svcText by remember(billing.serviceChargePercent) { mutableStateOf(billing.serviceChargePercent.toString()) }
    var svcDineInOnly by remember(billing.serviceChargeDineInOnly) { mutableStateOf(billing.serviceChargeDineInOnly) }
    var roundOn by remember(billing.roundingEnabled) { mutableStateOf(billing.roundingEnabled) }
    var autoPrintKitchen by remember(billing.autoPrintKitchenTicket) { mutableStateOf(billing.autoPrintKitchenTicket) }
    var digestOn by remember(billing.dailySummaryEnabled) { mutableStateOf(billing.dailySummaryEnabled) }
    var digestTime by remember(billing.dailySummaryTime) { mutableStateOf(billing.dailySummaryTime) }
    var backupOn by remember(billing.autoBackupEnabled) { mutableStateOf(billing.autoBackupEnabled) }
    var backupTime by remember(billing.autoBackupTime) { mutableStateOf(billing.autoBackupTime) }
    var dailyTargetText by remember(target.dailyTarget) { mutableStateOf(if (target.dailyTarget > 0) target.dailyTarget.toString() else "") }
    var monthlyTargetText by remember(target.monthlyTarget) { mutableStateOf(if (target.monthlyTarget > 0) target.monthlyTarget.toString() else "") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Percent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Pajak, Layanan, Pembulatan & Otomasi",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            SettingSwitch("Aktifkan PPN", ppnOn) { ppnOn = it }
            if (ppnOn) {
                OutlinedTextField(
                    value = ppnText,
                    onValueChange = { ppnText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Persentase PPN (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SettingSwitch("Aktifkan Biaya Layanan", svcOn) { svcOn = it }
            if (svcOn) {
                OutlinedTextField(
                    value = svcText,
                    onValueChange = { svcText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Biaya Layanan (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SettingSwitch("Khusus Makan di Tempat", svcDineInOnly) { svcDineInOnly = it }
            }
            SettingSwitch("Pembulatan Total ke Rp100 terdekat", roundOn) { roundOn = it }
            SettingSwitch("Cetak Tiket Dapur otomatis saat bayar", autoPrintKitchen) { autoPrintKitchen = it }

            HorizontalDivider()
            SettingSwitch("Ringkasan Harian otomatis (CEO/Owner)", digestOn) { digestOn = it }
            if (digestOn) {
                OutlinedTextField(
                    value = digestTime,
                    onValueChange = { digestTime = it.take(5) },
                    label = { Text("Jam Ringkasan (HH:mm WIB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SettingSwitch("Cadangan Harian ke Google Sheets", backupOn) { backupOn = it }
            if (backupOn) {
                OutlinedTextField(
                    value = backupTime,
                    onValueChange = { backupTime = it.take(5) },
                    label = { Text("Jam Cadangan (HH:mm WIB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (backupStatus.lastBackupAtMillis > 0L || backupStatus.lastBackupStatus.isNotBlank()) {
                Text(
                    "Cadangan terakhir: ${backupStatus.lastBackupStatus.ifBlank { "-" }} • ${Formatters.formatDateTimeFromMillis(backupStatus.lastBackupAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSaveBilling(
                            billing.copy(
                                ppnEnabled = ppnOn,
                                ppnPercent = ppnText.toDoubleOrNull() ?: 11.0,
                                serviceChargeEnabled = svcOn,
                                serviceChargePercent = svcText.toDoubleOrNull() ?: 5.0,
                                serviceChargeDineInOnly = svcDineInOnly,
                                roundingEnabled = roundOn,
                                autoPrintKitchenTicket = autoPrintKitchen,
                                dailySummaryEnabled = digestOn,
                                dailySummaryTime = BillingSettings.normalizeTime(digestTime, "22:00"),
                                autoBackupEnabled = backupOn,
                                autoBackupTime = BillingSettings.normalizeTime(backupTime, "22:30")
                            )
                        )
                    },
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("billing_save_button")
                ) { Text("Simpan") }
                OutlinedButton(
                    onClick = onBackupNow,
                    enabled = !isSaving,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("backup_now_button")
                ) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cadangkan")
                }
            }

            HorizontalDivider()
            Text("Target Penjualan Cabang", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dailyTargetText,
                    onValueChange = { dailyTargetText = it.filter { c -> c.isDigit() } },
                    label = { Text("Target Harian (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = monthlyTargetText,
                    onValueChange = { monthlyTargetText = it.filter { c -> c.isDigit() } },
                    label = { Text("Target Bulanan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedButton(
                onClick = {
                    onSaveTarget(
                        dailyTargetText.toLongOrNull() ?: 0L,
                        monthlyTargetText.toLongOrNull() ?: 0L
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("target_save_button")
            ) { Text("Simpan Target Penjualan") }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
