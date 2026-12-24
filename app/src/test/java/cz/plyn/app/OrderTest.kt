package cz.plyn.app

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OrderTest {
    private fun offer(period: String = "injection", rate: String = "1000", price: String = "12.5", fixed: Boolean = false) =
        Offer(period, BigDecimal(rate), BigDecimal(price), fixed, true, 2)

    @Test fun injectionIsPositive() = assertEquals(500L, buildOrder(offer(), "500", "13").value)

    @Test fun withdrawalIsNegative() =
        assertEquals(-500L, buildOrder(offer("withdrawal", "-1000"), "500", "13").value)

    @Test fun fixedPriceIgnoresInput() =
        assertEquals("12.5", buildOrder(offer(fixed = true), "500", "1").price)

    @Test fun decimalCommaAndDayCost() {
        val order = buildOrder(offer(), "1000", "13,50")
        assertEquals("13.5", order.price)
        assertEquals(0, BigDecimal("13.5").compareTo(order.dayCost))
    }

    @Test fun rejectsBadInput() {
        for ((volume, price) in listOf("0" to "13", "-5" to "13", "1.5" to "13", "1001" to "13", "10" to "12", "10" to "13.555", "10" to "")) {
            assertThrows(IllegalArgumentException::class.java) { buildOrder(offer(), volume, price) }
        }
        assertThrows(IllegalArgumentException::class.java) { buildOrder(offer("jiny"), "10", "13") }
    }
}
