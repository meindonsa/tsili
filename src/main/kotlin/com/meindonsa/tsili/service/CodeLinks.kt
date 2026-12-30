package com.meindonsa.tsili.service

import com.intellij.codeInsight.hint.HintManager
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
import com.meindonsa.tsili.model.TaskProject
import java.io.File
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

/** Ouvre le code relié à une tâche, ou prévient si le projet, le fichier ou la ligne n'existe plus. */
internal fun openLink(project: Project, link: TaskLink, taskProject: TaskProject?) {
    val application = ApplicationManager.getApplication()
    // La recherche sur le disque ne doit pas bloquer l'interface
    application.executeOnPooledThread {
        val home = System.getProperty("user.home")
        val file = LocalFileSystem.getInstance().refreshAndFindFileByPath(localPath(link.file, home))
            ?.takeIf { !it.isDirectory }
        if (file == null) {
            val message = missingFileMessage(link, taskProject) { File(localPath(it, home)).isDirectory }
            application.invokeLater({ Messages.showWarningDialog(project, message, "Tsili") }, project.disposed)
            return@executeOnPooledThread
        }
        // Sans texte lisible (fichier binaire ou trop gros), rien ne permet de dire que la ligne a disparu
        val lines = runReadActionBlocking { FileDocumentManager.getInstance().getDocument(file)?.charsSequence?.lines() }
        val found = if (lines == null) 0 else findLine(lines, link)
        val line = found ?: (link.line - 1).coerceIn(0, lines.orEmpty().lastIndex.coerceAtLeast(0))
        application.invokeLater({
            if (!file.isValid) return@invokeLater
            val target = OpenFileDescriptor(project, file, line, 0)
            val editor = FileEditorManager.getInstance(project).openTextEditor(target, true)
            when {
                editor == null -> target.navigate(true)
                found != null -> highlightLine(editor, line)
                else -> editor.scrollingModel.runActionOnScrollingFinished {
                    HintManager.getInstance().showErrorHint(editor, missingLineMessage(link))
                }
            }
        }, project.disposed)
    }
}

/**
 * Message à afficher quand le fichier relié est introuvable. Le projet n'est mis en cause que si son dossier a disparu
 * et que le fichier s'y trouvait. [isDirectory] reçoit un chemin tel qu'il est enregistré dans la tâche.
 */
internal fun missingFileMessage(link: TaskLink, project: TaskProject?, isDirectory: (String) -> Boolean): String =
    if (project != null && project.path.isNotBlank() && link.file.startsWith("${project.path}/") && !isDirectory(project.path)) {
        "Le projet « ${project.name.ifBlank { project.path.substringAfterLast('/') }} » n'existe plus.\n" +
            "Son dossier a été supprimé, déplacé ou renommé : ${project.path}"
    } else {
        "Le fichier « ${link.file.substringAfterLast('/')} » n'existe plus.\n" +
            "Il a été supprimé, déplacé ou renommé : ${link.file}"
    }

/** Une ligne modifiée ne peut pas être distinguée d'une ligne supprimée : son texte est le seul repère. */
internal fun missingLineMessage(link: TaskLink): String =
    "La ligne reliée à cette tâche (ligne ${link.line}) n'existe plus : elle a été supprimée ou modifiée."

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
 * même texte la plus proche de l'ancienne position ; `null` si ce texte n'existe plus. Une ligne vide au moment de
 * la création du lien n'est reconnue que par sa position.
 */
internal fun findLine(lines: List<String>, link: TaskLink): Int? {
    val expected = link.line - 1
    if (link.text.isEmpty()) return expected.takeIf { it in lines.indices }
    return lines.indices.filter { lines[it].trim().take(MAX_LINE_TEXT) == link.text }.minByOrNull { abs(it - expected) }
}

/** Inverse de [portablePath]. */
internal fun localPath(path: String, home: String): String =
    if (path.startsWith("~/")) home.replace('\\', '/').trimEnd('/') + path.substring(1) else path

private const val MAX_LINE_TEXT = 200
private const val HIGHLIGHT_MS = 2000
