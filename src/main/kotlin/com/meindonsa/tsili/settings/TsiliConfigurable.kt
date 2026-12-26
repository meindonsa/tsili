package com.meindonsa.tsili.settings

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.DialogPanel
import com.intellij.openapi.util.text.StringUtil
import com.intellij.ui.dsl.builder.COLUMNS_LARGE
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.columns
import com.intellij.ui.dsl.builder.panel
import com.meindonsa.tsili.service.TsiliTaskService
import com.meindonsa.tsili.storage.TsiliLocation

/** Page Paramètres › Outils › Tsili : emplacement du fichier des tâches. */
class TsiliConfigurable : BoundConfigurable("Tsili") {

    private var directory = TsiliLocation.customDirectory().orEmpty()

    override fun createPanel(): DialogPanel = panel {
        group("Emplacement des tâches") {
            row("Dossier :") {
                textFieldWithBrowseButton(
                    FileChooserDescriptorFactory.createSingleFolderDescriptor().withTitle("Dossier des tâches Tsili"),
                )
                    .bindText(::directory)
                    .columns(COLUMNS_LARGE)
                    .validationOnApply {
                        val text = it.text.trim()
                        if (text.isNotEmpty() && TsiliLocation.resolveDirectory(text) == null) {
                            error("Le dossier doit être un chemin absolu.")
                        } else {
                            null
                        }
                    }
                    .comment(
                        "Laisser vide pour l'emplacement par défaut, commun à toutes les IDE JetBrains :<br>" +
                            StringUtil.escapeXmlEntities(TsiliLocation.defaultDirectory.toString()) + "<br>" +
                            "Ce réglage s'applique à toutes les IDE. Un dossier synchronisé (Dropbox, Syncthing…) " +
                            "permet de partager la liste entre plusieurs machines.",
                    )
            }
            row {
                comment("Fichier utilisé : " +
                    StringUtil.escapeXmlEntities(TsiliTaskService.getInstance().tasksFile.toString()))
            }
        }
    }

    override fun apply() {
        super.apply()
        TsiliTaskService.getInstance().changeDirectory(directory.trim().ifEmpty { null })
    }
}
