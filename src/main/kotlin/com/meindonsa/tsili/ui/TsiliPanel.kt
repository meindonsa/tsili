package com.meindonsa.tsili.ui

import com.intellij.icons.AllIcons
import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.DumbAwareToggleAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.util.text.StringUtil
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.components.panels.VerticalLayout
import com.intellij.util.ui.JBFont
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import com.meindonsa.tsili.model.Task
import com.meindonsa.tsili.model.TaskLink
import com.meindonsa.tsili.service.TsiliTaskService
import com.meindonsa.tsili.service.TsiliTaskService.Status
import com.meindonsa.tsili.service.linkAt
import com.meindonsa.tsili.service.ofProject
import com.meindonsa.tsili.service.openLink
import com.meindonsa.tsili.service.taskProject
import com.meindonsa.tsili.settings.TsiliConfigurable
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Rectangle
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.Scrollable
import javax.swing.SwingUtilities

/** Contenu de la tool window : saisie en haut, tâches groupées par IDE, erreurs en bas. */
class TsiliPanel(private val project: Project, parent: Disposable) : SimpleToolWindowPanel(true, true) {

    private val service = TsiliTaskService.getInstance()
    private val currentProject = taskProject(project)

    /** N'afficher que les tâches du projet ouvert : préférence propre à ce projet. */
    private var onlyProject: Boolean
        get() = currentProject != null && PropertiesComponent.getInstance(project).getBoolean(ONLY_PROJECT_KEY)
        set(value) {
            PropertiesComponent.getInstance(project).setValue(ONLY_PROJECT_KEY, value)
            render()
        }
    private val input = JBTextField().apply { emptyText.text = "Nouvelle tâche…" }
    private val listPanel = JPanel(VerticalLayout(JBUI.scale(2))).apply {
        border = JBUI.Borders.empty(4, 8)
    }
    private val statusLabel = JBLabel().apply {
        foreground = UIUtil.getErrorForeground()
        border = JBUI.Borders.empty(4, 8)
    }

    private val undoLabel = JBLabel()
    private val undoBar = JPanel(BorderLayout(JBUI.scale(8), 0)).apply {
        border = JBUI.Borders.empty(4, 8)
        isVisible = false
        add(undoLabel, BorderLayout.CENTER)
        add(ActionLink("Annuler") { service.undoDelete() }, BorderLayout.EAST)
    }

    /** Ligne en cours de modification. */
    private var editingRow: TaskRow? = null

    private val rowListener = object : TaskRow.Listener {
        override fun toggled(task: Task, done: Boolean) = service.setDone(task, done)
        override fun renamed(task: Task, title: String) = service.rename(task, title)
        override fun deleted(task: Task) = service.delete(listOf(task))

        override fun linkOpened(task: Task, link: TaskLink) = openLink(project, link, task.project)

        override fun menuRequested(task: Task, component: Component, x: Int, y: Int) {
            ActionManager.getInstance().createActionPopupMenu("TsiliTask", createTaskActions(task))
                .component.show(component, x, y)
        }

        override fun editing(row: TaskRow, active: Boolean) {
            if (active) {
                editingRow?.stopEditing(save = true)
                editingRow = row
            } else if (editingRow === row) {
                editingRow = null
                render()
            }
        }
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
        val scrollContent = ViewportWidthPanel().apply { add(listPanel, BorderLayout.NORTH) }
        setContent(JPanel(BorderLayout()).apply {
            add(inputRow, BorderLayout.NORTH)
            add(JBScrollPane(scrollContent).apply { border = JBUI.Borders.empty() }, BorderLayout.CENTER)
            add(JPanel(BorderLayout()).apply {
                add(undoBar, BorderLayout.NORTH)
                add(statusLabel, BorderLayout.SOUTH)
            }, BorderLayout.SOUTH)
        })

        service.addListener(parent) { render() }
        render()
        service.reload()
    }

    private fun submit() {
        val text = input.text.trim()
        if (text.isEmpty()) return
        service.add(text, currentProject)
        input.text = ""
    }

    private fun render() {
        // Pendant une saisie, la liste reste en place ; elle est reconstruite à la fin
        if (editingRow == null) renderTasks()

        val deleted = service.lastDeleted
        undoLabel.text = if (deleted.size > 1) "${deleted.size} tâches supprimées." else "Tâche supprimée."
        undoBar.isVisible = deleted.isNotEmpty()

        val error = (service.status as? Status.Error)?.message
        statusLabel.text = error?.let { "<html>${StringUtil.escapeXmlEntities(it)}</html>" }.orEmpty()
        statusLabel.isVisible = error != null
    }

    /** Tâches concernées par le filtre « Ce projet uniquement ». */
    private fun tasksInScope(): List<Task> =
        if (onlyProject && currentProject != null) service.tasks.ofProject(currentProject) else service.tasks

    private fun renderTasks() {
        listPanel.removeAll()

        val tasks = tasksInScope()
        val groups = taskGroups(tasks, service.currentIde, service.hideDone)
        if (groups.isEmpty()) {
            val text = when {
                tasks.isNotEmpty() -> "Toutes les tâches sont terminées."
                service.tasks.isNotEmpty() -> "Aucune tâche pour ce projet."
                else -> "Aucune tâche pour le moment."
            }
            listPanel.add(JBLabel(text).apply {
                foreground = UIUtil.getContextHelpForeground()
                border = JBUI.Borders.emptyTop(8)
            })
        }

        groups.forEach { group ->
            listPanel.add(JBLabel("${group.ide}  (${group.doneCount}/${group.total})").apply {
                font = JBFont.label().asBold()
                border = JBUI.Borders.emptyTop(10)
            })
            group.tasks.forEach { listPanel.add(TaskRow(it, rowListener, showProject = !onlyProject)) }
        }

        listPanel.revalidate()
        listPanel.repaint()
    }

    /** Menu du clic droit sur une tâche. */
    internal fun createTaskActions(task: Task) = DefaultActionGroup().apply {
        // Après la fermeture du menu, qui reprendrait sinon le focus au champ de saisie
        add(DumbAwareAction.create("Modifier") { SwingUtilities.invokeLater { edit(task) } })
        if (currentProject != null && task.project?.path != currentProject.path) {
            add(DumbAwareAction.create("Rattacher à ce projet") { service.setProject(task, currentProject) })
        }
        if (task.project != null) {
            add(DumbAwareAction.create("Détacher du projet") { service.setProject(task, null) })
        }
        addSeparator()
        task.link?.let { link -> add(DumbAwareAction.create("Ouvrir le code") { openLink(project, link, task.project) }) }
        FileEditorManager.getInstance(project).selectedTextEditor?.let { linkAt(it) }?.let { link ->
            if (link != task.link) add(DumbAwareAction.create("Relier à ${link.label}") { service.setLink(task, link) })
        }
        if (task.link != null) add(DumbAwareAction.create("Retirer le lien") { service.setLink(task, null) })
        addSeparator()
        add(DumbAwareAction.create("Supprimer") { service.delete(listOf(task)) })
    }

    /** Cherche la ligne affichée : la liste a pu être reconstruite pendant que le menu était ouvert. */
    private fun edit(task: Task) {
        listPanel.components.filterIsInstance<TaskRow>().firstOrNull { it.task.id == task.id }?.startEditing()
    }

    private fun createToolbarActions() = DefaultActionGroup(
        object : DumbAwareAction("Rafraîchir", "Relire le fichier des tâches", AllIcons.Actions.Refresh) {
            override fun actionPerformed(e: AnActionEvent) = service.reload()
        },
        object : DumbAwareToggleAction("Ce projet uniquement", "Afficher seulement les tâches du projet ouvert", AllIcons.General.Filter) {
            override fun getActionUpdateThread() = ActionUpdateThread.BGT
            override fun update(e: AnActionEvent) {
                super.update(e)
                e.presentation.isVisible = currentProject != null
            }

            override fun isSelected(e: AnActionEvent) = onlyProject
            override fun setSelected(e: AnActionEvent, state: Boolean) {
                onlyProject = state
            }
        },
        object : DumbAwareToggleAction("Masquer les tâches terminées", null, AllIcons.Actions.ToggleVisibility) {
            override fun getActionUpdateThread() = ActionUpdateThread.BGT
            override fun isSelected(e: AnActionEvent) = service.hideDone
            override fun setSelected(e: AnActionEvent, state: Boolean) {
                service.hideDone = state
            }
        },
        object : DumbAwareAction("Effacer les tâches terminées", "Supprimer les tâches terminées de la liste, y compris masquées", AllIcons.Actions.GC) {
            override fun getActionUpdateThread() = ActionUpdateThread.BGT
            override fun update(e: AnActionEvent) {
                e.presentation.isEnabled = tasksInScope().any { it.done }
            }

            override fun actionPerformed(e: AnActionEvent) = service.delete(tasksInScope().filter { it.done })
        },
        object : DumbAwareAction("Paramètres", "Choisir l'emplacement du fichier des tâches", AllIcons.General.Settings) {
            override fun actionPerformed(e: AnActionEvent) {
                ShowSettingsUtil.getInstance().showSettingsDialog(e.project, TsiliConfigurable::class.java)
            }
        },
    )
}

private const val ONLY_PROJECT_KEY = "com.meindonsa.tsili.onlyProject"

/** Contenu défilant qui garde la largeur visible : les titres longs passent à la ligne au lieu de déborder. */
private class ViewportWidthPanel : JPanel(BorderLayout()), Scrollable {
    override fun getPreferredScrollableViewportSize() = preferredSize
    override fun getScrollableTracksViewportWidth() = true
    override fun getScrollableTracksViewportHeight() = false
    override fun getScrollableUnitIncrement(visible: Rectangle, orientation: Int, direction: Int) = JBUI.scale(20)
    override fun getScrollableBlockIncrement(visible: Rectangle, orientation: Int, direction: Int) = visible.height
}
