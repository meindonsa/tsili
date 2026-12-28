package com.meindonsa.tsili.storage

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.meindonsa.tsili.model.Task
import com.meindonsa.tsili.model.TaskDocument
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes

class TaskStoreException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Fichier JSON des tâches, partagé par toutes les IDE JetBrains de l'utilisateur.
 *
 * - Lecture sans verrou : les écritures sont atomiques (fichier temporaire puis renommage),
 *   un lecteur voit donc toujours l'ancienne ou la nouvelle version complète.
 * - Modification sous verrou exclusif (fichier `<nom>.lock`) : deux IDE ouvertes en même
 *   temps ne peuvent pas s'écraser, chacune relit la dernière version avant d'écrire.
 * - Champs inconnus conservés : une IDE dont le plugin est plus ancien n'efface pas ce qu'une
 *   version plus récente a ajouté.
 *
 * Opérations bloquantes : à utiliser hors EDT, et une seule à la fois par processus
 * (deux verrous du même processus sur le même fichier lèveraient une exception).
 */
class TaskFileStore(val file: Path) {

    private val lockFile: Path = file.resolveSibling("${file.fileName}.lock")

    /** Identité de la version actuelle du fichier, pour détecter une modification faite par une autre IDE. */
    data class Stamp(val modified: Long, val size: Long, val key: Any?)

    fun exists(): Boolean = Files.exists(file)

    fun stamp(): Stamp? = try {
        val attributes = Files.readAttributes(file, BasicFileAttributes::class.java)
        Stamp(attributes.lastModifiedTime().toMillis(), attributes.size(), attributes.fileKey())
    } catch (_: IOException) {
        null
    }

    /** Renvoie le document enregistré, ou un document vide si le fichier n'existe pas encore. */
    fun load(): TaskDocument {
        if (!Files.exists(file)) return TaskDocument()
        val text = try {
            Files.readString(file)
        } catch (e: IOException) {
            throw TaskStoreException("Impossible de lire $file (${e.message ?: e.javaClass.simpleName})", e)
        }
        if (text.isBlank()) return TaskDocument()
        return try {
            gson.fromJson(text, JsonObject::class.java)?.let { parse(it) } ?: TaskDocument()
        } catch (e: JsonParseException) {
            throw TaskStoreException(
                "Le fichier des tâches est illisible : $file. Corrige-le ou supprime-le ; il ne sera pas modifié d'ici là.",
                e,
            )
        }
    }

    /** Lecture → modification → écriture atomique, sous verrou exclusif. Renvoie le document écrit. */
    fun update(change: (List<Task>) -> List<Task>): TaskDocument = try {
        Files.createDirectories(file.parent)
        FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
            channel.lock().use {
                val current = load()
                val next = current.copy(updatedAt = System.currentTimeMillis(), tasks = change(current.taskList))
                write(next)
                next
            }
        }
    } catch (e: IOException) {
        throw TaskStoreException("Impossible d'enregistrer les tâches dans $file (${e.message ?: e.javaClass.simpleName})", e)
    }

    /**
     * Ajoute les tâches de [other] absentes d'ici, puis renomme son fichier en `<nom>.imported`
     * pour ne les reprendre qu'une fois.
     */
    fun importFrom(other: TaskFileStore) {
        if (other.file == file || !other.exists()) return
        val imported = other.load().taskList
        if (imported.isNotEmpty()) {
            update { list ->
                val known = list.mapTo(HashSet()) { it.id }
                list + imported.filter { it.id !in known }
            }
        }
        try {
            Files.move(other.file, other.file.resolveSibling("${other.file.fileName}.imported"), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            throw TaskStoreException("Impossible de renommer ${other.file} (${e.message ?: e.javaClass.simpleName})", e)
        }
    }

    private fun write(document: TaskDocument) {
        val temp = Files.createTempFile(file.parent, "${file.fileName}.", ".tmp")
        try {
            Files.writeString(temp, gson.toJson(toJson(document)))
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    private fun parse(json: JsonObject): TaskDocument {
        val tasks = json.get("tasks")?.takeIf { it.isJsonArray }?.asJsonArray?.filter { it.isJsonObject }?.map {
            gson.fromJson(it, Task::class.java).copy(extra = unknownFields(it.asJsonObject, taskFields))
        }
        return gson.fromJson(json, TaskDocument::class.java).copy(tasks = tasks, extra = unknownFields(json, documentFields))
    }

    private fun toJson(document: TaskDocument): JsonObject {
        val json = gson.toJsonTree(document).asJsonObject
        document.extra.forEach { (name, value) -> json.add(name, value) }
        document.taskList.zip(json.getAsJsonArray("tasks")).forEach { (task, element) ->
            task.extra.forEach { (name, value) -> element.asJsonObject.add(name, value) }
        }
        return json
    }

    private fun unknownFields(json: JsonObject, known: Set<String>) = json.asMap().filterKeys { it !in known }.toMap()

    private companion object {
        val gson: Gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

        val taskFields = setOf("id", "title", "done", "ide", "createdAt", "updatedAt", "project", "link")
        val documentFields = setOf("version", "updatedAt", "tasks")
    }
}
