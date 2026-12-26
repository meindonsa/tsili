package com.meindonsa.tsili.model

/** Une tâche. */
data class Task(
    val id: String = "",
    val title: String = "",
    val done: Boolean = false,
    val ide: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
)

/** Document JSON complet enregistré dans le fichier local commun à toutes les IDE (tasks.json). */
data class TaskDocument(
    val version: Int = 1,
    /** Horodatage (ms) de la dernière écriture. */
    val updatedAt: Long = 0,
    val tasks: List<Task>? = null,
) {
    val taskList: List<Task> get() = tasks.orEmpty()
}
