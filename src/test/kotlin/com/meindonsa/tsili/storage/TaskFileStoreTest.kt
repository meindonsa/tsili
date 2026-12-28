package com.meindonsa.tsili.storage

import com.google.gson.JsonParser
import com.meindonsa.tsili.model.Task
import com.meindonsa.tsili.model.TaskLink
import com.meindonsa.tsili.model.TaskProject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class TaskFileStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun store() = TaskFileStore(temp.root.toPath().resolve("tsili").resolve("tasks.json"))

    private fun task(id: String) = Task(id, "Tâche $id", false, "WebStorm", "c", "u")

    @Test
    fun `fichier absent - liste vide`() {
        assertTrue(store().load().taskList.isEmpty())
    }

    @Test
    fun `update crée le dossier et le fichier, sans laisser de fichier temporaire`() {
        val store = store()
        store.update { it + task("1") }
        store.update { it + task("2") }

        assertEquals(listOf("1", "2"), store.load().taskList.map { it.id })
        val leftovers = Files.list(store.file.parent).use { files -> files.map { it.fileName.toString() }.toList() }
        assertEquals(setOf("tasks.json", "tasks.json.lock"), leftovers.toSet())
    }

    @Test
    fun `le stamp change à chaque écriture`() {
        val store = store()
        store.update { it + task("1") }
        val before = store.stamp()
        store.update { it + task("2") }
        assertNotEquals(before, store.stamp())
    }

    @Test
    fun `fichier illisible - erreur et fichier conservé`() {
        val store = store()
        Files.createDirectories(store.file.parent)
        Files.writeString(store.file, "{ pas du json")

        try {
            store.update { it + task("1") }
            fail("TaskStoreException attendue")
        } catch (e: TaskStoreException) {
            assertTrue(e.message!!.contains("illisible"))
        }
        assertEquals("{ pas du json", Files.readString(store.file))
    }

    /** Deux processus (comme deux IDE ouvertes) ajoutent des tâches en même temps : aucune ne doit être perdue. */
    @Test
    fun `deux processus écrivent en même temps sans rien perdre`() {
        val file = temp.root.toPath().resolve("shared").resolve("tasks.json")
        val perProcess = 40
        val javaBin = ProcessHandle.current().info().command().orElse("java")
        // Classpath minimal (celui de la plateforme IntelliJ est trop long pour une ligne de commande)
        // : classes du plugin et du test, Kotlin et Gson suffisent.
        val classpath = listOf(TaskFileStore::class.java, ConcurrentWriter::class.java, com.google.gson.Gson::class.java, Unit::class.java)
            .map { classpathEntry(it) }
            .distinct()
            .joinToString(java.io.File.pathSeparator)

        val processes = listOf("A", "B").map { name ->
            ProcessBuilder(javaBin, "-cp", classpath, ConcurrentWriter::class.java.name, file.toString(), name, perProcess.toString())
                .redirectErrorStream(true)
                .start()
        }
        processes.forEach { process ->
            assertTrue("processus trop long", process.waitFor(60, TimeUnit.SECONDS))
            assertEquals(process.inputStream.bufferedReader().readText(), 0, process.exitValue())
        }

        val ids = TaskFileStore(file).load().taskList.map { it.id }
        assertEquals(2 * perProcess, ids.size)
        assertEquals(ids.size, ids.toSet().size)
    }

    /** Dossier ou jar qui contient [type], retrouvé à partir de l'URL de son fichier .class. */
    private fun classpathEntry(type: Class<*>): String {
        val resource = type.name.replace('.', '/') + ".class"
        val url = type.classLoader.getResource(resource) ?: error("$resource introuvable")
        return when (url.protocol) {
            "jar" -> Path.of(java.net.URI(url.path.substringBefore("!/"))).toString()
            else -> Path.of(url.toURI()).toString().removeSuffix(resource.replace('/', java.io.File.separatorChar))
        }
    }

    @Test
    fun `dossier de configuration JetBrains selon le système`() {
        val home = "/home/u"
        assertEquals(Path.of("/home/u/.config/JetBrains"), TsiliLocation.jetbrainsConfigRoot("Linux", emptyMap(), home))
        assertEquals(
            Path.of("/xdg/JetBrains"),
            TsiliLocation.jetbrainsConfigRoot("Linux", mapOf("XDG_CONFIG_HOME" to "/xdg"), home),
        )
        assertEquals(
            Path.of("/home/u/Library/Application Support/JetBrains"),
            TsiliLocation.jetbrainsConfigRoot("Mac OS X", emptyMap(), home),
        )
        assertEquals(
            Path.of("C:\\Users\\u\\AppData\\Roaming", "JetBrains"),
            TsiliLocation.jetbrainsConfigRoot("Windows 11", mapOf("APPDATA" to "C:\\Users\\u\\AppData\\Roaming"), home),
        )
    }

    @Test
    fun `IDE Flatpak - dossier commun seulement si elle y a accès`() {
        val home = "/home/u"
        val sandbox = "/home/u/.var/app/com.jetbrains.IDE/config"
        val env = mapOf("XDG_CONFIG_HOME" to sandbox)
        fun root(filesystems: String, env: Map<String, String>) =
            TsiliLocation.jetbrainsConfigRoot("Linux", env, home, "[Context]\nshared=network;ipc;\n$filesystems\n")

        assertEquals(Path.of("/home/u/.config/JetBrains"), root("filesystems=home;", env))
        assertEquals(Path.of("/home/u/.config/JetBrains"), root("filesystems=xdg-download;host:rw;", env))
        assertEquals(Path.of("/xdg/JetBrains"), root("filesystems=home;", env + ("HOST_XDG_CONFIG_HOME" to "/xdg")))
        assertEquals(Path.of(sandbox, "JetBrains"), root("filesystems=home:ro;xdg-download;", env))
        assertEquals(Path.of(sandbox, "JetBrains"), root("sockets=x11;", env))
    }

    @Test
    fun `importFrom reprend une seule fois les tâches absentes`() {
        val store = store()
        store.update { listOf(task("1"), task("2")) }
        val other = TaskFileStore(temp.root.toPath().resolve("flatpak").resolve("tasks.json"))
        other.update { listOf(task("2"), task("3")) }

        store.importFrom(other)
        assertEquals(listOf("1", "2", "3"), store.load().taskList.map { it.id })
        assertTrue(Files.exists(other.file.resolveSibling("tasks.json.imported")))

        store.update { list -> list.filterNot { it.id == "3" } }
        store.importFrom(other)
        assertEquals(listOf("1", "2"), store.load().taskList.map { it.id })
    }

    @Test
    fun `les champs d'une version plus récente sont conservés`() {
        val store = store()
        Files.createDirectories(store.file.parent)
        Files.writeString(
            store.file,
            """{"version": 2, "projects": ["api"], "tasks": [
                {"id": "1", "title": "Un", "project": {"name": "api", "path": "~/api"}, "link": {"file": "~/api/A.kt", "line": 3}, "reminder": {"day": 5}, "note": null}, {"id": "2", "title": "Deux", "line": 12}
            ]}""",
        )

        store.update { list -> list.map { if (it.id == "1") it.copy(done = true) else it } + task("3") }

        val json = JsonParser.parseString(Files.readString(store.file)).asJsonObject
        assertEquals(2, json.get("version").asInt)
        assertEquals("api", json.getAsJsonArray("projects").single().asString)
        val (one, two, three) = json.getAsJsonArray("tasks").map { it.asJsonObject }
        assertTrue(one.get("done").asBoolean)
        assertEquals(5, one.getAsJsonObject("reminder").get("day").asInt)
        assertEquals(TaskLink("~/api/A.kt", 3), store.load().taskList.first().link)
        assertEquals("~/api", one.getAsJsonObject("project").get("path").asString)
        assertEquals(TaskProject("api", "~/api"), store.load().taskList.first().project)
        assertEquals(12, two.get("line").asInt)
        assertEquals(setOf("id", "title", "done", "ide", "createdAt", "updatedAt"), three.keySet())
    }
}

/** Point d'entrée lancé dans un processus séparé par le test de concurrence. */
object ConcurrentWriter {
    @JvmStatic
    fun main(args: Array<String>) {
        val store = TaskFileStore(Path.of(args[0]))
        repeat(args[2].toInt()) { i ->
            store.update { it + Task("${args[1]}-$i", "t", false, args[1], "c", "u") }
        }
    }
}
