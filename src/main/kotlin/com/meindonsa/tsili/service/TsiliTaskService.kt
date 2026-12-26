package com.meindonsa.tsili.service

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ApplicationNamesInfo
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.util.Disposer
import com.intellij.util.concurrency.AppExecutorUtil
import com.meindonsa.tsili.model.Task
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

    fun add(title: String) {
        val text = title.trim()
        if (text.isEmpty()) return
        val ide = currentIde
        val id = UUID.randomUUID().toString()
        run {
            val now = Instant.now().toString()
            write { list -> list + Task(id, text, false, ide, now, now) }
        }
    }

    fun setDone(task: Task, done: Boolean) {
        // Affichage immédiat, avant l'écriture
        tasks = tasks.map { if (it.id == task.id) it.copy(done = done) else it }
        notifyListeners()
        run(onError = { tasks = tasks.map { if (it.id == task.id) it.copy(done = task.done) else it } }) {
            val now = Instant.now().toString()
            write { list -> list.map { if (it.id == task.id) it.copy(done = done, updatedAt = now) else it } }
        }
    }

    fun delete(task: Task) = run {
        write { list -> list.filterNot { it.id == task.id } }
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

        fun getInstance(): TsiliTaskService = service()
    }
}
