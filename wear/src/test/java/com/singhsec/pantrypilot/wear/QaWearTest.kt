package com.singhsec.pantrypilot.wear

import org.junit.Assert.*
import org.junit.Test

/** Wear payload parsing / pending check-off queue edges. */
class QaWearTest {
    @Test fun parseMalformedLines() {
        val items = WearState.parseListItems(
            "1\tBananas\t1\tbag\t0\n" +
            "notanumber\tBad\t1\titem\t0\n" +
            "2\tToo few\t1\n" +
            "\n" +
            "3\tMilk: oat\t2\tbottle\t1\n" +
            "4\tEggs\t6\titem\tanything")
        assertEquals(listOf(1L, 3L, 4L), items.map { it.id })
        assertEquals("Milk: oat", items[1].name)
        assertTrue(items[1].checked)
        assertFalse(items[2].checked) // only "1" means checked
        assertTrue(WearState.parseExpiring("").isEmpty())
        assertEquals(listOf("Milk" to "Use today"),
            WearState.parseExpiring("Milk\tUse today\nbroken line\n"))
    }

    @Test fun pendingEncodingEdges() {
        val pending = listOf(
            PendingCheck(1, true, "Milk: oat"),
            PendingCheck(2, false, "Tab\tand\nnewline"))
        val decoded = WearState.decodePending(WearState.encodePending(pending))
        assertEquals(2, decoded.size)
        assertEquals("Milk: oat", decoded[0].name)
        assertEquals("Tab and newline", decoded[1].name) // separators cleaned
        assertTrue(WearState.decodePending("garbage\n1\t2").isEmpty())
        assertEquals(emptyList<PendingCheck>(), WearState.decodePending(""))
    }

    @Test fun openCountLogic() {
        // Complication/tile count unchecked only.
        val items = WearState.parseListItems(
            "1\tA\t1\titem\t0\n2\tB\t1\titem\t1\n3\tC\t1\titem\t0")
        assertEquals(2, items.count { !it.checked })
        assertEquals(0, WearState.parseListItems("").count { !it.checked })
    }
}
