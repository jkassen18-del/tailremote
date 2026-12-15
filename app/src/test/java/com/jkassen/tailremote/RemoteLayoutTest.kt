package com.jkassen.tailremote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteLayoutTest {
    private val buttons = RemoteLayout.buttons

    @Test
    fun idsAreUnique() {
        assertEquals(buttons.size, buttons.map { it.id }.toSet().size)
    }

    @Test
    fun everyButtonFitsInsideDesignSpace() {
        for (b in buttons) {
            assertTrue("${b.id} has a positive size", b.w > 0 && b.h > 0)
            assertTrue("${b.id} is inside the design width", b.x >= 0 && b.x + b.w <= RemoteLayout.WIDTH)
            assertTrue("${b.id} is inside the design height", b.y >= 0 && b.y + b.h <= RemoteLayout.HEIGHT)
        }
    }

    @Test
    fun buttonsDoNotOverlap() {
        for (i in buttons.indices) for (j in i + 1 until buttons.size) {
            val a = buttons[i]
            val b = buttons[j]
            val overlaps = a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h
            assertTrue("${a.id} overlaps ${b.id}", !overlaps)
        }
    }

    @Test
    fun dpadHotspotsStayInsideTheRing() {
        val ringEnd = RemoteLayout.RING_X + RemoteLayout.RING_SIZE
        val ringBottom = RemoteLayout.RING_Y + RemoteLayout.RING_SIZE
        for (b in buttons.filter { it.dpad }) {
            assertTrue(
                "${b.id} is inside the ring",
                b.x >= RemoteLayout.RING_X && b.x + b.w <= ringEnd &&
                    b.y >= RemoteLayout.RING_Y && b.y + b.h <= ringBottom,
            )
        }
    }

    @Test
    fun navigationKeysAreMapped() {
        val byId = buttons.associateBy { it.id }
        assertEquals(Keys.UP, byId.getValue("up").keyCode)
        assertEquals(Keys.DOWN, byId.getValue("down").keyCode)
        assertEquals(Keys.LEFT, byId.getValue("left").keyCode)
        assertEquals(Keys.RIGHT, byId.getValue("right").keyCode)
        assertEquals(Keys.CENTER, byId.getValue("ok").keyCode)
        assertEquals(Keys.BACK, byId.getValue("back").keyCode)
        assertEquals(Keys.HOME, byId.getValue("home").keyCode)
    }

    @Test
    fun noPreviousRemoteKeyWasDropped() {
        val keys = buttons.map { it.keyCode }.toSet()
        val expected = setOf(
            Keys.SEARCH, Keys.POWER, Keys.UP, Keys.DOWN, Keys.LEFT, Keys.RIGHT, Keys.CENTER,
            Keys.BACK, Keys.HOME, Keys.MENU, Keys.REWIND, Keys.PLAY_PAUSE, Keys.FFWD,
            Keys.VOL_UP, Keys.VOL_DOWN, Keys.MUTE, Keys.SETTINGS,
        )
        assertEquals(expected, keys)
    }
}
