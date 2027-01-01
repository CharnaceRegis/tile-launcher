package com.tilelauncher.ui.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.tilelauncher.data.StartItem
import com.tilelauncher.data.Tile
import com.tilelauncher.data.TileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.lang.reflect.Proxy

/** Deux tuiles larges l'une sous l'autre, cases de 100 px : la 2 est tenue par son centre et montée vers la 1. */
class StartControllerTest {
    private val calls = mutableListOf<List<Any?>>()
    private val actions = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(StartActions::class.java)) { _, method, args ->
        calls += listOf(method.name) + args.orEmpty()
        null
    } as StartActions
    private val haptics = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
    }
    private val controller = StartController().apply {
        // Le geste ne lit que la tuile : l'enveloppe Widget évite de fabriquer une appli Android.
        val items = listOf(1L to 0, 2L to 1).map { (id, row) -> StartItem.Widget(Tile(id, size = TileSize.W2H1, col = 0, row = row)) }
        bind(computeGeometry(items.map { it.tile }, 90f, 10f), items, actions, haptics)
        dragStart(Offset(95f, 145f))
    }

    private fun moveTo(y: Float) = controller.dragBy(Offset(0f, y - controller.finger.y))

    private companion object {
        const val MIDDLE = 45f
        const val EDGE_OF_FIRST = 80f
    }

    @Test
    fun middleOfATileGroupsWithoutPartingIt() {
        moveTo(MIDDLE)
        controller.part()
        assertNull(controller.parted)
        assertEquals(1L, controller.folderCandidateId)
        controller.armFolder(1)
        controller.part()
        assertNull(controller.parted)
        controller.dragEnd()
        assertEquals(listOf(listOf<Any?>("dropOnto", 2L, 1L)), calls)
    }

    @Test
    fun edgeOfATilePartsItAndTheGapStaysOpenOnceRecentred() {
        moveTo(EDGE_OF_FIRST)
        controller.part()
        assertEquals(0, controller.parted?.row)
        moveTo(MIDDLE)
        assertEquals(0, controller.parted?.row)
        assertNull(controller.folderCandidateId)
        controller.dragEnd()
        assertEquals(listOf(listOf<Any?>("place", 2L, 0, 0)), calls)
        assertNull(controller.parted)
    }

    @Test
    fun leavingTheGapThenComingBackCanGroup() {
        moveTo(EDGE_OF_FIRST)
        controller.part()
        moveTo(245f)
        assertNull(controller.parted)
        moveTo(MIDDLE)
        assertEquals(1L, controller.folderCandidateId)
    }

    @Test
    fun droppingInTheMiddleBeforeTheRingIsFullPlaces() {
        moveTo(MIDDLE)
        controller.dragEnd()
        assertEquals(listOf(listOf<Any?>("place", 2L, 0, 0)), calls)
    }

    @Test
    fun tremblingFingerKeepsTheRingButALightTouchOfTheEdgeDoesNotStartIt() {
        moveTo(70f)
        assertNull(controller.folderCandidateId)
        moveTo(MIDDLE)
        moveTo(70f)
        assertEquals(1L, controller.folderCandidateId)
    }

    @Test
    fun onlyARealMoveCountsAsLeavingTheRestingPlace() {
        val start = controller.restingAt
        moveTo(start.y - 8f)
        assertEquals("tremblement", start, controller.restingAt)
        moveTo(start.y - 12f)
        assertEquals("déplacement", controller.finger, controller.restingAt)
    }
}
