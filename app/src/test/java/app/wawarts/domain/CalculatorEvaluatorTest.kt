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
}
