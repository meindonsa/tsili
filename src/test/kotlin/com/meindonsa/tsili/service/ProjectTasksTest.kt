package com.meindonsa.tsili.service

import com.meindonsa.tsili.model.Task
import com.meindonsa.tsili.model.TaskProject
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectTasksTest {

    @Test
    fun `le dossier personnel est remplacé par un tilde`() {
        assertEquals("~/code/api", portablePath("/home/u/code/api", "/home/u"))
        assertEquals("~/code/api", portablePath("C:/Users/u/code/api", "C:\\Users\\u"))
        assertEquals("/home/user2/api", portablePath("/home/user2/api", "/home/u"))
        assertEquals("/srv/api", portablePath("/srv/api/", "/home/u"))
    }

    @Test
    fun `un projet est reconnu par son dossier, pas par son nom`() {
        val tasks = listOf(
            Task("1", project = TaskProject("api", "~/a/api")),
            Task("2", project = TaskProject("api", "~/b/api")),
            Task("3", project = TaskProject("ancien nom", "~/a/api")),
            Task("4"),
        )
        assertEquals(listOf("1", "3"), tasks.ofProject(TaskProject("api", "~/a/api")).map { it.id })
    }
}
