<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# Tsili Changelog

## Unreleased

### Ajouté

### Modifié

### Corrigé

### Supprimé

## 1.5.0 - 2026-12-30

### Ajouté

- Un message précise si le projet, le fichier ou la ligne relié à une tâche n'existe plus.
- La page du plugin, dans Paramètres › Plugins, montre une capture du panneau et mène au guide d'utilisation.

### Corrigé

- Une autre ligne n'est plus mise en surbrillance quand la ligne reliée a disparu.

## 1.4.0 - 2026-12-28

### Ajouté

- La ligne reliée à une tâche est mise en surbrillance pendant 2 secondes quand on ouvre son lien.

## 1.3.0 - 2026-12-28

### Ajouté

- Relier une tâche à une ligne de code : clic droit dans l'éditeur, « Ajouter une tâche Tsili ici… ».
- Un clic sur le lien affiché sous le titre ouvre le fichier à la bonne ligne, même si le code a bougé.
- Menu du clic droit sur une tâche : ouvrir le code, relier à la ligne courante, retirer le lien.

## 1.2.0 - 2026-12-28

### Ajouté

- Une nouvelle tâche est rattachée au projet ouvert, dont le nom s'affiche sous le titre.
- Bouton « Ce projet uniquement » dans la barre d'outils pour n'afficher que les tâches du projet ouvert.
- Menu du clic droit sur une tâche : modifier, rattacher à ce projet, détacher du projet, supprimer.

### Modifié

- « Effacer les tâches terminées » se limite au projet ouvert quand le filtre est actif.

## 1.1.0 - 2026-12-26

### Ajouté

- Modifier une tâche : double-clic sur son titre (ou F2 sur la case). Entrée valide, Échap annule.
- Annuler une suppression pendant 10 secondes.
- Masquer les tâches terminées, ou les effacer toutes d'un coup, depuis la barre d'outils.

### Modifié

- Les titres longs s'affichent en entier, sur plusieurs lignes.
- Une tâche se coche avec sa case, et non plus en cliquant sur son titre.
- Les informations ajoutées au fichier par une version plus récente de Tsili, installée dans une autre IDE, sont conservées.

## 1.0.1 - 2026-12-26

### Corrigé

- IDE installées via Flatpak : elles utilisent maintenant le même fichier que les autres IDE, au lieu d'un fichier à part. Les tâches déjà créées dans ce fichier à part sont reprises automatiquement.

## 1.0.0 - 2026-12-24

Première version de Tsili, la liste de tâches partagée entre toutes vos IDE JetBrains.

### Ajouté

- Fenêtre « Tsili » dans la barre latérale droite : ajouter, cocher et supprimer des tâches.
- Tâches groupées par IDE de création, avec un compteur par groupe et l'IDE courante en premier.
- Stockage local dans un fichier commun à toutes les IDE JetBrains, sans compte ni serveur.
- Mise à jour automatique quand une autre IDE modifie la liste.
- Choix de l'emplacement du fichier dans *Paramètres › Outils › Tsili*, par exemple un dossier synchronisé.
