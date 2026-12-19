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
import com.example.model.CashClosingRecord
import com.example.model.DebtRecord
import com.example.model.EntryKind
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.WarungTransaction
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

object BluetoothPrinterHelper {
    val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val PREFS_NAME = "kas_warung_printer_prefs"
    private const val KEY_ADDRESS = "saved_printer_address"
    private const val KEY_NAME = "saved_printer_name"
    private const val LINE_WIDTH = 32
    private val TEXT_CHARSET: Charset = Charset.forName("CP437")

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
    fun printBytes(
        context: Context,
        printer: PairedPrinter,
        payload: ByteArray
    ): Result<Unit> {
        val adapter = bluetoothAdapter(context)
            ?: return Result.failure(IllegalStateException("Perangkat ini tidak memiliki Bluetooth."))
        if (!hasConnectPermission(context)) {
            return Result.failure(SecurityException("Izin Bluetooth belum diberikan. Tekan 'Pilih Printer' untuk mengizinkan."))
        }
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth sedang mati. Aktifkan Bluetooth di HP terlebih dahulu."))
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(printer.address)
        } catch (e: Exception) {
            return Result.failure(IllegalStateException("Alamat printer tidak valid: ${printer.address}", e))
        }

        try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
        } catch (_: Throwable) {
            // Aman diabaikan jika izin SCAN tidak aktif pada beberapa ROM
        }

        var socket: BluetoothSocket? = null
        return try {
            socket = openPrinterSocket(device)
            val out = socket.outputStream
            var offset = 0
            val chunkSize = 1024
            while (offset < payload.size) {
                val end = (offset + chunkSize).coerceAtMost(payload.size)
                out.write(payload, offset, end - offset)
                offset = end
            }
            out.flush()
            Thread.sleep(280L)
            Result.success(Unit)
        } catch (e: SecurityException) {
            Result.failure(SecurityException("Izin Bluetooth ditolak: ${e.message}", e))
        } catch (e: IOException) {
            Result.failure(
                IOException(
                    "Gagal terhubung ke ${printer.name}. Pastikan printer menyala, kertas terpasang, dan sudah dipasangkan (paired) di Bluetooth HP.",
                    e
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Gagal mencetak ke ${printer.name}: ${e.message}", e))
        } finally {
            try {
                socket?.close()
            } catch (_: IOException) {
            }
        }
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

    fun buildTestReceiptEscPos(context: Context, printerName: String): ByteArray {
        val buf = EscPosBuilder()
        buf.init()
        buf.appendLogo(context)
        buf.centerBold("WARUNG NYANYAK")
        buf.center("Struk Kasir Warung Nyanyak")
        buf.divider()
        buf.centerBold("TES CETAK BERHASIL")
        buf.pair("Printer", printerName.take(18))
        buf.pair("Waktu", nowDisplay())
        buf.divider()
        buf.center("Koneksi Bluetooth siap dipakai.")
        buf.feed(3)
        return buf.toByteArray()
    }

    fun buildPosOrderEscPos(context: Context, order: SalesOrder): ByteArray {
        val items = order.parseItems()
        val splits = order.parsePayments()
        val typeText = when (order.orderTypeEnum) {
            OrderType.MAKAN_DI_TEMPAT -> if (order.tableNumber.isNotBlank()) "Dine In (Meja ${order.tableNumber})" else "Makan di Tempat"
            OrderType.MAKOL -> "Makol (${order.platformName})"
            OrderType.PRE_ORDER -> "Pre-Order (${Formatters.formatDateIndonesian(order.pickupDateKey)})"
            OrderType.BAWA_PULANG -> "Bawa Pulang"
        }

        val buf = EscPosBuilder()
        buf.init()
        buf.appendLogo(context)
        buf.centerBold("WARUNG NYANYAK")
        buf.center("Struk Kasir Warung Nyanyak")
        buf.divider()
        buf.pair("No", order.receiptNumber)
        buf.pair("Tgl", "${Formatters.formatDateIndonesian(order.dateKey)} ${Formatters.formatTimeFromMillis(order.orderAtMillis)}")
        buf.left("Jenis: $typeText")
        buf.left("Kasir: ${order.cashierName}")
        buf.divider()
        items.forEach { item ->
            buf.left(item.menuName)
            if (item.variantsLabel.isNotBlank()) buf.left("  ${item.variantsLabel}")
            if (item.note.isNotBlank()) buf.left("  Cat: ${item.note}")
            buf.pair(
                "${item.qty} x ${Formatters.formatRupiah(item.effectiveUnitPrice, withPrefix = false)}",
                Formatters.formatRupiah(item.lineTotal)
            )
        }
        buf.divider()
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
        buf.pair("Bayar (${order.paymentMethod.take(10)})", Formatters.formatRupiah(order.paidAmount))
        if (splits.size > 1) {
            splits.forEach { sp ->
                buf.pair("  ${sp.method}", Formatters.formatRupiah(sp.amount))
            }
        }
        if (order.changeAmount > 0L) {
            buf.pairBold("KEMBALI", Formatters.formatRupiah(order.changeAmount))
        }
        if (order.remainingPreOrderDue > 0L) {
            buf.pairBold("SISA PO", Formatters.formatRupiah(order.remainingPreOrderDue))
        }
        if (order.note.isNotBlank()) {
            buf.divider()
            buf.left("Ket: ${order.note}")
        }
        buf.divider()
        buf.center("Cetak: ${nowDisplay()}")
        buf.center("Terima kasih!")
        buf.feed(3)
        return buf.toByteArray()
    }

    fun buildTransactionEscPos(context: Context, tx: WarungTransaction): ByteArray {
        val buf = EscPosBuilder()
        buf.init()
        buf.appendLogo(context)
        buf.centerBold("WARUNG NYANYAK")
        buf.center("Struk Kasir Warung Nyanyak")
        buf.divider()
        buf.centerBold("STRUK TRANSAKSI")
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
        return buf.toByteArray()
    }

    fun buildCashClosingEscPos(context: Context, record: CashClosingRecord): ByteArray {
        val selisihLabel = when {
            record.difference == 0L -> "Pas (Rp 0)"
            record.difference > 0L -> "Lebih ${Formatters.formatRupiah(record.difference)}"
            else -> "Kurang ${Formatters.formatRupiah(abs(record.difference))}"
        }
        val buf = EscPosBuilder()
        buf.init()
        buf.appendLogo(context)
        buf.centerBold("WARUNG NYANYAK")
        buf.center("Struk Kasir Warung Nyanyak")
        buf.divider()
        buf.centerBold("LAPORAN TUTUP KAS")
        buf.center(Formatters.formatDateIndonesian(record.dateKey))
        buf.divider()
        buf.pair("Modal Awal", Formatters.formatRupiah(record.openingCash))
        buf.pair("Tunai Masuk", Formatters.formatRupiah(record.cashInToday))
        buf.pair("Tunai Keluar", Formatters.formatRupiah(record.cashOutToday))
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
        return buf.toByteArray()
    }

    fun buildDebtEscPos(context: Context, debt: DebtRecord): ByteArray {
        val statusText = if (debt.settled) "LUNAS" else "BELUM LUNAS"
        val payments = debt.parsePayments()
        val buf = EscPosBuilder()
        buf.init()
        buf.appendLogo(context)
        buf.centerBold("WARUNG NYANYAK")
        buf.center("Struk Kasir Warung Nyanyak")
        buf.divider()
        buf.centerBold("NOTA ${debt.debtKind.label.uppercase(Locale.ROOT)}")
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
        return buf.toByteArray()
    }

    fun buildReportEscPos(
        context: Context,
        periodTitle: String,
        periodSubtitle: String,
        transactions: List<WarungTransaction>
    ): ByteArray {
        val opTx = transactions.filter { it.entryKindEnum == EntryKind.OPERASIONAL && !it.softDeleted }
        val masuk = opTx.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val keluar = opTx.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val laba = masuk - keluar
        val makolTx = opTx.filter { it.isMakol }
        val byMethod = opTx.groupBy { it.paymentMethod }

        val buf = EscPosBuilder()
        buf.init()
        buf.appendLogo(context)
        buf.centerBold("WARUNG NYANYAK")
        buf.center("Struk Kasir Warung Nyanyak")
        buf.divider()
        buf.centerBold("LAPORAN ${periodTitle.uppercase(Locale.ROOT)}")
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

    private class EscPosBuilder {
        private val out = ByteArrayOutputStream()

        fun init() {
            out.write(byteArrayOf(0x1B, 0x40)) // ESC @ reset
            out.write(byteArrayOf(0x1B, 0x74, 0x00)) // CP437
        }

        fun appendLogo(context: Context) {
            val bmp = try {
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_warung_logo_nyanyak)
            } catch (_: Throwable) {
                null
            } ?: return
            alignCenter()
            out.write(encodeBitmapToEscPosRaster(bmp, maxWidthPx = 160))
            out.write(byteArrayOf(0x0A))
        }

        fun centerBold(text: String) {
            alignCenter()
            bold(true)
            writeLine(text)
            bold(false)
        }

        fun center(text: String) {
            alignCenter()
            writeLine(text)
        }

        fun left(text: String) {
            alignLeft()
            wrap(text, LINE_WIDTH).forEach { writeLine(it) }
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
            writeLine("-".repeat(LINE_WIDTH))
        }

        fun feed(lines: Int) {
            out.write(ByteArray(lines.coerceIn(1, 6)) { 0x0A })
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

        private fun formatPair(leftRaw: String, rightRaw: String): String {
            val right = rightRaw.trim().take(16)
            val maxLeft = (LINE_WIDTH - right.length - 1).coerceAtLeast(1)
            val left = leftRaw.trim().take(maxLeft)
            val spaces = (LINE_WIDTH - left.length - right.length).coerceAtLeast(1)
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
