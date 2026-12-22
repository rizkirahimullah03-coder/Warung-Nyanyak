package com.example.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.util.Formatters

/**
 * Formats a digit-only numeric string with Indonesian thousands dots (e.g. "1500000" -> "1.500.000")
 * while keeping accurate bidirectional cursor mapping as digits are inserted or deleted.
 */
class RupiahVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        if (original.isEmpty()) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }
        val numeric = original.toLongOrNull() ?: return TransformedText(text, OffsetMapping.Identity)
        val formatted = Formatters.formatRupiah(numeric, withPrefix = false)
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val safeOffset = offset.coerceIn(0, original.length)
                val digitsFromRight = original.length - safeOffset
                if (digitsFromRight == 0) return formatted.length
                var seen = 0
                for (i in formatted.lastIndex downTo 0) {
                    if (formatted[i].isDigit()) {
                        seen++
                        if (seen == digitsFromRight) {
                            return i.coerceIn(0, formatted.length)
                        }
                    }
                }
                return 0
            }

            override fun transformedToOriginal(offset: Int): Int {
                val safeOffset = offset.coerceIn(0, formatted.length)
                val digitsFromRight = formatted.substring(safeOffset).count { it.isDigit() }
                return (original.length - digitsFromRight).coerceIn(0, original.length)
            }
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}
