package com.meindonsa.tsili.ui

import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

/** Icônes du plugin. Les variantes `_dark` sont choisies automatiquement avec un thème sombre. */
object TsiliIcons {
    @JvmField
    val Delete: Icon = IconLoader.getIcon("/icons/delete.svg", TsiliIcons::class.java)

    /** Corbeille rouge, affichée au survol du bouton Supprimer. */
    @JvmField
    val DeleteHover: Icon = IconLoader.getIcon("/icons/delete_hover.svg", TsiliIcons::class.java)
}
