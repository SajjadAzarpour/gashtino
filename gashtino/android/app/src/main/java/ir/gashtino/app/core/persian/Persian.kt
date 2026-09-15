package ir.gashtino.app.core.persian

/**
 * Persian locale helpers (spec §3):
 * - Display: Persian (Eastern Arabic-Indic) numerals.
 * - Input/search: normalize Persian/Arabic/Latin digits and ی/ك variants
 *   without altering original display text.
 */
object Persian {
    private const val FA_DIGITS = "۰۱۲۳۴۵۶۷۸۹"
    private const val AR_DIGITS = "٠١٢٣٤٥٦٧٨٩"

    fun toPersianDigits(value: Long): String = value.toString().map { d ->
        if (d in '0'..'9') FA_DIGITS[d - '0'] else d
    }.joinToString("")

    fun toPersianDigits(value: Int): String = toPersianDigits(value.toLong())

    fun toPersianDigits(value: Double): String =
        toPersianDigits(value.toLong()) + if (value % 1.0 != 0.0) {
            "." + value.toString().substringAfter('.').map { d ->
                if (d in '0'..'9') FA_DIGITS[d - '0'] else d
            }.joinToString("")
        } else ""

    /** Round-trip any digit script back to Latin digits for parsing/comparison. */
    fun normalizeDigits(input: String): String = buildString(input.length) {
        for (c in input) {
            val fa = FA_DIGITS.indexOf(c)
            val ar = AR_DIGITS.indexOf(c)
            append(if (fa >= 0) '0' + fa else if (ar >= 0) '0' + ar else c)
        }
    }

    /** Search normalization: unify ی/ي, ک/ك, أ/إ/آ→ا, ة/ه, and digits; lowercase. */
    fun normalizeForSearch(input: String): String = normalizeDigits(input.trim())
        .replace('ی', 'ي')
        .replace('ک', 'ك')
        .map { c ->
            when (c) {
                'أ', 'إ', 'آ' -> 'ا'
                'ة' -> 'ه'
                else -> c
            }
        }
        .joinToString("")
        .lowercase()

    /** Phone: normalize digits, strip separators, produce E.164 for Iranian mobiles. */
    fun normalizePhone(input: String): String {
        var d = normalizeDigits(input).filter { it.isDigit() || it == '+' }
        val plus = d.startsWith("+")
        d = d.filter { it.isDigit() }
        return when {
            d.startsWith("0098") -> "+" + d.drop(2)
            d.startsWith("98") && plus -> "+" + d
            d.startsWith("09") -> "+98" + d.drop(1)
            d.startsWith("9") && plus -> "+98" + d
            else -> if (plus) "+$d" else d
        }
    }
}
