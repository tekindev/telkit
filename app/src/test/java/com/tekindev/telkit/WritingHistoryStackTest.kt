package com.tekindev.telkit

import com.tekindev.telkit.domain.writing.WritingHistoryStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WritingHistoryStackTest {

    @Test
    fun pushUndoRedo_behavesAsExpected() {
        val stack = WritingHistoryStack("ilk")
        assertFalse(stack.canUndo)
        assertFalse(stack.canRedo)
        assertNull(stack.undo())

        stack.push("ilk") // duplicate ignored
        assertFalse(stack.canUndo)

        stack.push("ikinci")
        stack.push("üçüncü")
        assertTrue(stack.canUndo)
        assertFalse(stack.canRedo)

        assertEquals("ikinci", stack.undo())
        assertTrue(stack.canRedo)
        assertEquals("ilk", stack.undo())
        assertFalse(stack.canUndo)

        assertEquals("ikinci", stack.redo())
        // Pushing new branch clears redo stack
        stack.push("yeni dal")
        assertFalse(stack.canRedo)
        assertEquals("yeni dal", stack.current)
        assertEquals("ikinci", stack.undo())
    }

    @Test
    fun push_respectsMaxStepsCap() {
        val stack = WritingHistoryStack("s0", maxSteps = 4)
        stack.push("s1")
        stack.push("s2")
        stack.push("s3")
        stack.push("s4")
        assertEquals("s3", stack.undo())
        assertEquals("s2", stack.undo())
        assertEquals("s1", stack.undo())
        assertFalse(stack.canUndo)
    }
}
