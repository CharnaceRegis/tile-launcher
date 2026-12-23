package com.tilelauncher.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DockOpsTest {

    private fun dock(vararg items: String?) = items.toList() + List(DockOps.SLOTS - items.size) { null }

    @Test
    fun pinTakesFirstFreeSlot() {
        assertEquals(dock("a", "c", "b"), DockOps.pin(dock("a", null, "b"), "c"))
    }

    @Test
    fun pinDoesNotDuplicate() {
        val d = dock("a", null, "b")
        assertEquals(d, DockOps.pin(d, "b"))
    }

    @Test
    fun pinOnFullDockIsRefused() {
        assertNull(DockOps.pin(dock("a", "b", "c", "d", "e"), "f"))
    }

    @Test
    fun pinReusesHiddenSlotAndKeepsOtherHiddenApps() {
        // x et y sont désactivées : affichées vides. Seule la première case libre affichée est reprise.
        val stored = dock("a", "x", "y")
        val shown = dock("a", null, null)
        assertEquals(dock("a", "c", "y"), DockOps.pin(stored, "c") { shown[it] == null })
    }

    @Test
    fun unpinLeavesOthersInPlace() {
        assertEquals(dock("a", null, "c"), DockOps.unpin(dock("a", "b", "c"), "b"))
    }

    @Test
    fun moveOntoOccupiedSlotSwaps() {
        assertEquals(dock("c", "b", "a"), DockOps.move(dock("a", "b", "c"), 0, 2))
    }

    @Test
    fun moveOntoEmptySlotEmptiesOrigin() {
        assertEquals(dock(null, "b", "c", null, "a"), DockOps.move(dock("a", "b", "c"), 0, 4))
    }

    @Test
    fun moveOutOfBoundsChangesNothing() {
        val d = dock("a", "b")
        assertEquals(d, DockOps.move(d, 0, DockOps.SLOTS))
        assertEquals(d, DockOps.move(d, -1, 1))
    }

    @Test
    fun fromColumnsPlacesByColumnAndDropsOutOfRange() {
        assertEquals(
            dock(null, "b", null, "a"),
            DockOps.fromColumns(listOf(3 to "a", 1 to "b", DockOps.SLOTS to "x", -1 to "y", 1 to "z")),
        )
    }

    private val write = { s: String -> JSONObject().put("v", s) }
    private val read = { o: JSONObject -> o.getString("v") }

    @Test
    fun encodeThenDecodeRoundTrips() {
        val d = dock("a", null, "b", null, "c")
        assertEquals(d, DockOps.decode(JSONArray(DockOps.encode(d, write).toString()), read))
    }

    @Test
    fun unreadableEntryBecomesEmptySlot() {
        val array = JSONArray("""[{"v": "a"}, {"bad": 1}, 42, {"v": "b"}]""")
        assertEquals(dock("a", null, null, "b"), DockOps.decode(array, read))
    }

    @Test
    fun decodeKeepsFiveSlots() {
        val array = JSONArray((1..9).map { JSONObject().put("v", "a$it") })
        assertEquals((1..5).map { "a$it" }, DockOps.decode(array, read))
        assertEquals(dock(), DockOps.decode(JSONArray(), read))
    }

    @Test
    fun decodeMovesSixthAppIntoFreeSlot() {
        val array = JSONArray("""[{"v": "a"}, null, {"v": "c"}, null, null, {"v": "f"}]""")
        assertEquals(dock("a", "f", "c"), DockOps.decode(array, read))
    }
}
