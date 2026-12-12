package com.xawile.goatnuuge.core

/** Exchanger numbers, amounts and the dial code. Plain Kotlin, unit-tested. */
object Numbers {
    /**
     * An exchanger number as typed (`0657…`, `252657…`, `+252657…`, `657…`,
     * with spaces or dashes) → its 9 digits, or null when it isn't one.
     */
    fun normalizeExchanger(input: String): String? {
        var digits = input.filter { it.isDigit() }
        if (digits.length == 12 && digits.startsWith("252")) digits = digits.substring(3)
        if (digits.length == 10 && digits.startsWith("0")) digits = digits.substring(1)
        return if (digits.length == 9 && digits[0] != '0') digits else null
    }

    /** Shillings as typed ("22,000", "22000") → a whole amount above 0, or null. */
    fun parseAmount(input: String): Long? {
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty() || digits.length > 12) return null
        return digits.toLong().takeIf { it > 0 }
    }

    /** 22000 → "22,000". */
    fun formatThousands(value: Long): String {
        val s = value.toString()
        val out = StringBuilder()
        for ((i, c) in s.withIndex()) {
            if (i > 0 && (s.length - i) % 3 == 0) out.append(',')
            out.append(c)
        }
        return out.toString()
    }

    /** The eDahab exchange code: `*119*{number}*{shillings}#`. No PIN in it. */
    fun exchangeCode(exchanger: String, shillings: Long): String = "*119*$exchanger*$shillings#"
}
