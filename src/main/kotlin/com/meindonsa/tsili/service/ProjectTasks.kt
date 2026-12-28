package com.meindonsa.tsili.service

import com.intellij.openapi.project.Project
import com.meindonsa.tsili.model.Task
import com.meindonsa.tsili.model.TaskProject

/** Projet ouvert, tel qu'il est enregistré dans une tâche ; `null` s'il n'a pas de dossier. */
internal fun taskProject(project: Project): TaskProject? =
    project.basePath?.takeIf { !project.isDefault }?.let { TaskProject(project.name, portablePath(it, System.getProperty("user.home"))) }

/** Remplace le dossier personnel par `~`, pour reconnaître le projet sur une autre machine rangée de la même façon. */
internal fun portablePath(path: String, home: String): String {
    val normalized = path.replace('\\', '/').trimEnd('/')
    val root = home.replace('\\', '/').trimEnd('/')
    return if (root.isNotEmpty() && normalized.startsWith("$root/")) "~" + normalized.substring(root.length) else normalized
}

/** Tâches rattachées à [project], reconnu par son dossier : deux projets peuvent porter le même nom. */
internal fun List<Task>.ofProject(project: TaskProject): List<Task> = filter { it.project?.path == project.path }
