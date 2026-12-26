package com.meindonsa.tsili.ui

import com.meindonsa.tsili.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskGroupsTest {

    private val tasks = listOf(
        Task("1", "Un", true, "WebStorm", "2026-01-01"),
        Task("2", "Deux", false, "WebStorm", "2026-01-03"),
        Task("3", "Trois", false, "WebStorm", "2026-01-02"),
        Task("4", "Quatre", true, "PyCharm", "2026-01-01"),
        Task("5", "Cinq", false, "", "2026-01-01"),
    )

    @Test
    fun `IDE courante en premier, tâches terminées en dernier`() {
        val groups = taskGroups(tasks, "WebStorm", hideDone = false)
        assertEquals(listOf("WebStorm", "Autre", "PyCharm"), groups.map { it.ide })
        assertEquals(listOf("3", "2", "1"), groups.first().tasks.map { it.id })
    }

    @Test
    fun `tâches terminées masquées mais comptées`() {
        val groups = taskGroups(tasks, "WebStorm", hideDone = true)
        assertEquals(listOf("WebStorm", "Autre"), groups.map { it.ide })
        assertEquals(listOf("3", "2"), groups.first().tasks.map { it.id })
        assertEquals(1 to 3, groups.first().doneCount to groups.first().total)
        assertTrue(taskGroups(tasks.filter { it.done }, "WebStorm", hideDone = true).isEmpty())
    }
}
