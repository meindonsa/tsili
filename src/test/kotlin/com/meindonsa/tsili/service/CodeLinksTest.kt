package com.meindonsa.tsili.service

import com.meindonsa.tsili.model.TaskLink
import com.meindonsa.tsili.model.TaskProject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodeLinksTest {

    private val link = TaskLink("~/api/Main.kt", 3, "save()")

    @Test
    fun `la ligne est retrouvée quand le code a bougé`() {
        assertEquals(2, findLine(listOf("a", "b", "  save()"), link))
        assertEquals(4, findLine(listOf("a", "b", "c", "d", "save()"), link))
        // Plusieurs lignes identiques : la plus proche
        assertEquals(3, findLine(listOf("save()", "b", "c", "save()"), link))
    }

    @Test
    fun `une ligne disparue est signalée`() {
        assertNull(findLine(listOf("a", "b", "c", "d"), link))
        assertNull(findLine(emptyList(), link))
        // Lien créé sur une ligne vide : seule la position compte
        assertEquals(2, findLine(listOf("", "b", "", ""), link.copy(text = "")))
        assertNull(findLine(listOf("a", "b"), link.copy(text = "")))
    }

    @Test
    fun `le message dit si c'est le projet ou le fichier qui n'existe plus`() {
        val api = TaskProject("api", "~/api")
        fun message(project: TaskProject?, vararg directories: String) =
            missingFileMessage(link, project) { it in directories }.lines().first()

        assertEquals("Le projet « api » n'existe plus.", message(api))
        assertEquals("Le fichier « Main.kt » n'existe plus.", message(api, "~/api"))
        assertEquals("Le fichier « Main.kt » n'existe plus.", message(null))
        // Le fichier n'était pas dans le projet de la tâche
        assertEquals("Le fichier « Main.kt » n'existe plus.", message(TaskProject("ap", "~/ap")))
    }

    @Test
    fun `le chemin est retrouvé dans le dossier personnel`() {
        assertEquals("/home/u/api/Main.kt", localPath(link.file, "/home/u"))
        assertEquals("C:/Users/u/api/Main.kt", localPath(link.file, "C:\\Users\\u"))
        assertEquals("/srv/Main.kt", localPath("/srv/Main.kt", "/home/u"))
        assertEquals("Main.kt:3", link.label)
    }
}
