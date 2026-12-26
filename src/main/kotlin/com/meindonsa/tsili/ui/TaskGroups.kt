package com.meindonsa.tsili.ui

import com.meindonsa.tsili.model.Task

/** Tâches d'une IDE à afficher ; [doneCount] et [total] comptent aussi les tâches masquées. */
internal data class TaskGroup(val ide: String, val tasks: List<Task>, val doneCount: Int, val total: Int)

/**
 * Groupes à afficher : [currentIde] en premier, puis les autres par ordre alphabétique. Dans un groupe, les tâches
 * à faire précèdent les tâches terminées. Un groupe dont toutes les tâches sont masquées n'apparaît pas.
 */
internal fun taskGroups(tasks: List<Task>, currentIde: String, hideDone: Boolean): List<TaskGroup> =
    tasks.groupBy { it.ide.ifBlank { "Autre" } }
        .toSortedMap(compareBy<String>({ it != currentIde }, { it.lowercase() }, { it }))
        .map { (ide, group) ->
            val visible = group.filterNot { hideDone && it.done }.sortedWith(compareBy({ it.done }, { it.createdAt }))
            TaskGroup(ide, visible, group.count { it.done }, group.size)
        }
        .filter { it.tasks.isNotEmpty() }
