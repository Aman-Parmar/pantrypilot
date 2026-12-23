package com.singhsec.pantrypilot.wear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WearStateTest {
    @Test fun parseListAndExpiring() {
        val items = WearState.parseListItems("1\tBananas\t1\tbag\t0\n2\tMilk\t2\tbottle\t1\nbad line")
        assertEquals(2, items.size)
        assertEquals("Bananas", items[0].name)
        assertTrue(items[1].checked)
        val expiring = WearState.parseExpiring("Chicken breast\tUse today\nMilk\tUse in 2 days")
        assertEquals("Use today", expiring[0].second)
        assertTrue(WearState.parseListItems("").isEmpty())
    }

    @Test fun pendingRoundTrip() {
        val pending = listOf(PendingCheck(7, true, "Greek yogurt"), PendingCheck(9, false, "Milk: oat"))
        assertEquals(pending, WearState.decodePending(WearState.encodePending(pending)))
        assertTrue(WearState.decodePending("").isEmpty())
    }
}
