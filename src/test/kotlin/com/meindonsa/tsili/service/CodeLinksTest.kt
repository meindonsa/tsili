package com.meindonsa.tsili.service

import com.meindonsa.tsili.model.TaskLink
import org.junit.Assert.assertEquals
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
    fun `sans la ligne d'origine, l'ancienne position est gardée`() {
        assertEquals(2, findLine(listOf("a", "b", "c", "d"), link))
        assertEquals(1, findLine(listOf("a", "b"), link))
        assertEquals(0, findLine(emptyList(), link))
        assertEquals(2, findLine(listOf("", "b", "c", ""), link.copy(text = "")))
    }

    @Test
    fun `le chemin est retrouvé dans le dossier personnel`() {
        assertEquals("/home/u/api/Main.kt", localPath(link.file, "/home/u"))
        assertEquals("C:/Users/u/api/Main.kt", localPath(link.file, "C:\\Users\\u"))
        assertEquals("/srv/Main.kt", localPath("/srv/Main.kt", "/home/u"))
        assertEquals("Main.kt:3", link.label)
    }
}
