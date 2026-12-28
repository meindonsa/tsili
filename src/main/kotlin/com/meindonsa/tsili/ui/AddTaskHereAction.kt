package com.meindonsa.tsili.ui

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.NonEmptyInputValidator
import com.meindonsa.tsili.service.TsiliTaskService
import com.meindonsa.tsili.service.linkAt
import com.meindonsa.tsili.service.taskProject

/** Menu du clic droit dans l'éditeur : ajoute une tâche reliée à la ligne courante. */
class AddTaskHereAction : DumbAwareAction() {

    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val document = e.getData(CommonDataKeys.EDITOR)?.document
        val file = document?.let { FileDocumentManager.getInstance().getFile(it) }
        e.presentation.isEnabledAndVisible = e.project != null && file?.isInLocalFileSystem == true
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val editor = e.getData(CommonDataKeys.EDITOR) ?: return
        val link = linkAt(editor) ?: return
        // Le texte sélectionné sert de titre par défaut
        val selected = editor.selectionModel.selectedText.orEmpty().lines().map { it.trim() }.firstOrNull { it.isNotEmpty() }
        val title = Messages.showInputDialog(
            project, "Tâche reliée à ${link.label} :", "Ajouter une Tâche", null, selected, NonEmptyInputValidator(),
        ) ?: return
        TsiliTaskService.getInstance().add(title, taskProject(project), link)
    }
}
