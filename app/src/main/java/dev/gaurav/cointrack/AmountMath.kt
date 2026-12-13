package dev.gaurav.cointrack

import java.math.BigDecimal
import java.math.RoundingMode

private const val OPERATORS = "+−×÷"

// The editor only emits positive decimal literals and binary operations.
// Evaluate products before sums and round once, when converting to minor units.
internal fun calculateAmount(expression: String, code: String): Long? {
    if (expression.length !in 1..64) return null
    val values = expression.split(*OPERATORS.toCharArray())
    if (values.any { !it.matches(Regex("[0-9]{1,9}([.][0-9]{0,2})?")) || it.substringAfter('.', "").length > scale(code) }) return null
    // Hold each division as a fraction so a repeating decimal cannot move a
    // half-paise tie across the rounding boundary. Expressions are capped at 64 characters.
    var sum = BigDecimal.ZERO
    var sumDenominator = BigDecimal.ONE
    var product = values.first().toBigDecimal()
    var denominator = BigDecimal.ONE
    expression.filter { it in OPERATORS }.forEachIndexed { i, op ->
        val next = values[i+1].toBigDecimal()
        when (op) {
            '+', '−' -> {
                sum = sum * denominator + product * sumDenominator
                sumDenominator *= denominator
                product = if (op == '+') next else -next
                denominator = BigDecimal.ONE
            }
            '×' -> product *= next
            '÷' -> {
                if (next.signum() == 0) return null
                denominator *= next
            }
        }
    }
    val numerator = sum * denominator + product * sumDenominator
    val result = numerator.movePointRight(scale(code)).divide(sumDenominator * denominator, 0, RoundingMode.HALF_UP)
    if (result.signum() <= 0 || result > BigDecimal.valueOf(MAX_AMOUNT)) return null
    return result.longValueExact().takeIf { parseAmount(number(it, code), code) == it }
}

internal fun mathKey(text: String, key: String, code: String): String {
    if (key == "Clear") return ""
    if (key == "Delete") return text.dropLast(1)
    if (key.length != 1) return text
    val digit = key.first()
    if (digit in OPERATORS) {
        if (text.isEmpty()) return text
        return if (text.last() in OPERATORS) text.dropLast(1) + key else if (text.length < 64) text + key else text
    }
    val operand = text.takeLastWhile { it !in OPERATORS }
    val next = when {
        digit == '.' && '.' !in operand && scale(code)>0 -> operand.ifEmpty { "0" } + "."
        digit in '0'..'9' -> (if (operand=="0") "" else operand) + key
        else -> return text
    }
    val result = text.dropLast(operand.length) + next
    return if (result.length <= 64 && next.substringBefore('.').length <= 9 &&
        next.substringAfter('.', "").length <= scale(code)) result else text
}

internal fun Ledger.budgetBefore(row: Entry): Long? {
    if (!row.isSpending()) return null
    val month = row.day.take(7)
    val limit = limitsAt(month)[row.category] ?: return null
    return limit - entries.asSequence().filter { it.id != row.id && it.category == row.category && it.day.startsWith(month) }
        .sumOf { it.spent() }
}
