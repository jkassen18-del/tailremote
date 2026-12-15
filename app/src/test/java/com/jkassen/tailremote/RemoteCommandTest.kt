package com.jkassen.tailremote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteCommandTest {
    @Test
    fun singleKeyUsesInputKeyevent() {
        assertEquals("input keyevent 19", keyEventCommand(listOf(19)))
    }

    @Test
    fun burstOfKeysUsesOneShellCommand() {
        assertEquals("input keyevent 19 19 22 23", keyEventCommand(listOf(19, 19, 22, 23)))
    }

    @Test
    fun emptyBatchIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            keyEventCommand(emptyList())
        }
    }
}
