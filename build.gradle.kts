import org.jetbrains.changelog.Changelog
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.changelog")
    id("org.jetbrains.intellij.platform")
}

// Read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html
dependencies {
    testImplementation(libs.junit)

    // IntelliJ Platform Gradle Plugin Dependencies Extension - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html
    intellijPlatform {
        intellijIdea("2026.2.5.1")
        testFramework(TestFrameworkType.Platform)

        // Add plugin dependencies for compilation here, for example:
        // bundledPlugin("com.intellij.java")
    }
}

changelog {
    // Sections proposées par ./gradlew patchChangelog
    groups = listOf("Ajouté", "Modifié", "Corrigé", "Supprimé")
}

intellijPlatform {
    pluginConfiguration {
        // Notes de version affichées dans l'IDE, tirées de CHANGELOG.md
        val changelog = project.changelog
        changeNotes = providers.gradleProperty("version").map { version ->
            with(changelog) {
                renderItem(
                    (getOrNull(version) ?: getUnreleased()).withHeader(false).withLinks(false).withEmptySections(false),
                    Changelog.OutputType.HTML,
                )
            }
        }
    }
}
