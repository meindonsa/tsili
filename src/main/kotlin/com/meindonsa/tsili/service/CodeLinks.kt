package com.meindonsa.tsili.service

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.colors.EditorColors
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.LocalFileSystem
import com.meindonsa.tsili.model.TaskLink
import javax.swing.Timer
import kotlin.math.abs

/** Lien vers la ligne du curseur, ou le début de la sélection ; `null` si le fichier n'est pas sur le disque. */
internal fun linkAt(editor: Editor): TaskLink? {
    val document = editor.document
    val file = FileDocumentManager.getInstance().getFile(document)?.takeIf { it.isInLocalFileSystem } ?: return null
    val selection = editor.selectionModel
    val offset = if (selection.hasSelection()) selection.selectionStart else editor.caretModel.offset
    val line = document.getLineNumber(offset)
    val text = document.getText(TextRange(document.getLineStartOffset(line), document.getLineEndOffset(line)))
    return TaskLink(portablePath(file.path, System.getProperty("user.home")), line + 1, text.trim().take(MAX_LINE_TEXT))
}

/** Ouvre le code relié à une tâche, ou prévient si le fichier n'existe plus. */
internal fun openLink(project: Project, link: TaskLink) {
    val application = ApplicationManager.getApplication()
    // La recherche sur le disque ne doit pas bloquer l'interface
    application.executeOnPooledThread {
        val file = LocalFileSystem.getInstance().refreshAndFindFileByPath(localPath(link.file, System.getProperty("user.home")))
            ?.takeIf { !it.isDirectory }
        val line = if (file == null) 0 else runReadActionBlocking {
            val lines = FileDocumentManager.getInstance().getDocument(file)?.charsSequence?.lines()
            findLine(lines.orEmpty(), link)
        }
        application.invokeLater({
            if (file != null && file.isValid) {
                val target = OpenFileDescriptor(project, file, line, 0)
                val editor = FileEditorManager.getInstance(project).openTextEditor(target, true)
                if (editor != null) highlightLine(editor, line) else target.navigate(true)
            } else {
                Messages.showWarningDialog(project, "Le fichier « ${link.file} » est introuvable.", "Tsili")
            }
        }, project.disposed)
    }
}

/** Met la ligne en surbrillance quelques secondes, avec la couleur des résultats de recherche du thème. */
private fun highlightLine(editor: Editor, line: Int) {
    if (line >= editor.document.lineCount) return
    val highlighter = editor.markupModel
        .addLineHighlighter(EditorColors.SEARCH_RESULT_ATTRIBUTES, line, HighlighterLayer.SELECTION - 1)
    // Sans effet si l'éditeur a été fermé entre-temps
    Timer(HIGHLIGHT_MS) { highlighter.dispose() }.apply { isRepeats = false }.start()
}

/**
 * Ligne (à partir de 0) où se trouve le code relié. Si du code a été ajouté ou retiré au-dessus, c'est la ligne de
 * même texte la plus proche de l'ancienne position ; si ce texte n'existe plus, l'ancienne position.
 */
internal fun findLine(lines: List<String>, link: TaskLink): Int {
    val expected = (link.line - 1).coerceIn(0, (lines.size - 1).coerceAtLeast(0))
    if (link.text.isEmpty()) return expected
    return lines.indices.filter { lines[it].trim().take(MAX_LINE_TEXT) == link.text }.minByOrNull { abs(it - expected) } ?: expected
}

/** Inverse de [portablePath]. */
internal fun localPath(path: String, home: String): String =
    if (path.startsWith("~/")) home.replace('\\', '/').trimEnd('/') + path.substring(1) else path

private const val MAX_LINE_TEXT = 200
private const val HIGHLIGHT_MS = 2000
