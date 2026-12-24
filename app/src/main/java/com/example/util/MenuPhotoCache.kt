package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.security.MessageDigest

/**
 * Cache dua tingkat (RAM LruCache + Disk `cacheDir/menu_photos`) untuk thumbnail & foto sedang menu.
 * Menjaga daftar menu dan layar Kasir tetap ringan serta langsung tampil tanpa decode ulang saat dibuka kembali.
 */
object MenuPhotoCache {
    private const val DIR_NAME = "menu_photos"
    private const val MAX_DISK_BYTES = 12L * 1024L * 1024L // 12 MB batas aman HP menengah ke bawah
    private val memoryCache = object : LruCache<String, ImageBitmap>(64) {}
    private val base64MemoryCache = object : LruCache<String, String>(48) {}

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun safeKey(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun getMemoryBitmap(key: String): ImageBitmap? =
        if (key.isBlank()) null else memoryCache.get(key)

    fun putBase64(context: Context, key: String, base64OrDataUrl: String) {
        if (key.isBlank() || base64OrDataUrl.isBlank()) return
        try {
            val cleaned = base64OrDataUrl.substringAfter("base64,", base64OrDataUrl).trim()
            base64MemoryCache.put(key, cleaned)
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            val file = File(cacheDir(context), "${safeKey(key)}.jpg")
            file.writeBytes(bytes)
            pruneIfNeeded(context)
        } catch (_: Exception) {
            // Best effort cache
        }
    }

    fun getBase64(context: Context, key: String): String? {
        if (key.isBlank()) return null
        base64MemoryCache.get(key)?.let { return it }
        return try {
            val file = File(cacheDir(context), "${safeKey(key)}.jpg")
            if (!file.exists() || file.length() <= 0L) return null
            val encoded = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            base64MemoryCache.put(key, encoded)
            file.setLastModified(System.currentTimeMillis())
            encoded
        } catch (_: Exception) {
            null
        }
    }

    fun loadBitmapFromKey(context: Context, key: String, fallbackBase64: String = ""): ImageBitmap? {
        if (key.isNotBlank()) {
            memoryCache.get(key)?.let { return it }
            try {
                val file = File(cacheDir(context), "${safeKey(key)}.jpg")
                if (file.exists() && file.length() > 0L) {
                    val bmp = BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    if (bmp != null) {
                        memoryCache.put(key, bmp)
                        file.setLastModified(System.currentTimeMillis())
                        return bmp
                    }
                }
            } catch (_: Exception) {
                // fallback below
            }
        }
        if (fallbackBase64.isBlank()) return null
        val decoded = ReceiptImageHelper.decodeBase64ToImageBitmap(fallbackBase64)
        if (decoded != null && key.isNotBlank()) {
            memoryCache.put(key, decoded)
            putBase64(context, key, fallbackBase64)
        }
        return decoded
    }

    fun evictMenu(context: Context, menuId: String) {
        if (menuId.isBlank()) return
        val snapshot = memoryCache.snapshot().keys.filter { it.startsWith("${menuId}_") }
        snapshot.forEach { memoryCache.remove(it) }
        val b64Snap = base64MemoryCache.snapshot().keys.filter { it.startsWith("${menuId}_") }
        b64Snap.forEach { base64MemoryCache.remove(it) }
        try {
            val dir = cacheDir(context)
            listOf("${menuId}_thumb", "${menuId}_medium").forEach { k ->
                File(dir, "${safeKey(k)}.jpg").delete()
            }
        } catch (_: Exception) {
            // Best effort
        }
    }

    fun clearAll(context: Context) {
        memoryCache.evictAll()
        base64MemoryCache.evictAll()
        try {
            cacheDir(context).listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {
            // ignore
        }
    }

    private fun pruneIfNeeded(context: Context) {
        try {
            val files = cacheDir(context).listFiles()?.toMutableList() ?: return
            var total = files.sumOf { it.length() }
            if (total <= MAX_DISK_BYTES) return
            files.sortBy { it.lastModified() }
            for (file in files) {
                if (total <= MAX_DISK_BYTES * 3 / 4) break
                val size = file.length()
                if (file.delete()) total -= size
            }
        } catch (_: Exception) {
            // ignore
        }
    }
}
