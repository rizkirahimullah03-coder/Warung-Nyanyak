package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.Cabang
import com.example.model.CashClosingRecord
import com.example.model.DebtRecord
import com.example.model.EntryKind
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

data class PairedPrinter(
    val name: String,
    val address: String
)

enum class PrinterConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

object BluetoothPrinterHelper {
    val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val PREFS_NAME = "kas_warung_printer_prefs"
    private const val KEY_ADDRESS = "saved_printer_address"
    private const val KEY_NAME = "saved_printer_name"
    private const val DEFAULT_CHUNK_SIZE = 160
    private val TEXT_CHARSET: Charset = Charset.forName("CP437")

    private val _connectionState = MutableStateFlow(PrinterConnectionState.DISCONNECTED)
    val connectionState: StateFlow<PrinterConnectionState> = _connectionState.asStateFlow()

    private val _lastStatusMessage = MutableStateFlow<String?>(null)
    val lastStatusMessage: StateFlow<String?> = _lastStatusMessage.asStateFlow()

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }

    fun hasConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun bluetoothAdapter(context: Context): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter ?: @Suppress("DEPRECATION") BluetoothAdapter.getDefaultAdapter()
    }

    fun isBluetoothSupported(context: Context): Boolean = bluetoothAdapter(context) != null

    fun isBluetoothEnabled(context: Context): Boolean {
        return try {
            bluetoothAdapter(context)?.isEnabled == true
        } catch (_: SecurityException) {
            false
        }
    }

    fun getSavedPrinter(context: Context): PairedPrinter? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val address = prefs.getString(KEY_ADDRESS, null)?.takeIf { it.isNotBlank() } ?: return null
        val name = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() } ?: "Printer Bluetooth"
        return PairedPrinter(name = name, address = address)
    }

    fun savePrinter(context: Context, printer: PairedPrinter) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ADDRESS, printer.address)
            .putString(KEY_NAME, printer.name)
            .apply()
    }

    fun clearSavedPrinter(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ADDRESS)
            .remove(KEY_NAME)
            .apply()
        _connectionState.value = PrinterConnectionState.DISCONNECTED
        _lastStatusMessage.value = "Printer diputuskan."
    }

    fun disconnect() {
        _connectionState.value = PrinterConnectionState.DISCONNECTED
        _lastStatusMessage.value = "Koneksi printer diputuskan."
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(context: Context): Result<List<PairedPrinter>> {
        val adapter = bluetoothAdapter(context)
            ?: return Result.failure(IllegalStateException("Perangkat ini tidak memiliki Bluetooth."))
        if (!hasConnectPermission(context)) {
            return Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth sedang mati. Aktifkan Bluetooth terlebih dahulu."))
        }
        return try {
            val devices = adapter.bondedDevices.orEmpty()
                .map { device ->
                    PairedPrinter(
                        name = device.name?.takeIf { it.isNotBlank() } ?: "Perangkat ${device.address.takeLast(5)}",
                        address = device.address
                    )
                }
                .sortedWith(
                    compareByDescending<PairedPrinter> { looksLikePrinter(it.name) }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
                )
            Result.success(devices)
        } catch (e: SecurityException) {
            Result.failure(SecurityException("Izin Bluetooth ditolak: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Gagal membaca daftar Bluetooth: ${e.message}", e))
        }
    }

    @SuppressLint("MissingPermission")
    fun verifyConnection(context: Context, printer: PairedPrinter): Result<Unit> {
        val adapter = bluetoothAdapter(context)
            ?: return Result.failure(IllegalStateException("Perangkat ini tidak memiliki Bluetooth."))
        if (!hasConnectPermission(context)) {
            return Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth sedang mati. Aktifkan Bluetooth terlebih dahulu."))
        }
        _connectionState.value = PrinterConnectionState.CONNECTING
        var socket: BluetoothSocket? = null
        return try {
            val device = adapter.getRemoteDevice(printer.address)
            try {
                if (adapter.isDiscovering) adapter.cancelDiscovery()
            } catch (_: Throwable) {
            }
            socket = openPrinterSocket(device)
            savePrinter(context, printer)
            _connectionState.value = PrinterConnectionState.CONNECTED
            _lastStatusMessage.value = "Terhubung ke ${printer.name}."
            Result.success(Unit)
        } catch (e: Throwable) {
            _connectionState.value = PrinterConnectionState.DISCONNECTED
            val msg = "Gagal terhubung ke ${printer.name}. Pastikan printer menyala & sudah paired."
            _lastStatusMessage.value = msg
            Result.failure(IOException(msg, e))
        } finally {
            try {
                socket?.close()
            } catch (_: IOException) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun printBytes(
        context: Context,
        printer: PairedPrinter,
        payload: ByteArray,
        chunkSize: Int = DEFAULT_CHUNK_SIZE
    ): Result<Unit> {
        val adapter = bluetoothAdapter(context)
            ?: return Result.failure(IllegalStateException("Perangkat ini tidak memiliki Bluetooth."))
        if (!hasConnectPermission(context)) {
            _connectionState.value = PrinterConnectionState.DISCONNECTED
            return Result.failure(SecurityException("Izin Bluetooth belum diberikan. Tekan 'Hubungkan Printer Bluetooth' untuk mengizinkan."))
        }
        if (!adapter.isEnabled) {
            _connectionState.value = PrinterConnectionState.DISCONNECTED
            return Result.failure(IllegalStateException("Bluetooth sedang mati. Aktifkan Bluetooth di HP terlebih dahulu."))
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(printer.address)
        } catch (e: Exception) {
            _connectionState.value = PrinterConnectionState.DISCONNECTED
            return Result.failure(IllegalStateException("Alamat printer tidak valid: ${printer.address}", e))
        }

        try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
        } catch (_: Throwable) {
            // Aman diabaikan jika izin SCAN tidak aktif pada beberapa ROM
        }

        _connectionState.value = PrinterConnectionState.CONNECTING
        var socket: BluetoothSocket? = null
        return try {
            socket = openPrinterSocket(device)
            val out = socket.outputStream
            val safeChunk = chunkSize.coerceIn(100, 180)
            var offset = 0
            while (offset < payload.size) {
                val end = (offset + safeChunk).coerceAtMost(payload.size)
                out.write(payload, offset, end - offset)
                out.flush()
                offset = end
                if (offset < payload.size) {
                    Thread.sleep(16L)
                }
            }
            Thread.sleep(240L)
            _connectionState.value = PrinterConnectionState.CONNECTED
            _lastStatusMessage.value = "Struk dicetak ke ${printer.name}."
            Result.success(Unit)
        } catch (e: SecurityException) {
            _connectionState.value = PrinterConnectionState.DISCONNECTED
            _lastStatusMessage.value = "Izin Bluetooth ditolak."
            Result.failure(SecurityException("Izin Bluetooth ditolak: ${e.message}", e))
        } catch (e: IOException) {
            _connectionState.value = PrinterConnectionState.DISCONNECTED
            val msg = "Gagal terhubung ke ${printer.name}. Pastikan printer menyala, kertas terpasang, dan sudah dipasangkan (paired) di Bluetooth HP."
            _lastStatusMessage.value = msg
            Result.failure(IOException(msg, e))
        } catch (e: Exception) {
            _connectionState.value = PrinterConnectionState.DISCONNECTED
            val msg = "Gagal mencetak ke ${printer.name}: ${e.message}"
            _lastStatusMessage.value = msg
            Result.failure(IllegalStateException(msg, e))
        } finally {
            try {
                socket?.close()
            } catch (_: IOException) {
            }
        }
    }

    fun printPosOrderDirect(context: Context, order: SalesOrder, cabang: Cabang? = null): Result<Unit> {
        val printer = getSavedPrinter(context)
            ?: return Result.failure(IllegalStateException("Printer belum terhubung"))
        val settings = PrinterSettingsManager.load(context)
        val payload = buildPosOrderEscPos(context, order, settings, cabang)
        return printBytes(context, printer, payload)
    }

    fun printBonDirect(
        context: Context,
        invoice: com.example.model.InvoiceRecord,
        bank: com.example.model.InvoiceBankSettings,
        cabang: Cabang? = null
    ): Result<Unit> {
        val printer = getSavedPrinter(context)
            ?: return Result.failure(IllegalStateException("Printer belum terhubung"))
        val settings = PrinterSettingsManager.load(context).copy(paperWidthMm = 80)
        val payload = buildBonEscPos(context, invoice, bank, settings, cabang)
        return printBytes(context, printer, payload)
    }

    fun buildBonEscPos(
        context: Context,
        invoice: com.example.model.InvoiceRecord,
        bank: com.example.model.InvoiceBankSettings,
        settings: PrinterSettings = PrinterSettingsManager.load(context).copy(paperWidthMm = 80),
        cabang: Cabang? = null
    ): ByteArray {
        val buf = EscPosBuilder(settings.charWidth)
        buf.init()
        buf.appendLogo(context, is80mm = true, showLogo = settings.printLogo)
        buf.appendBranchHeader(cabang, settings, fallbackBranchName = invoice.cabangName)
        buf.divider()
        buf.centerBold("BON / FAKTUR")
        buf.pair("No. Bon", invoice.invoiceNumber)
        buf.pair("Tanggal", Formatters.formatDateIndonesian(invoice.dateKey))
        buf.pair("Kepada", invoice.customerName)
        if (invoice.customerAddress.isNotBlank()) buf.left("Alamat: ${invoice.customerAddress}")
        buf.pairBold("Status", invoice.statusEnum.label)
        if (invoice.isSettled && invoice.paymentMethod.isNotBlank()) {
            buf.pair("Metode", invoice.paymentMethod)
        } else if (invoice.dueDateKey.isNotBlank()) {
            buf.pair("Jatuh Tempo", Formatters.formatDateIndonesian(invoice.dueDateKey))
        }
        buf.divider()
        invoice.parseItems().forEach { item ->
            buf.left(item.name)
            buf.pair(
                "  ${item.safeQty} x ${Formatters.formatRupiah(item.safeUnitPrice, withPrefix = false)}",
                Formatters.formatRupiah(item.lineTotal)
            )
        }
        buf.divider()
        buf.pair("Subtotal", Formatters.formatRupiah(invoice.subtotal))
        if (invoice.discountAmount > 0L) {
            buf.pair("Diskon", "-${Formatters.formatRupiah(invoice.discountAmount)}")
        }
        buf.pairBold("TOTAL", Formatters.formatRupiah(invoice.totalAmount))
        if (invoice.showBankBox) {
            buf.divider()
            buf.centerBold(bank.bankName.ifBlank { com.example.model.InvoiceBankSettings.DEFAULT_BANK_NAME })
            buf.centerBold("No. Rek: ${bank.accountNumber.ifBlank { com.example.model.InvoiceBankSettings.DEFAULT_ACCOUNT_NUMBER }}")
            buf.center("a/n ${bank.accountOwner.ifBlank { com.example.model.InvoiceBankSettings.DEFAULT_ACCOUNT_OWNER }}")
        }
        buf.divider()
        buf.center("Cetak: ${nowDisplay()}")
        buf.center("Terima kasih!")
        buf.feed(3)
        if (settings.autoCut) buf.cutPaper()
        return buf.toByteArray()
    }

    @SuppressLint("MissingPermission")
    private fun openPrinterSocket(device: BluetoothDevice): BluetoothSocket {
        val primary = try {
            val s = device.createRfcommSocketToServiceRecord(SPP_UUID)
            s.connect()
            s
        } catch (primaryErr: IOException) {
            try {
                val fallbackMethod = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                val fallback = fallbackMethod.invoke(device, 1) as BluetoothSocket
                fallback.connect()
                fallback
            } catch (_: Throwable) {
                throw primaryErr
            }
        }
        return primary
    }

    fun looksLikePrinter(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return listOf(
            "print", "rpp", "eppos", "mpt", "panda", "vsc", "thermal",
            "pos", "zj-", "bt-", "58", "80", "epson", "star", "xprinter", "iware"
        ).any { lower.contains(it) }
    }

    fun buildTestReceiptEscPos(
        context: Context,
        printerName: String,
        settings: PrinterSettings = PrinterSettingsManager.load(context),
        cabang: Cabang? = null
    ): ByteArray {
        val buf = EscPosBuilder(settings.charWidth)
        buf.init()
        buf.appendLogo(context, settings.is80mm, showLogo = settings.printLogo)
        buf.appendBranchHeader(cabang, settings)
        buf.divider()
        buf.centerBold("TES CETAK BERHASIL")
        buf.pair("Printer", printerName.take(if (settings.is80mm) 28 else 18))
        buf.pair("Ukuran Kertas", "${settings.paperWidthMm} mm (${settings.charWidth} kar)")
        buf.pair("Potong Otomatis", if (settings.autoCut) "Aktif" else "Nonaktif")
        buf.pair("Salinan", "${settings.safeCopies}x")
        buf.pair("Waktu", nowDisplay())
        buf.divider()
        buf.center("Koneksi Bluetooth siap dipakai.")
        buf.feed(3)
        if (settings.autoCut) buf.cutPaper()
        if (settings.openCashDrawer) buf.openCashDrawer()
        return buf.toByteArray()
    }

    /**
     * Menghasilkan baris teks polos struk Kasir persis seperti yang dikirim ke printer ESC/POS,
     * memudahkan pengujian lebar kolom (32 kar untuk 58 mm, 48 kar untuk 80 mm) & rata kanan nominal.
     */
    fun formatPosOrderPreviewLines(
        order: SalesOrder,
        settings: PrinterSettings,
        cabang: Cabang? = null,
        printTimestamp: String = nowDisplay()
    ): List<String> {
        val width = settings.charWidth
        val buf = EscPosBuilder(width)
        val lines = mutableListOf<String>()
        val recorder = object {
            fun center(t: String) = buf.wrapPublic(t, width).forEach { w ->
                val pad = ((width - w.length) / 2).coerceAtLeast(0)
                lines.add(" ".repeat(pad) + w)
            }
            fun left(t: String) = buf.wrapPublic(t, width).forEach { lines.add(it) }
            fun pair(l: String, r: String) = lines.add(buf.formatPairPublic(l, r))
            fun divider() = lines.add("-".repeat(width))
        }
        val (headerTitle, address, phone) = resolveBranchHeader(cabang, settings, order.cabangName)
        recorder.center(headerTitle.uppercase(Locale.ROOT))
        if (address.isNotBlank()) recorder.center(address)
        if (phone.isNotBlank()) recorder.center("Telp: $phone")
        recorder.divider()
        val typeText = formatOrderTypeLabel(order)
        recorder.pair("No. Struk", order.receiptNumber)
        recorder.pair("Tanggal", "${Formatters.formatDateIndonesian(order.dateKey)} ${Formatters.formatTimeFromMillis(order.orderAtMillis)}")
        recorder.pair("Jenis", typeText)
        recorder.pair("Kasir", order.cashierName.ifBlank { "-" })
        if (order.queueNumber.isNotBlank()) {
            recorder.divider()
            recorder.center("ANTRIAN ${order.queueNumber.trim().uppercase(Locale.ROOT)}")
        }
        recorder.divider()
        val items = order.parseItems()
        val totalQty = items.sumOf { it.qty }
        items.forEach { item ->
            recorder.left(item.menuName)
            if (item.variantsLabel.isNotBlank()) recorder.left("  ${item.variantsLabel}")
            if (item.note.isNotBlank()) recorder.left("  Catatan: ${item.note}")
            recorder.pair(
                "  ${item.qty} x ${Formatters.formatRupiah(item.effectiveUnitPrice, withPrefix = false)}",
                Formatters.formatRupiah(item.lineTotal)
            )
        }
        recorder.divider()
        recorder.pair("Jumlah Item", "$totalQty item")
        recorder.pair("Subtotal", Formatters.formatRupiah(order.subtotal))
        if (order.discountAmount > 0L) {
            recorder.pair("Diskon", "-${Formatters.formatRupiah(order.discountAmount)}")
        }
        if (order.orderTypeEnum == OrderType.MAKOL && order.platformFee > 0L) {
            recorder.pair("Pot. ${order.platformName}", "-${Formatters.formatRupiah(order.platformFee)}")
            recorder.pair("BERSIH", Formatters.formatRupiah(order.netAfterPlatformFee))
        } else {
            recorder.pair("TOTAL", Formatters.formatRupiah(order.finalTotal))
        }
        val splits = order.parsePayments()
        val isCash = order.paymentMethod.contains("Tunai", ignoreCase = true)
        val isPaidNonCash = isOrderPaidNonCash(order)
        recorder.pair("Metode Bayar", order.paymentMethod)
        if (splits.size > 1) {
            splits.forEach { sp ->
                recorder.pair("  ${sp.method}", Formatters.formatRupiah(sp.amount))
            }
        }
        recorder.pair("Dibayar", Formatters.formatRupiah(order.paidAmount))
        if (isCash && order.changeAmount > 0L) {
            recorder.pair("Kembalian", Formatters.formatRupiah(order.changeAmount))
        }
        if (isPaidNonCash) {
            recorder.center("LUNAS - ${order.paymentMethod.uppercase(Locale.ROOT)}")
        }
        if (order.remainingPreOrderDue > 0L) {
            recorder.pair("SISA PO", Formatters.formatRupiah(order.remainingPreOrderDue))
        }
        if (order.note.isNotBlank()) {
            recorder.divider()
            recorder.left("Catatan: ${order.note}")
        }
        recorder.divider()
        recorder.center("Cetak: $printTimestamp")
        recorder.center("Terima kasih, selamat menikmati!")
        if (settings.footerText.isNotBlank()) {
            recorder.center(settings.footerText.trim())
        }
        return lines
    }

    internal fun resolveBranchHeader(
        cabang: Cabang?,
        settings: PrinterSettings,
        fallbackBranchName: String = ""
    ): Triple<String, String, String> {
        val rawKepala = cabang?.kepalaStruk?.trim().orEmpty()
        val branchName = cabang?.nama?.trim()?.takeIf { it.isNotBlank() } ?: fallbackBranchName.trim()
        val headerTitle = when {
            rawKepala.isNotBlank() -> rawKepala
            branchName.isNotBlank() -> "Warung Nyanyak - $branchName"
            else -> "Warung Nyanyak"
        }
        val address = cabang?.alamat?.trim()?.takeIf { it.isNotBlank() } ?: settings.storeAddress.trim()
        val phone = cabang?.telepon?.trim().orEmpty()
        return Triple(headerTitle, address, phone)
    }

    internal fun formatOrderTypeLabel(order: SalesOrder): String = when (order.orderTypeEnum) {
        OrderType.MAKAN_DI_TEMPAT -> if (order.tableNumber.isNotBlank()) "Makan di Tempat (Meja ${order.tableNumber})" else "Makan di Tempat"
        OrderType.MAKOL -> "Makol (${order.platformName})"
        OrderType.PRE_ORDER -> "Pre-Order (${Formatters.formatDateIndonesian(order.pickupDateKey)})"
        OrderType.BAWA_PULANG -> "Bawa Pulang"
    }

    internal fun isOrderPaidNonCash(order: SalesOrder): Boolean {
        val method = order.paymentMethod
        val nonCash = method.contains("QRIS", ignoreCase = true) ||
            method.contains("Transfer", ignoreCase = true)
        return nonCash &&
            order.paidAmount >= order.finalTotal &&
            order.finalTotal > 0L &&
            order.orderStatusEnum != OrderStatus.CANCELLED
    }

    fun buildPosOrderEscPos(
        context: Context,
        order: SalesOrder,
        settings: PrinterSettings = PrinterSettingsManager.load(context),
        cabang: Cabang? = null
    ): ByteArray {
        val items = order.parseItems()
        val totalQty = items.sumOf { it.qty }
        val splits = order.parsePayments()
        val typeText = formatOrderTypeLabel(order)
        val isCash = order.paymentMethod.contains("Tunai", ignoreCase = true)
        val isPaidNonCash = isOrderPaidNonCash(order)
        val printTimestamp = nowDisplay()

        val allCopies = ByteArrayOutputStream()
        repeat(settings.safeCopies) { copyIdx ->
            val buf = EscPosBuilder(settings.charWidth)
            buf.init()
            if (copyIdx == 0 && settings.openCashDrawer) {
                buf.openCashDrawer()
            }
            buf.appendLogo(context, settings.is80mm, showLogo = settings.printLogo)
            buf.appendBranchHeader(cabang, settings, fallbackBranchName = order.cabangName)
            buf.divider()
            buf.pair("No. Struk", order.receiptNumber)
            buf.pair("Tanggal", "${Formatters.formatDateIndonesian(order.dateKey)} ${Formatters.formatTimeFromMillis(order.orderAtMillis)}")
            buf.pair("Jenis", typeText)
            buf.pair("Kasir", order.cashierName.ifBlank { "-" })
            if (settings.safeCopies > 1) {
                buf.pair("Salinan", "${copyIdx + 1}/${settings.safeCopies}")
            }
            if (order.queueNumber.isNotBlank()) {
                buf.divider()
                buf.bigCenterBold("ANTRIAN ${order.queueNumber.trim().uppercase(Locale.ROOT)}")
            }
            buf.divider()
            items.forEach { item ->
                buf.left(item.menuName)
                if (item.variantsLabel.isNotBlank()) buf.left("  ${item.variantsLabel}")
                if (item.note.isNotBlank()) buf.left("  Catatan: ${item.note}")
                buf.pair(
                    "  ${item.qty} x ${Formatters.formatRupiah(item.effectiveUnitPrice, withPrefix = false)}",
                    Formatters.formatRupiah(item.lineTotal)
                )
            }
            buf.divider()
            buf.pair("Jumlah Item", "$totalQty item")
            buf.pair("Subtotal", Formatters.formatRupiah(order.subtotal))
            if (order.discountAmount > 0L) {
                buf.pair("Diskon", "-${Formatters.formatRupiah(order.discountAmount)}")
            }
            if (order.orderTypeEnum == OrderType.MAKOL && order.platformFee > 0L) {
                buf.pair("Pot. ${order.platformName}", "-${Formatters.formatRupiah(order.platformFee)}")
                buf.pairBold("BERSIH", Formatters.formatRupiah(order.netAfterPlatformFee))
            } else {
                buf.pairBold("TOTAL", Formatters.formatRupiah(order.finalTotal))
            }
            buf.pair("Metode Bayar", order.paymentMethod)
            if (splits.size > 1) {
                splits.forEach { sp ->
                    buf.pair("  ${sp.method}", Formatters.formatRupiah(sp.amount))
                }
            }
            buf.pair("Dibayar", Formatters.formatRupiah(order.paidAmount))
            if (isCash && order.changeAmount > 0L) {
                buf.pairBold("Kembalian", Formatters.formatRupiah(order.changeAmount))
            }
            if (isPaidNonCash) {
                buf.centerBold("LUNAS - ${order.paymentMethod.uppercase(Locale.ROOT)}")
            }
            if (order.remainingPreOrderDue > 0L) {
                buf.pairBold("SISA PO", Formatters.formatRupiah(order.remainingPreOrderDue))
            }
            if (order.note.isNotBlank()) {
                buf.divider()
                buf.left("Catatan: ${order.note}")
            }
            buf.divider()
            buf.center("Cetak: $printTimestamp")
            buf.center("Terima kasih, selamat menikmati!")
            if (settings.footerText.isNotBlank()) {
                buf.center(settings.footerText.trim())
            }
            buf.feed(2)
            if (settings.autoCut) buf.cutPaper()
            allCopies.write(buf.toByteArray())
        }
        return allCopies.toByteArray()
    }

    fun buildTransactionEscPos(
        context: Context,
        tx: WarungTransaction,
        settings: PrinterSettings = PrinterSettingsManager.load(context),
        cabang: Cabang? = null
    ): ByteArray {
        val buf = EscPosBuilder(settings.charWidth)
        buf.init()
        buf.appendLogo(context, settings.is80mm, showLogo = settings.printLogo)
        buf.appendBranchHeader(cabang, settings)
        buf.divider()
        buf.centerBold("STRUK TRANSAKSI")
        if (!cabang?.nama.isNullOrBlank()) buf.pair("Cabang", cabang!!.nama)
        buf.pair("Tgl", Formatters.formatDateIndonesian(tx.dateKey))
        val jam = Formatters.formatTimeFromMillis(tx.transactionAtMillis)
        if (jam.isNotBlank()) buf.pair("Jam", jam)
        buf.pair("Jenis", tx.transactionType.label)
        buf.pair("Kat", tx.category)
        if (tx.platformName.isNotBlank()) buf.pair("Platform", tx.platformName)
        buf.pair("Via", tx.paymentMethod)
        if (tx.targetPaymentMethod.isNotBlank()) buf.pair("Ke", tx.targetPaymentMethod)
        buf.divider()
        if (tx.isMakol) {
            buf.pair("Kotor", Formatters.formatRupiah(tx.effectiveGrossAmount))
            buf.pair("Potongan", "-${Formatters.formatRupiah(tx.platformFee)}")
            buf.pairBold("BERSIH", Formatters.formatRupiah(tx.amount))
        } else {
            buf.pairBold("NOMINAL", Formatters.formatRupiah(tx.amount))
        }
        if (tx.note.isNotBlank()) {
            buf.divider()
            buf.left("Catatan: ${tx.note}")
        }
        buf.divider()
        buf.left("Kasir: ${tx.recorderDisplayName}")
        buf.center("Cetak: ${nowDisplay()}")
        buf.center("Terima kasih!")
        buf.feed(3)
        if (settings.autoCut) buf.cutPaper()
        return buf.toByteArray()
    }

    fun buildCashClosingEscPos(
        context: Context,
        record: CashClosingRecord,
        settings: PrinterSettings = PrinterSettingsManager.load(context),
        cabang: Cabang? = null
    ): ByteArray {
        val selisihLabel = when {
            record.difference == 0L -> "Pas (Rp 0)"
            record.difference > 0L -> "Lebih ${Formatters.formatRupiah(record.difference)}"
            else -> "Kurang ${Formatters.formatRupiah(abs(record.difference))}"
        }
        val buf = EscPosBuilder(settings.charWidth)
        buf.init()
        buf.appendLogo(context, settings.is80mm, showLogo = settings.printLogo)
        buf.appendBranchHeader(cabang, settings)
        buf.divider()
        buf.centerBold("LAPORAN TUTUP KAS")
        if (!cabang?.nama.isNullOrBlank()) buf.center(cabang!!.nama)
        buf.center(Formatters.formatDateIndonesian(record.dateKey))
        buf.divider()
        buf.pair("Uang Laci Awal", Formatters.formatRupiah(record.openingCash))
        buf.pair("Tunai Masuk", Formatters.formatRupiah(record.cashInToday))
        buf.pair("Tunai Keluar", Formatters.formatRupiah(record.cashOutToday))
        if (record.drawerAdjustmentNet != 0L) {
            val sign = if (record.drawerAdjustmentNet > 0L) "+" else "-"
            buf.pair("Mutasi Laci/Pindah", "$sign${Formatters.formatRupiah(abs(record.drawerAdjustmentNet))}")
        }
        buf.divider()
        buf.pairBold("Seharusnya", Formatters.formatRupiah(record.expectedCash))
        buf.pairBold("Uang Fisik", Formatters.formatRupiah(record.actualCash))
        buf.pairBold("SELISIH", selisihLabel)
        if (record.note.isNotBlank()) {
            buf.divider()
            buf.left("Catatan: ${record.note}")
        }
        buf.divider()
        buf.left("Oleh: ${record.createdByName}")
        buf.center("Cetak: ${nowDisplay()}")
        buf.feed(3)
        if (settings.autoCut) buf.cutPaper()
        return buf.toByteArray()
    }

    fun buildDebtEscPos(
        context: Context,
        debt: DebtRecord,
        settings: PrinterSettings = PrinterSettingsManager.load(context),
        cabang: Cabang? = null
    ): ByteArray {
        val statusText = if (debt.settled) "LUNAS" else "BELUM LUNAS"
        val payments = debt.parsePayments()
        val buf = EscPosBuilder(settings.charWidth)
        buf.init()
        buf.appendLogo(context, settings.is80mm, showLogo = settings.printLogo)
        buf.appendBranchHeader(cabang, settings)
        buf.divider()
        buf.centerBold("NOTA ${debt.debtKind.label.uppercase(Locale.ROOT)}")
        if (!cabang?.nama.isNullOrBlank()) buf.center(cabang!!.nama)
        buf.divider()
        buf.pair("Nama", debt.personName)
        if (debt.phone.isNotBlank()) buf.pair("HP", debt.phone)
        buf.pair("Total", Formatters.formatRupiah(debt.totalAmount))
        buf.pair("Dibayar", Formatters.formatRupiah(debt.paidAmount))
        buf.pairBold("SISA", Formatters.formatRupiah(debt.remainingAmount))
        buf.pairBold("Status", statusText)
        if (debt.dueDateKey.isNotBlank()) {
            buf.pair("Tempo", Formatters.formatDateIndonesian(debt.dueDateKey))
        }
        if (payments.isNotEmpty()) {
            buf.divider()
            buf.left("Riwayat Cicilan:")
            payments.forEachIndexed { idx, p ->
                buf.pair("${idx + 1}. ${Formatters.formatDateIndonesian(p.dateKey)}", Formatters.formatRupiah(p.amount))
            }
        }
        if (debt.note.isNotBlank()) {
            buf.divider()
            buf.left("Ket: ${debt.note}")
        }
        buf.divider()
        buf.center("Cetak: ${nowDisplay()}")
        buf.feed(3)
        if (settings.autoCut) buf.cutPaper()
        return buf.toByteArray()
    }

    fun buildReportEscPos(
        context: Context,
        periodTitle: String,
        periodSubtitle: String,
        transactions: List<WarungTransaction>,
        settings: PrinterSettings = PrinterSettingsManager.load(context),
        cabang: Cabang? = null,
        branchLabel: String = ""
    ): ByteArray {
        val opTx = transactions.filter { it.entryKindEnum == EntryKind.OPERASIONAL && !it.softDeleted }
        val masuk = opTx.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val keluar = opTx.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val laba = masuk - keluar
        val makolTx = opTx.filter { it.isMakol }
        val byMethod = opTx.groupBy { it.paymentMethod }

        val buf = EscPosBuilder(settings.charWidth)
        buf.init()
        buf.appendLogo(context, settings.is80mm, showLogo = settings.printLogo)
        buf.appendBranchHeader(cabang, settings, fallbackBranchName = branchLabel)
        buf.divider()
        buf.centerBold("LAPORAN ${periodTitle.uppercase(Locale.ROOT)}")
        val effectiveLabel = branchLabel.ifBlank { cabang?.nama.orEmpty() }
        if (effectiveLabel.isNotBlank()) buf.center(effectiveLabel)
        buf.center(periodSubtitle)
        buf.divider()
        buf.pair("Jumlah", "${opTx.size} tx")
        buf.pair("Pemasukan", Formatters.formatRupiah(masuk))
        buf.pair("Pengeluaran", Formatters.formatRupiah(keluar))
        buf.divider()
        buf.pairBold(if (laba >= 0) "LABA BERSIH" else "RUGI BERSIH", Formatters.formatRupiah(laba))
        if (makolTx.isNotEmpty()) {
            buf.divider()
            buf.left("Rincian Makol:")
            buf.pair("Kotor", Formatters.formatRupiah(makolTx.sumOf { it.effectiveGrossAmount }))
            buf.pair("Potongan", "-${Formatters.formatRupiah(makolTx.sumOf { it.platformFee })}")
            buf.pair("Bersih", Formatters.formatRupiah(makolTx.sumOf { it.amount }))
        }
        buf.divider()
        buf.left("Per Metode:")
        byMethod.forEach { (method, list) ->
            val net = list.sumOf { if (it.transactionType == TransactionType.PEMASUKAN) it.amount else -it.amount }
            buf.pair(method, Formatters.formatRupiah(net))
        }
        buf.divider()
        buf.center("Cetak: ${nowDisplay()}")
        buf.feed(3)
        if (settings.autoCut) buf.cutPaper()
        return buf.toByteArray()
    }

    /**
     * Converts a bitmap into ESC/POS GS v 0 monochrome raster image bytes suitable for 58mm thermal printers.
     */
    fun encodeBitmapToEscPosRaster(source: Bitmap, maxWidthPx: Int = 192): ByteArray {
        val targetWidth = ((source.width.coerceAtMost(maxWidthPx)).coerceAtLeast(8) / 8) * 8
        val scale = targetWidth.toFloat() / source.width.toFloat().coerceAtLeast(1f)
        val targetHeight = (source.height * scale).toInt().coerceAtLeast(8)

        val whiteBmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        whiteBmp.eraseColor(Color.WHITE)
        val canvas = Canvas(whiteBmp)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, null, Rect(0, 0, targetWidth, targetHeight), null)

        val bytesPerRow = targetWidth / 8
        val out = ByteArrayOutputStream()
        // GS v 0 m xL xH yL yH
        out.write(
            byteArrayOf(
                0x1D, 0x76, 0x30, 0x00,
                (bytesPerRow and 0xFF).toByte(),
                ((bytesPerRow shr 8) and 0xFF).toByte(),
                (targetHeight and 0xFF).toByte(),
                ((targetHeight shr 8) and 0xFF).toByte()
            )
        )

        val pixels = IntArray(targetWidth * targetHeight)
        whiteBmp.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)

        for (y in 0 until targetHeight) {
            for (byteCol in 0 until bytesPerRow) {
                var slice = 0
                for (bit in 0 until 8) {
                    val x = byteCol * 8 + bit
                    val color = pixels[y * targetWidth + x]
                    val r = Color.red(color)
                    val g = Color.green(color)
                    val b = Color.blue(color)
                    val luminance = (0.299 * r + 0.587 * g + 0.114 * b)
                    if (luminance < 165.0) {
                        slice = slice or (1 shl (7 - bit))
                    }
                }
                out.write(slice)
            }
        }
        if (whiteBmp !== source) whiteBmp.recycle()
        return out.toByteArray()
    }

    private fun nowDisplay(): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("id-ID")).format(Date())

    private class EscPosBuilder(private val lineWidth: Int = 48) {
        private val out = ByteArrayOutputStream()

        fun init() {
            out.write(byteArrayOf(0x1B, 0x40)) // ESC @ reset
            out.write(byteArrayOf(0x1B, 0x74, 0x00)) // CP437
        }

        fun appendLogo(context: Context, is80mm: Boolean = lineWidth >= 48, showLogo: Boolean = true) {
            if (!showLogo) return
            val bmp = try {
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_warung_logo_thermal)
            } catch (_: Throwable) {
                null
            } ?: return
            alignCenter()
            out.write(encodeBitmapToEscPosRaster(bmp, maxWidthPx = if (is80mm) 184 else 144))
            out.write(byteArrayOf(0x0A))
        }

        fun appendBranchHeader(
            cabang: Cabang?,
            settings: PrinterSettings,
            fallbackBranchName: String = ""
        ) {
            val (headerTitle, address, phone) = resolveBranchHeader(cabang, settings, fallbackBranchName)
            centerBold(headerTitle.uppercase(Locale.ROOT))
            if (address.isNotBlank()) center(address)
            if (phone.isNotBlank()) center("Telp: $phone")
        }

        fun bigCenterBold(text: String) {
            alignCenter()
            bold(true)
            // GS ! 0x11 = lebar 2x, tinggi 2x agar Nomor Antrian menonjol
            out.write(byteArrayOf(0x1D, 0x21, 0x11))
            val maxChars = (lineWidth / 2).coerceAtLeast(8)
            wrap(text, maxChars).forEach { writeLine(it) }
            out.write(byteArrayOf(0x1D, 0x21, 0x00))
            bold(false)
        }

        fun centerBold(text: String) {
            alignCenter()
            bold(true)
            wrap(text, lineWidth).forEach { writeLine(it) }
            bold(false)
        }

        fun center(text: String) {
            alignCenter()
            wrap(text, lineWidth).forEach { writeLine(it) }
        }

        fun left(text: String) {
            alignLeft()
            wrap(text, lineWidth).forEach { writeLine(it) }
        }

        fun pair(leftText: String, rightText: String) {
            alignLeft()
            writeLine(formatPair(leftText, rightText))
        }

        fun pairBold(leftText: String, rightText: String) {
            alignLeft()
            bold(true)
            writeLine(formatPair(leftText, rightText))
            bold(false)
        }

        fun divider() {
            alignLeft()
            writeLine("-".repeat(lineWidth))
        }

        fun feed(lines: Int) {
            out.write(ByteArray(lines.coerceIn(1, 6)) { 0x0A })
        }

        fun cutPaper() {
            // GS V 66 3 (partial cut with feed)
            out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x03))
        }

        fun openCashDrawer() {
            // ESC p 0 25 250 (pulse pin 2)
            out.write(byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte()))
        }

        fun toByteArray(): ByteArray = out.toByteArray()

        private fun alignLeft() = out.write(byteArrayOf(0x1B, 0x61, 0x00))
        private fun alignCenter() = out.write(byteArrayOf(0x1B, 0x61, 0x01))
        private fun bold(enabled: Boolean) = out.write(byteArrayOf(0x1B, 0x45, if (enabled) 1 else 0))

        private fun writeLine(line: String) {
            val sanitized = line
                .replace("•", "-")
                .replace("—", "-")
                .replace("–", "-")
            out.write(sanitized.toByteArray(TEXT_CHARSET))
            out.write(0x0A)
        }

        fun formatPairPublic(leftRaw: String, rightRaw: String): String = formatPair(leftRaw, rightRaw)
        fun wrapPublic(text: String, width: Int): List<String> = wrap(text, width)

        private fun formatPair(leftRaw: String, rightRaw: String): String {
            val rightLimit = (lineWidth - 4).coerceAtLeast(16)
            val right = rightRaw.trim().take(rightLimit)
            val maxLeft = (lineWidth - right.length - 1).coerceAtLeast(1)
            val left = leftRaw.trimEnd().take(maxLeft)
            val spaces = (lineWidth - left.length - right.length).coerceAtLeast(1)
            return left + " ".repeat(spaces) + right
        }

        private fun wrap(text: String, width: Int): List<String> {
            val words = text.split(" ").filter { it.isNotBlank() }
            if (words.isEmpty()) return listOf("")
            val lines = mutableListOf<String>()
            var cur = StringBuilder()
            words.forEach { w ->
                if (cur.isEmpty()) {
                    cur.append(w)
                } else if (cur.length + 1 + w.length <= width) {
                    cur.append(' ').append(w)
                } else {
                    lines.add(cur.toString())
                    cur = StringBuilder(w)
                }
            }
            if (cur.isNotEmpty()) lines.add(cur.toString())
            return lines
        }
    }
}
