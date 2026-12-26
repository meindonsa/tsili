package com.meindonsa.tsili.ui

import com.intellij.icons.AllIcons
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.ui.popup.IconButton
import com.intellij.openapi.util.text.StringUtil
import com.intellij.ui.InplaceButton
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.components.panels.VerticalLayout
import com.intellij.util.ui.JBFont
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import com.meindonsa.tsili.model.Task
import com.meindonsa.tsili.service.TsiliTaskService
import com.meindonsa.tsili.service.TsiliTaskService.Status
import com.meindonsa.tsili.settings.TsiliConfigurable
import java.awt.BorderLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel

/** Contenu de la tool window : saisie en haut, tâches groupées par IDE, erreurs en bas. */
class TsiliPanel(parent: Disposable) : SimpleToolWindowPanel(true, true) {

    private val service = TsiliTaskService.getInstance()
    private val input = JBTextField().apply { emptyText.text = "Nouvelle tâche…" }
    private val listPanel = JPanel(VerticalLayout(JBUI.scale(2))).apply {
        border = JBUI.Borders.empty(4, 8)
    }
    private val statusLabel = JBLabel().apply {
        foreground = UIUtil.getErrorForeground()
        border = JBUI.Borders.empty(4, 8)
    }

    init {
        val toolbar = ActionManager.getInstance()
            .createActionToolbar("TsiliToolbar", createToolbarActions(), true)
        toolbar.targetComponent = this
        setToolbar(toolbar.component)

        input.addActionListener { submit() }
        val addButton = JButton("Ajouter").apply { addActionListener { submit() } }
        val inputRow = JPanel(BorderLayout(JBUI.scale(4), 0)).apply {
            border = JBUI.Borders.empty(6, 8)
            add(input, BorderLayout.CENTER)
            add(addButton, BorderLayout.EAST)
        }

        // listPanel en NORTH pour que les tâches restent collées en haut
        val scrollContent = JPanel(BorderLayout()).apply { add(listPanel, BorderLayout.NORTH) }
        setContent(JPanel(BorderLayout()).apply {
            add(inputRow, BorderLayout.NORTH)
            add(JBScrollPane(scrollContent).apply { border = JBUI.Borders.empty() }, BorderLayout.CENTER)
            add(statusLabel, BorderLayout.SOUTH)
        })

        service.addListener(parent) { render() }
        render()
        service.reload()
    }

    private fun submit() {
        val text = input.text.trim()
        if (text.isEmpty()) return
        service.add(text)
        input.text = ""
    }

    private fun render() {
        listPanel.removeAll()

        val current = service.currentIde
        // L'IDE courante en premier, puis les autres par ordre alphabétique
        val groups = service.tasks
            .groupBy { it.ide.ifBlank { "Autre" } }
            .toSortedMap(compareBy<String>({ it != current }, { it.lowercase() }))

        if (groups.isEmpty()) {
            listPanel.add(JBLabel("Aucune tâche pour le moment.").apply {
                foreground = UIUtil.getContextHelpForeground()
                border = JBUI.Borders.emptyTop(8)
            })
        }

        groups.forEach { (ide, tasks) ->
            val doneCount = tasks.count { it.done }
            listPanel.add(JBLabel("$ide  ($doneCount/${tasks.size})").apply {
                font = JBFont.label().asBold()
                border = JBUI.Borders.emptyTop(10)
            })
            tasks.sortedWith(compareBy<Task>({ it.done }, { it.createdAt }))
                .forEach { listPanel.add(taskRow(it)) }
        }

        val error = (service.status as? Status.Error)?.message
        statusLabel.text = error?.let { "<html>${StringUtil.escapeXmlEntities(it)}</html>" }.orEmpty()
        statusLabel.isVisible = error != null

        listPanel.revalidate()
        listPanel.repaint()
    }

    private fun taskRow(task: Task): JComponent {
        val checkBox = JBCheckBox(task.title, task.done).apply {
            isOpaque = false
            if (task.done) foreground = UIUtil.getInactiveTextColor()
            addActionListener { service.setDone(task, isSelected) }
        }
        val deleteButton = InplaceButton(IconButton("Supprimer", TsiliIcons.Delete, TsiliIcons.DeleteHover)) { service.delete(task) }
        return JPanel(BorderLayout()).apply {
            isOpaque = false
            add(checkBox, BorderLayout.CENTER)
            add(deleteButton, BorderLayout.EAST)
        }
    }

    private fun createToolbarActions() = DefaultActionGroup(
        object : DumbAwareAction("Rafraîchir", "Relire le fichier des tâches", AllIcons.Actions.Refresh) {
            override fun actionPerformed(e: AnActionEvent) = service.reload()
        },
        object : DumbAwareAction("Paramètres", "Choisir l'emplacement du fichier des tâches", AllIcons.General.Settings) {
            override fun actionPerformed(e: AnActionEvent) {
                ShowSettingsUtil.getInstance().showSettingsDialog(e.project, TsiliConfigurable::class.java)
            }
        },
    )
}
