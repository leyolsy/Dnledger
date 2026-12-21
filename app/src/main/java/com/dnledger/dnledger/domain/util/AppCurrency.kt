package com.dnledger.dnledger.domain.util

import kotlin.math.abs

object AppCurrency {
    fun parseRupeesToPaise(input: String): Int {
        val cleaned = input.replace(Regex("[^\\d.]"), "")
        if (cleaned.isEmpty() || cleaned == ".") return 0

        val dotCount = cleaned.count { it == '.' }
        require(dotCount <= 1) { "Invalid amount: $input" }

        val parts = cleaned.split('.', limit = 2)
        val rupees = parts[0].toLongOrNull() ?: 0L
        val paisePart = parts.getOrNull(1).orEmpty().take(2).padEnd(2, '0').toLongOrNull() ?: 0L
        val total = rupees * 100L + paisePart
        require(total <= Int.MAX_VALUE) { "Amount exceeds maximum supported limit." }
        return total.toInt()
    }

    fun formatPaise(paise: Int): String {
        if (paise == 0) return "₹0"
        val sign = if (paise > 0) "+" else "−"
        return "$sign${formatPaiseUnsigned(abs(paise))}"
    }

    fun formatPaiseUnsigned(paise: Int): String {
        val absVal = abs(paise)
        if (absVal == 0) return "₹0"
        val rupees = absVal / 100
        val rem = absVal % 100
        val grouped = indianGrouping(rupees)
        return if (rem == 0) {
            "₹$grouped"
        } else {
            "₹$grouped.${rem.toString().padStart(2, '0')}"
        }
    }

    fun formatPaiseForPdf(paise: Int, canRenderRupee: Boolean, isSigned: Boolean = false): String {
        if (paise == 0) {
            return if (canRenderRupee) "₹0" else "Rs. 0"
        }
        var formatted = formatPaiseUnsigned(abs(paise))
        if (!canRenderRupee) {
            formatted = formatted.replace("₹", "Rs. ")
        }
        if (isSigned) {
            val sign = if (paise > 0) "+" else if (canRenderRupee) "−" else "-"
            return "$sign$formatted"
        }
        return formatted
    }

    private fun indianGrouping(rupees: Int): String {
        val str = rupees.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        var rest = str.dropLast(3).reversed()
        val sb = StringBuilder()
        while (rest.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append(',')
            sb.append(rest.take(2))
            rest = rest.drop(2)
        }
        return "${sb.reverse()},$lastThree"
    }
}
