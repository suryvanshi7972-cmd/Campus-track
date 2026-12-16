package com.example.data

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.security.SecureRandom

data class QrPayload(
    val qrSessionId: String,
    val sessionId: String,
    val subjectId: String,
    val token: String
)

object QrUtils {
    private val secureRandom = SecureRandom()

    fun generateSecureToken(length: Int = 16): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(length) {
            repeat(length) {
                append(chars[secureRandom.nextInt(chars.length)])
            }
        }
    }

    fun encodePayload(
        qrSessionId: String,
        sessionId: String,
        subjectId: String,
        token: String
    ): String {
        return Uri.Builder()
            .scheme("campustrack")
            .authority("qr")
            .appendQueryParameter("qrId", qrSessionId)
            .appendQueryParameter("sessionId", sessionId)
            .appendQueryParameter("subjectId", subjectId)
            .appendQueryParameter("token", token)
            .build()
            .toString()
    }

    fun parsePayload(raw: String): QrPayload? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val uri = Uri.parse(trimmed)
            if (uri.scheme == "campustrack" && uri.host == "qr") {
                val qrId = uri.getQueryParameter("qrId").orEmpty()
                val sessionId = uri.getQueryParameter("sessionId").orEmpty()
                val subjectId = uri.getQueryParameter("subjectId").orEmpty()
                val token = uri.getQueryParameter("token").orEmpty()
                if (qrId.isNotBlank() && sessionId.isNotBlank() && subjectId.isNotBlank() && token.isNotBlank()) {
                    QrPayload(qrId, sessionId, subjectId, token)
                } else null
            } else {
                // Support direct token entry (e.g., "TOKEN123456")
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return try {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.parseColor("#0B1F44") else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }
}
