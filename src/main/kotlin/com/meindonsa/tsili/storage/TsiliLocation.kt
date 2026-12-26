package com.meindonsa.tsili.storage

import com.google.gson.Gson
import com.google.gson.JsonObject
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Emplacement du fichier des tâches.
 *
 * Par défaut : `<dossier de configuration JetBrains>/tsili/tasks.json`, un dossier commun à toutes
 * les IDE JetBrains de l'utilisateur, quelle que soit leur version ou leur dossier d'installation :
 * - Linux : `~/.config/JetBrains` (ou `$XDG_CONFIG_HOME/JetBrains`)
 * - macOS : `~/Library/Application Support/JetBrains`
 * - Windows : `%APPDATA%\JetBrains`
 *
 * Un autre dossier peut être choisi (par exemple un dossier synchronisé). Ce choix est enregistré
 * dans `tsili/settings.json`, au même endroit commun, pour que toutes les IDE le suivent.
 */
object TsiliLocation {

    const val TASKS_FILE_NAME = "tasks.json"

    val defaultDirectory: Path by lazy {
        jetbrainsConfigRoot(System.getProperty("os.name"), System.getenv(), System.getProperty("user.home")).resolve("tsili")
    }

    private val settingsFile: Path get() = defaultDirectory.resolve("settings.json")
    private val gson = Gson()

    /** Fichier des tâches à utiliser, selon le réglage commun. */
    fun tasksFile(): Path = (customDirectory()?.let { resolveDirectory(it) } ?: defaultDirectory).resolve(TASKS_FILE_NAME)

    /** Dossier choisi par l'utilisateur, ou `null` pour l'emplacement par défaut. */
    fun customDirectory(): String? = try {
        gson.fromJson(Files.readString(settingsFile), JsonObject::class.java)
            ?.get("directory")?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.ifEmpty { null }
    } catch (_: Exception) {
        null
    }

    /** Enregistre le dossier choisi (`null` : revenir à l'emplacement par défaut). */
    fun setCustomDirectory(directory: String?) {
        Files.createDirectories(defaultDirectory)
        val json = JsonObject().apply { directory?.trim()?.ifEmpty { null }?.let { addProperty("directory", it) } }
        val temp = Files.createTempFile(defaultDirectory, "settings.json.", ".tmp")
        try {
            Files.writeString(temp, gson.toJson(json))
            Files.move(temp, settingsFile, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    /** Chemin absolu d'un dossier saisi par l'utilisateur (`~` = dossier personnel), ou `null` s'il n'est pas absolu. */
    fun resolveDirectory(input: String): Path? {
        val home = System.getProperty("user.home")
        val text = input.trim()
        val expanded = when {
            text == "~" -> home
            text.startsWith("~/") || text.startsWith("~\\") -> home + text.substring(1)
            else -> text
        }
        return try {
            Path.of(expanded).takeIf { it.isAbsolute }?.normalize()
        } catch (_: Exception) {
            null
        }
    }

    /** Dossier où les IDE JetBrains rangent leur configuration par défaut. */
    internal fun jetbrainsConfigRoot(osName: String, env: Map<String, String>, home: String): Path {
        val os = osName.lowercase()
        return when {
            os.startsWith("windows") ->
                Path.of(env["APPDATA"]?.takeIf { it.isNotBlank() } ?: Path.of(home, "AppData", "Roaming").toString(), "JetBrains")
            os.startsWith("mac") -> Path.of(home, "Library", "Application Support", "JetBrains")
            else -> Path.of(env["XDG_CONFIG_HOME"]?.takeIf { it.isNotBlank() } ?: Path.of(home, ".config").toString(), "JetBrains")
        }
    }
}
