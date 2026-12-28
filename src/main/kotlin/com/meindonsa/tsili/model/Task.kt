package com.meindonsa.tsili.model

import com.google.gson.JsonElement

/** Projet auquel une tâche est rattachée. [path] l'identifie, avec `~` pour le dossier personnel. */
data class TaskProject(val name: String = "", val path: String = "")

/**
 * Ligne de code reliée à une tâche. [file] est un chemin complet, avec `~` pour le dossier personnel ; [line] commence
 * à 1 ; [text] est le contenu de la ligne, qui permet de la retrouver quand le code a bougé.
 */
data class TaskLink(val file: String = "", val line: Int = 1, val text: String = "") {
    /** Texte affiché, ex. « Main.kt:42 ». */
    val label: String get() = "${file.substringAfterLast('/')}:$line"
}

/** Une tâche. */
data class Task(
    val id: String = "",
    val title: String = "",
    val done: Boolean = false,
    val ide: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    /** `null` : tâche générale, sans projet. */
    val project: TaskProject? = null,
    val link: TaskLink? = null,
    /**
     * Champs du fichier que cette version de Tsili ne connaît pas, écrits par une version plus récente
     * installée dans une autre IDE. Ils sont réécrits tels quels.
     */
    @Transient
    val extra: Map<String, JsonElement> = emptyMap(),
)

/** Document JSON complet enregistré dans le fichier local commun à toutes les IDE (tasks.json). */
data class TaskDocument(
    val version: Int = 1,
    /** Horodatage (ms) de la dernière écriture. */
    val updatedAt: Long = 0,
    val tasks: List<Task>? = null,
    /** Champs inconnus de cette version, voir [Task.extra]. */
    @Transient
    val extra: Map<String, JsonElement> = emptyMap(),
) {
    val taskList: List<Task> get() = tasks.orEmpty()
}
