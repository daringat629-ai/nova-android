package com.finwise.app.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

object Money {
    val currencies = listOf("KGS", "TRY", "USD", "EUR")

    fun symbol(code: String) = when (code) {
        "KGS" -> "сом"; "TRY" -> "₺"; "USD" -> "$"; "EUR" -> "€"; else -> code
    }

    private val fmt: DecimalFormat
        get() = DecimalFormat("#,##0.00", DecimalFormatSymbols().apply { groupingSeparator = ' '; decimalSeparator = ',' })

    fun format(v: BigDecimal, currency: String): String {
        val s = fmt.format(v.setScale(2, RoundingMode.HALF_UP))
        return when (currency) {
            "USD", "EUR" -> symbol(currency) + s
            else -> s + " " + symbol(currency)
        }
    }

    fun formatSigned(v: BigDecimal, currency: String, income: Boolean) = (if (income) "+" else "−") + format(v.abs(), currency)

    /** Парсит ввод пользователя: "1 250,50" -> 1250.50. Возвращает null при ошибке. */
    fun parse(input: String): BigDecimal? = try {
        val clean = input.replace(" ", "").replace("\u00A0", "").replace(',', '.')
        if (clean.isEmpty()) null else BigDecimal(clean).setScale(2, RoundingMode.HALF_UP)
    } catch (e: NumberFormatException) { null }
}
