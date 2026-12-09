// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MathEvaluatorTest {

    @Test
    fun basicArithmeticAndFormatting() {
        assertEquals("600.000", MathEvaluator.evaluateFromTextBeforeEquals("150k*4"))
        assertEquals("600.000", MathEvaluator.evaluateFromTextBeforeEquals("150K*4"))
        assertEquals("1.250.000", MathEvaluator.evaluateFromTextBeforeEquals("2.5tr/2"))
        assertEquals("1.250.000", MathEvaluator.evaluateFromTextBeforeEquals("2.5TR/2"))
        assertEquals("450.000", MathEvaluator.evaluateFromTextBeforeEquals("500000-10%"))
        assertEquals("550.000", MathEvaluator.evaluateFromTextBeforeEquals("500000+10%"))
        assertEquals("450.000", MathEvaluator.evaluateFromTextBeforeEquals("500k-10%"))
        assertEquals("150.000", MathEvaluator.evaluateFromTextBeforeEquals("150k"))
        assertEquals("2.500.000", MathEvaluator.evaluateFromTextBeforeEquals("2.5tr"))
    }

    @Test
    fun vietnameseFriendlyOperators() {
        assertEquals("200", MathEvaluator.evaluateFromTextBeforeEquals("10x20"))
        assertEquals("200", MathEvaluator.evaluateFromTextBeforeEquals("10×20"))
        assertEquals("200", MathEvaluator.evaluateFromTextBeforeEquals("10 X 20"))
        assertEquals("5", MathEvaluator.evaluateFromTextBeforeEquals("10:2"))
        assertEquals("5", MathEvaluator.evaluateFromTextBeforeEquals("10 : 2"))
        assertEquals("5", MathEvaluator.evaluateFromTextBeforeEquals("10÷2"))
        assertEquals("600.000", MathEvaluator.evaluateFromTextBeforeEquals("150kx4"))
        assertEquals("5", MathEvaluator.evaluateFromTextBeforeEquals("10000/2k"))
    }

    @Test
    fun decimalsParenthesesAndPrecedence() {
        assertEquals("3,33", MathEvaluator.evaluateFromTextBeforeEquals("10/3"))
        assertEquals("1,5", MathEvaluator.evaluateFromTextBeforeEquals("3/2"))
        assertEquals("900", MathEvaluator.evaluateFromTextBeforeEquals("(100+200)*3"))
        assertEquals("900", MathEvaluator.evaluateFromTextBeforeEquals("2*(500-10%)"))
        assertEquals("132", MathEvaluator.evaluateFromTextBeforeEquals("100+20%+10%"))
        assertEquals("20", MathEvaluator.evaluateFromTextBeforeEquals("200*10%"))
        assertEquals("0", MathEvaluator.evaluateFromTextBeforeEquals("5-5"))
    }

    @Test
    fun vietnameseThousandsAndChainedCalculations() {
        assertEquals("9.448", MathEvaluator.evaluateFromTextBeforeEquals("123+5869=5.992+ 3456"))
        assertEquals("9.448", MathEvaluator.evaluateFromTextBeforeEquals("5.992+3.456"))
        assertEquals("1.500.000", MathEvaluator.evaluateFromTextBeforeEquals("1.000.000+500.000"))
        assertEquals("3.561,99", MathEvaluator.evaluateFromTextBeforeEquals("3.461,99+100"))
        assertEquals("1.250.000", MathEvaluator.evaluateFromTextBeforeEquals("2.5tr/2"))
        assertEquals("3.000.000", MathEvaluator.evaluateFromTextBeforeEquals("1,5tr*2"))
        assertEquals("1", MathEvaluator.evaluateFromTextBeforeEquals("0.125*8"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("123+5869=5.992"))
    }

    @Test
    fun extractsFromProseAndIgnoresNonMath() {
        assertEquals("600.000", MathEvaluator.evaluateFromTextBeforeEquals("Tổng tiền 150k*4"))
        assertEquals("600.000", MathEvaluator.evaluateFromTextBeforeEquals("Tổng:150k*4"))
        assertEquals("10", MathEvaluator.evaluateFromTextBeforeEquals("Câu 1: 5+5"))
        assertEquals("10", MathEvaluator.evaluateFromTextBeforeEquals("Dòng 1 100\n5+5"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("a"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("x"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("123"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("-5"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("test50k"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("a1+2"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("10/0"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals("((10+2"))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals(""))
        assertNull(MathEvaluator.evaluateFromTextBeforeEquals(null))
    }
}
