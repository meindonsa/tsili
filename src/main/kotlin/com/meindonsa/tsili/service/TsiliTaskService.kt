package com.meindonsa.tsili.service

import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ApplicationNamesInfo
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.util.Disposer
import com.intellij.util.concurrency.AppExecutorUtil
import com.meindonsa.tsili.model.Task
import com.meindonsa.tsili.model.TaskLink
import com.meindonsa.tsili.model.TaskProject
import com.meindonsa.tsili.storage.TaskFileStore
import com.meindonsa.tsili.storage.TaskStoreException
import com.meindonsa.tsili.storage.TsiliLocation
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/**
 * État partagé des tâches pour toute l'IDE, lu et écrit dans le fichier local commun à toutes
 * les IDE JetBrains. Le fichier est surveillé : une modification faite dans une autre IDE
 * apparaît automatiquement.
 */
@Service(Service.Level.APP)
class TsiliTaskService : Disposable {

    sealed interface Status {
        data object Idle : Status
        data class Error(val message: String) : Status
    }

    /** Une seule opération sur le fichier à la fois pour cette IDE. */
    private val executor = AppExecutorUtil.createBoundedApplicationPoolExecutor("Tsili", 1)
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    /** Lus et modifiés uniquement depuis [executor]. */
    private var store = TaskFileStore(TsiliLocation.tasksFile())
    private var lastStamp: TaskFileStore.Stamp? = null

    @Volatile
    var tasks: List<Task> = emptyList()
        private set

    @Volatile
    var status: Status = Status.Idle
        private set

    /** Fichier actuellement utilisé (affiché dans l'interface). */
    @Volatile
    var tasksFile: Path = store.file
        private set

    /** Dernières tâches supprimées, tant que la suppression peut être annulée. */
    @Volatile
    var lastDeleted: List<Task> = emptyList()
        private set

    /** Masquer les tâches terminées : préférence propre à cette IDE. */
    var hideDone: Boolean
        get() = PropertiesComponent.getInstance().getBoolean(HIDE_DONE_KEY)
        set(value) {
            PropertiesComponent.getInstance().setValue(HIDE_DONE_KEY, value)
            notifyListeners()
        }

    private val watcher = AppExecutorUtil.getAppScheduledExecutorService()
        .scheduleWithFixedDelay({ checkForExternalChanges() }, WATCH_DELAY_S, WATCH_DELAY_S, TimeUnit.SECONDS)

    /** Nom de l'IDE courante, ex. « WebStorm » ou « IntelliJ IDEA ». */
    val currentIde: String
        get() = ApplicationNamesInfo.getInstance().fullProductName

    /** Le listener est appelé sur l'EDT ; il est retiré quand [parent] est libéré. */
    fun addListener(parent: Disposable, listener: () -> Unit) {
        listeners += listener
        Disposer.register(parent) { listeners -= listener }
    }

    /** Relit le fichier (et l'emplacement choisi dans les paramètres). */
    fun reload() = run {
        useLocation(TsiliLocation.tasksFile())
        importFlatpakTasks()
        load()
    }

    /** Ajoute une tâche, rattachée à [project] et reliée à [link] s'ils sont fournis. */
    fun add(title: String, project: TaskProject?, link: TaskLink? = null) {
        val text = title.trim()
        if (text.isEmpty()) return
        val ide = currentIde
        val id = UUID.randomUUID().toString()
        run {
            val now = Instant.now().toString()
            write { list -> list + Task(id, text, false, ide, now, now, project, link) }
        }
    }

    fun setDone(task: Task, done: Boolean) = change(task.id, { it.copy(done = done) }, { it.copy(done = task.done) })

    fun rename(task: Task, title: String) {
        val text = title.trim()
        if (text.isEmpty()) return
        change(task.id, { it.copy(title = text) }, { it.copy(title = task.title) })
    }

    /** Rattache la tâche à [project], ou la détache de son projet (`null`). */
    fun setProject(task: Task, project: TaskProject?) =
        change(task.id, { it.copy(project = project) }, { it.copy(project = task.project) })

    /** Relie la tâche à une ligne de code, ou retire son lien (`null`). */
    fun setLink(task: Task, link: TaskLink?) =
        change(task.id, { it.copy(link = link) }, { it.copy(link = task.link) })

    /** Supprime [deleted] ; [undoDelete] peut les rétablir pendant quelques secondes. */
    fun delete(deleted: List<Task>) = run {
        val ids = deleted.mapTo(HashSet()) { it.id }
        var removed = emptyList<Task>()
        write { list ->
            val (gone, kept) = list.partition { it.id in ids }
            removed = gone
            kept
        }
        if (removed.isNotEmpty()) offerUndo(removed)
    }

    fun undoDelete() {
        val restored = lastDeleted.ifEmpty { return }
        lastDeleted = emptyList()
        run(onError = { lastDeleted = restored }) {
            write { list ->
                val known = list.mapTo(HashSet()) { it.id }
                list + restored.filter { it.id !in known }
            }
        }
    }

    private fun offerUndo(removed: List<Task>) {
        lastDeleted = removed
        AppExecutorUtil.getAppScheduledExecutorService().schedule({
            // Une suppression plus récente a son propre délai
            if (lastDeleted === removed) {
                lastDeleted = emptyList()
                notifyListeners()
            }
        }, UNDO_DELAY_S, TimeUnit.SECONDS)
    }

    /** Affiche [apply] tout de suite, puis l'enregistre ; [revert] rétablit l'affichage si l'écriture échoue. */
    private fun change(id: String, apply: (Task) -> Task, revert: (Task) -> Task) {
        tasks = tasks.map { if (it.id == id) apply(it) else it }
        notifyListeners()
        run(onError = { tasks = tasks.map { if (it.id == id) revert(it) else it } }) {
            val now = Instant.now().toString()
            write { list -> list.map { if (it.id == id) apply(it).copy(updatedAt = now) else it } }
        }
    }

    /**
     * Change le dossier des tâches pour toutes les IDE (`null` : emplacement par défaut).
     * Si le nouveau dossier n'a pas encore de fichier, la liste actuelle y est copiée.
     */
    fun changeDirectory(directory: String?) = run {
        val previous = store
        try {
            TsiliLocation.setCustomDirectory(directory)
        } catch (e: Exception) {
            throw TaskStoreException("Impossible d'enregistrer le nouvel emplacement (${e.message ?: e.javaClass.simpleName})", e)
        }
        useLocation(TsiliLocation.tasksFile())
        if (store.file != previous.file && !store.exists() && previous.exists()) {
            val existing = previous.load().taskList
            store.update { existing }
        }
        load()
    }

    /** Reprend les tâches que Tsili 1.0.0 enregistrait à part dans une IDE installée via Flatpak. */
    private fun importFlatpakTasks() {
        val file = TsiliLocation.flatpakTasksFile ?: return
        try {
            store.importFrom(TaskFileStore(file))
        } catch (e: TaskStoreException) {
            thisLogger().warn("Tâches non reprises depuis $file", e)
        }
    }

    private fun useLocation(file: Path) {
        if (file != store.file) {
            store = TaskFileStore(file)
            lastStamp = null
        }
        tasksFile = file
    }

    private fun load() {
        val stamp = store.stamp()
        tasks = store.load().taskList
        lastStamp = stamp
    }

    private fun write(change: (List<Task>) -> List<Task>) {
        tasks = store.update(change).taskList
        lastStamp = store.stamp()
    }

    /** Recharge si une autre IDE a modifié le fichier, ou changé son emplacement. */
    private fun checkForExternalChanges() {
        if (listeners.isEmpty()) return
        executor.execute {
            val file = TsiliLocation.tasksFile()
            if (file == store.file && store.stamp() == lastStamp) return@execute
            try {
                useLocation(file)
                load()
                status = Status.Idle
            } catch (e: TaskStoreException) {
                status = Status.Error(e.message ?: "Erreur inconnue")
            }
            notifyListeners()
        }
    }

    private fun run(onError: () -> Unit = {}, block: () -> Unit) {
        executor.execute {
            status = try {
                block()
                Status.Idle
            } catch (e: TaskStoreException) {
                onError()
                Status.Error(e.message ?: "Erreur inconnue")
            }
            notifyListeners()
        }
    }

    private fun notifyListeners() {
        ApplicationManager.getApplication().invokeLater { listeners.forEach { it() } }
    }

    override fun dispose() {
        watcher.cancel(false)
    }

    companion object {
        private const val WATCH_DELAY_S = 2L
        private const val UNDO_DELAY_S = 10L
        private const val HIDE_DONE_KEY = "com.meindonsa.tsili.hideDone"

        fun getInstance(): TsiliTaskService = service()
    }
}
