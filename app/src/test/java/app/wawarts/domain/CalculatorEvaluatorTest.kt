package app.wawarts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEvaluatorTest {

    @Test
    fun evaluatesSimpleAndPrecedenceExpressions() {
        assertEquals(16_550L, CalculatorEvaluator.evaluateToMinor("120+45.50"))
        assertEquals(70_000L, CalculatorEvaluator.evaluateToMinor("100+200*3"))
        assertEquals(50_000L, CalculatorEvaluator.evaluateToMinor("1000÷2"))
        assertEquals(25_000L, CalculatorEvaluator.evaluateToMinor("500−250"))
        assertEquals(33_333L, CalculatorEvaluator.evaluateToMinor("1000/3"))
    }

    @Test
    fun handlesTrailingOperatorsAndInvalidDivisionSafely() {
        assertEquals(15_000L, CalculatorEvaluator.evaluateToMinor("150+"))
        assertNull(CalculatorEvaluator.evaluateToMinor("100/0"))
        assertNull(CalculatorEvaluator.evaluateToMinor(""))
        assertNull(CalculatorEvaluator.evaluateToMinor("50-100")) // negative disallowed
        assertTrue(CalculatorEvaluator.hasOperator("120+30"))
    }

    @Test
    fun rejectsValuesExceedingMaxMoneyMinor() {
        assertEquals(
            MoneyFormatter.MAX_MONEY_MINOR,
            CalculatorEvaluator.evaluateToMinor("1000000000000")
        )
        assertNull(CalculatorEvaluator.evaluateToMinor("1000000000000.01"))
        assertNull(CalculatorEvaluator.evaluateToMinor("1000000000000*2"))
        assertNull(CalculatorEvaluator.evaluateToMinor("99999999999999999999999"))
        assertNull(CalculatorEvaluator.evaluateToDisplayString("1000000000000*10"))
    }

    @Test
    fun moneyFormatterUsesExactIntegerCentavosWithoutDoubleDrift() {
        // Above 2^53 (~9.007e15), Double loses centavo precision; integer arithmetic must stay exact
        assertEquals("₱900,719,925,474,099.31", MoneyFormatter.format(900_719_925_474_099_31L, "₱"))
        assertEquals("₱999,999,999,999.99", MoneyFormatter.format(MoneyFormatter.MAX_MONEY_MINOR - 1L, "₱"))
        assertEquals("−₱500.05", MoneyFormatter.format(-50_005L, "₱"))
        assertEquals("₱500", MoneyFormatter.format(50_000L, "₱", showDecimalsIfZero = false))
    }

    @Test
    fun moneyFormatterEnforcesOverflowCapAndPreservesSignInInputStrings() {
        assertEquals(MoneyFormatter.MAX_MONEY_MINOR, MoneyFormatter.parseToMinor("1,000,000,000,000"))
        assertNull(MoneyFormatter.parseToMinor("1000000000000.01"))
        assertNull(MoneyFormatter.parseToMinor("99999999999999999999999"))

        assertEquals(-50_025L, MoneyFormatter.parseSignedMinor("-500.25"))
        assertEquals(-50_025L, MoneyFormatter.parseSignedMinor("−500.25"))
        assertEquals(-MoneyFormatter.MAX_MONEY_MINOR, MoneyFormatter.parseSignedMinor("-1,000,000,000,000"))
        assertNull(MoneyFormatter.parseSignedMinor("1000000000000.01"))
        assertNull(MoneyFormatter.parseSignedMinor("-1000000000000.01"))
        assertNull(MoneyFormatter.parseSignedMinor("99999999999999999999999"))

        assertEquals("-500", MoneyFormatter.minorToSignedInputString(-50_000L))
        assertEquals("-500.25", MoneyFormatter.minorToSignedInputString(-50_025L))
        assertEquals("-0.05", MoneyFormatter.minorToSignedInputString(-5L))
        assertEquals("500", MoneyFormatter.minorToSignedInputString(50_000L))
        assertEquals("", MoneyFormatter.minorToSignedInputString(0L))
    }
}
