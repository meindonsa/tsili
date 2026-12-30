package com.meindonsa.tsili.ui

import com.intellij.openapi.ui.popup.IconButton
import com.intellij.ui.InplaceButton
import com.intellij.ui.PopupHandler
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.ui.components.panels.HorizontalLayout
import com.intellij.util.ui.JBFont
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import com.meindonsa.tsili.model.Task
import com.meindonsa.tsili.model.TaskLink
import java.awt.BorderLayout
import java.awt.Component
import java.awt.event.ActionEvent
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.AbstractAction
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JTextArea
import javax.swing.KeyStroke
import javax.swing.SwingUtilities

/**
 * Ligne d'une tâche : case à cocher, titre (sur plusieurs lignes si besoin), nom du projet,
 * lien vers le code et bouton Supprimer.
 * Un double-clic sur le titre, ou F2 sur la case, permet de le modifier : Entrée ou la perte du focus
 * valide, Échap annule.
 */
internal class TaskRow(
    val task: Task,
    private val listener: Listener,
    showProject: Boolean = true,
) : JPanel(BorderLayout()) {

    interface Listener {
        fun toggled(task: Task, done: Boolean)
        fun renamed(task: Task, title: String)
        fun deleted(task: Task)

        /** Clic sur le lien vers le code. */
        fun linkOpened(task: Task, link: TaskLink)

        /** Clic droit sur la ligne. */
        fun menuRequested(task: Task, component: Component, x: Int, y: Int)

        /** Début ou fin de la saisie : la liste ne doit pas être reconstruite entre les deux. */
        fun editing(row: TaskRow, active: Boolean)
    }

    private val title = JTextArea(task.title).apply {
        isEditable = false
        isFocusable = false
        isOpaque = false
        lineWrap = true
        wrapStyleWord = true
        font = JBFont.label()
        foreground = if (task.done) UIUtil.getInactiveTextColor() else UIUtil.getLabelForeground()
        border = JBUI.Borders.empty(3, 2)
        toolTipText = "Double-cliquer pour modifier"
        addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2 && SwingUtilities.isLeftMouseButton(e)) startEditing()
            }
        })
    }

    /** Lien vers le code, si la tâche en a un. */
    private val link = task.link?.let { link ->
        ActionLink(link.label) { listener.linkOpened(task, link) }.apply {
            font = JBFont.small()
            toolTipText = link.file
        }
    }

    /** Titre, ou champ de saisie pendant la modification, avec le projet et le lien en dessous. */
    private val content = JPanel(BorderLayout()).apply {
        isOpaque = false
        add(title, BorderLayout.CENTER)
        val project = task.project?.name?.takeIf { showProject && it.isNotBlank() }?.let { name ->
            JBLabel(name).apply {
                font = JBFont.small()
                foreground = UIUtil.getContextHelpForeground()
            }
        }
        val details = listOfNotNull(project, link)
        if (details.isNotEmpty()) {
            add(JPanel(HorizontalLayout(JBUI.scale(8))).apply {
                isOpaque = false
                border = JBUI.Borders.empty(0, 2, 3, 0)
                details.forEach { add(it) }
            }, BorderLayout.SOUTH)
        }
    }

    /** Champ de saisie, présent seulement pendant la modification. */
    var editor: JBTextField? = null
        private set

    init {
        isOpaque = false
        val checkBox = JBCheckBox(null, task.done).apply {
            isOpaque = false
            accessibleContext.accessibleName = task.title
            addActionListener { listener.toggled(task, isSelected) }
            onKey(KeyEvent.VK_F2) { startEditing() }
        }
        val deleteButton = InplaceButton(IconButton("Supprimer", TsiliIcons.Delete, TsiliIcons.DeleteHover)) { listener.deleted(task) }
        val menu = object : PopupHandler() {
            override fun invokePopup(component: Component, x: Int, y: Int) =
                listener.menuRequested(task, component, x, y)
        }
        listOfNotNull(this, title, content, link).forEach { it.addMouseListener(menu) }
        add(alignedTop(checkBox), BorderLayout.WEST)
        add(content, BorderLayout.CENTER)
        add(alignedTop(deleteButton), BorderLayout.EAST)
    }

    fun startEditing() {
        if (editor != null) return
        val field = JBTextField(task.title).apply {
            addActionListener { stopEditing(save = true) }
            onKey(KeyEvent.VK_ESCAPE) { stopEditing(save = false) }
            addFocusListener(object : FocusAdapter() {
                override fun focusLost(e: FocusEvent) {
                    // Perte temporaire : autre fenêtre ou menu, la saisie continue au retour
                    if (!e.isTemporary) stopEditing(save = true)
                }
            })
        }
        editor = field
        listener.editing(this, true)
        replaceCenter(title, field)
        field.selectAll()
        field.requestFocusInWindow()
    }

    fun stopEditing(save: Boolean) {
        val field = editor ?: return
        // Remis à null d'abord : retirer le champ lui fait perdre le focus, ce qui rappelle cette fonction
        editor = null
        replaceCenter(field, title)
        val text = field.text.trim()
        if (save && text.isNotEmpty() && text != task.title) listener.renamed(task, text)
        listener.editing(this, false)
    }

    private fun replaceCenter(old: JComponent, new: JComponent) {
        content.remove(old)
        content.add(new, BorderLayout.CENTER)
        revalidate()
        repaint()
    }

    private fun alignedTop(component: JComponent) = JPanel(BorderLayout()).apply {
        isOpaque = false
        border = JBUI.Borders.emptyTop(2)
        add(component, BorderLayout.NORTH)
    }

    private fun JComponent.onKey(keyCode: Int, action: () -> Unit) {
        val name = "tsili.$keyCode"
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(keyCode, 0), name)
        actionMap.put(name, object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent) = action()
        })
    }
}
