# Tsili — Plugin de gestion de tâches pour IDE JetBrains

Tsili est un plugin pour les IDE JetBrains (IntelliJ IDEA, WebStorm, PhpStorm…) qui permet à un développeur de noter les tâches qu'il doit faire, directement depuis son IDE.

Les tâches sont **regroupées selon l'IDE dans lequel elles ont été créées**. Elles sont **enregistrées localement, dans un fichier commun à toutes les IDE JetBrains** de l'utilisateur : une tâche ajoutée dans WebStorm apparaît aussitôt dans IntelliJ IDEA. Aucun compte, aucun serveur, rien à configurer.

```
WebStorm (1/2)
  [x] Gestion des utilisateurs
  [ ] Configuration
IntelliJ IDEA (0/1)
  [ ] Définition de l'API
```

---

## Fonctionnalités

| Fonctionnalité | Description |
|---|---|
| Ajouter une tâche | Saisir le texte dans le champ en haut du panneau, puis cliquer sur **Ajouter** ou appuyer sur **Entrée**. |
| Regroupement par IDE | Chaque tâche est rattachée à l'IDE dans lequel elle a été créée, et la liste est groupée par IDE. |
| Rattachement au projet | Une nouvelle tâche est rattachée au projet ouvert. Son nom s'affiche sous le titre. |
| Ce projet uniquement | Bouton de la barre d'outils : n'affiche que les tâches du projet ouvert. Le choix est propre à chaque projet. |
| Relier au code | Clic droit dans l'éditeur, **Ajouter une tâche Tsili ici…** : la tâche est reliée à la ligne courante. Le texte sélectionné est proposé comme titre. |
| Revenir au code | Cliquer sur le lien sous le titre, par exemple `Main.kt:42`. La ligne est mise en surbrillance pendant 2 secondes. |
| Menu d'une tâche | Clic droit : modifier, rattacher à ce projet, détacher du projet, ouvrir le code, relier à la ligne courante, retirer le lien, supprimer. |
| Terminer une tâche | Cocher la case de la tâche. Décocher la rouvre. |
| Modifier une tâche | Double-cliquer sur le titre, ou F2 sur la case. **Entrée** valide, **Échap** annule. |
| Supprimer une tâche | Cliquer sur la corbeille à droite de la tâche. Le lien **Annuler** la rétablit pendant 10 secondes. |
| Masquer les tâches terminées | Bouton de la barre d'outils. Le choix est propre à chaque IDE. |
| Effacer les tâches terminées | Bouton de la barre d'outils : les supprime toutes, dans tous les groupes (celles du projet ouvert si « Ce projet uniquement » est actif). Peut aussi être annulé. |
| Mise à jour automatique | Une modification faite dans une autre IDE apparaît en 2 secondes environ. |
| Rafraîchir | Bouton ⟳ de la barre d'outils : relit le fichier tout de suite. |
| Paramètres | Bouton ⚙ de la barre d'outils, ou **Paramètres › Outils › Tsili** : emplacement du fichier. |

---

## Interface

Tsili s'affiche dans une **tool window nommée « Tsili »**, placée dans la **barre latérale droite** de l'IDE. Elle est disponible dans tous les projets.

De haut en bas, le panneau contient :

1. **La barre d'outils** : Rafraîchir, Ce projet uniquement, Masquer les tâches terminées, Effacer les tâches terminées et Paramètres.
2. **Le champ de saisie** (« Nouvelle tâche… ») et le bouton **Ajouter**.
3. **La liste des tâches**, groupée par IDE :
   - chaque groupe a un titre en gras avec le nom de l'IDE et un compteur `terminées/total` ;
   - **l'IDE en cours d'utilisation apparaît toujours en premier**, et les autres suivent par ordre alphabétique ;
   - dans un groupe, les tâches à faire viennent en premier, puis les tâches terminées (en grisé), chacune par ordre de création.
4. **Une ligne d'annulation**, visible 10 secondes après une suppression.
5. **Une ligne d'erreur**, en rouge, visible seulement en cas de problème (fichier illisible, dossier non accessible en écriture…).

Si aucune tâche n'existe, le panneau affiche « Aucune tâche pour le moment. », ou « Aucune tâche pour ce projet. » quand le filtre est actif.

---

## Stockage

### Emplacement du fichier

Par défaut, les tâches sont enregistrées dans le **dossier de configuration JetBrains**, le dossier parent où chaque IDE range déjà ses propres réglages :

| Système | Fichier des tâches |
|---|---|
| Linux | `~/.config/JetBrains/tsili/tasks.json` (ou `$XDG_CONFIG_HOME/JetBrains/tsili/tasks.json`) |
| macOS | `~/Library/Application Support/JetBrains/tsili/tasks.json` |
| Windows | `%APPDATA%\JetBrains\tsili\tasks.json` |

Ce dossier est commun à **toutes les IDE JetBrains et à toutes leurs versions**, quel que soit leur dossier d'installation (Toolbox, `/opt`, `~/jetbrains`…). Il est propre à l'utilisateur, accessible en écriture, et n'est pas touché par les mises à jour.

**Flatpak** : une IDE installée via Flatpak a son propre dossier de configuration (`~/.var/app/<id>/config`). Tsili l'ignore et utilise le fichier commun, si le Flatpak est autorisé à écrire dans le dossier personnel (c'est le cas d'IntelliJ IDEA). Sinon, la liste reste propre à cette IDE.

> Le dossier d'installation des IDE n'est volontairement pas utilisé : une IDE ne peut pas savoir où sont installées les autres, ce dossier est souvent en lecture seule (`/opt`, `/Applications`, `Program Files`), et les mises à jour y créent et suppriment des dossiers.

### Choisir un autre dossier

Dans **Paramètres › Outils › Tsili**, le champ **Dossier** permet de choisir un autre emplacement, par exemple un dossier synchronisé (Dropbox, Syncthing, Nextcloud…) pour partager la liste entre plusieurs machines. Laisser le champ vide pour revenir à l'emplacement par défaut.

- Le choix est enregistré dans `tsili/settings.json`, à l'emplacement par défaut : **il s'applique à toutes les IDE**, qui basculent automatiquement sur le nouveau fichier.
- Si le nouveau dossier ne contient pas encore de fichier `tasks.json`, la liste actuelle y est copiée. S'il en contient déjà un, c'est celui-là qui est utilisé.
- Le chemin doit être absolu ; `~` désigne le dossier personnel.

### Lien vers le code

Le lien garde le fichier, le numéro et le texte de la ligne. À l'ouverture, Tsili cherche la ligne de même texte la plus proche de l'ancienne position : le lien reste donc juste si du code a été ajouté ou retiré au-dessus. Si la ligne elle-même a été modifiée, il ouvre l'ancien numéro. Le numéro affiché reste celui de la création du lien.

Seuls les fichiers présents sur le disque peuvent être reliés (pas le contenu d'une bibliothèque, par exemple). Si le fichier a été déplacé ou supprimé, un message l'indique.

### Plusieurs IDE ouvertes en même temps

- **Chaque modification** (ajout, cochage, suppression) se fait sous **verrou exclusif** (fichier `tasks.json.lock`) : relire le fichier, appliquer le changement, réécrire. Deux IDE qui modifient la liste au même moment ne peuvent donc pas s'écraser.
- **L'écriture est atomique** : le nouveau contenu est écrit dans un fichier temporaire, puis renommé en `tasks.json`. Une IDE qui lit le fichier voit toujours une version complète, et une coupure en pleine écriture ne peut pas corrompre la liste.
- **Surveillance** : toutes les 2 secondes, chaque IDE vérifie si le fichier (ou l'emplacement choisi) a changé, et recharge la liste si besoin.
- **Cochage immédiat** : la case change à l'écran avant l'écriture. Si l'écriture échoue, elle revient à son état précédent et l'erreur s'affiche.
- Les opérations sur le fichier ne bloquent jamais l'interface : elles s'exécutent en arrière-plan, une par une.

### Fichier illisible

Si `tasks.json` n'est pas un JSON valide (modifié à la main, par exemple), Tsili affiche une erreur avec le chemin du fichier et **ne le modifie pas**, pour ne rien perdre. Il suffit de le corriger ou de le supprimer.

### Limites connues

- Un projet déplacé ou renommé sur le disque n'est plus reconnu : ses tâches restent dans la liste complète, et le clic droit permet de les rattacher de nouveau.
- Tsili 1.0 efface le projet et le lien des tâches quand il modifie la liste. Installer la 1.1 ou plus récente dans toutes les IDE.
- Avec un dossier synchronisé, deux machines qui modifient la liste pendant que la synchronisation est coupée peuvent créer un conflit, géré par l'outil de synchronisation (souvent un fichier « copie en conflit »).

---

## Format des données

`tasks.json` :

```json
{
  "version": 1,
  "updatedAt": 1797802328364,
  "tasks": [
    {
      "id": "6f1c2a0e-8b7d-4c1e-9a55-2f0d3b9e7c41",
      "title": "Gestion des utilisateurs",
      "done": true,
      "ide": "WebStorm",
      "createdAt": "2026-12-20T21:30:00Z",
      "updatedAt": "2026-12-20T21:45:12Z",
      "project": { "name": "webshop", "path": "~/code/webshop" },
      "link": { "file": "~/code/webshop/src/users.ts", "line": 42, "text": "export class UserService {" }
    }
  ]
}
```

| Champ | Type | Description |
|---|---|---|
| `version` | nombre | Version du format du document (actuellement `1`). |
| `updatedAt` | nombre | Horodatage de la dernière écriture, en millisecondes. |
| `tasks[].id` | chaîne | Identifiant unique (UUID) généré par le plugin. |
| `tasks[].title` | chaîne | Texte de la tâche. |
| `tasks[].done` | booléen | `true` si la tâche est terminée. |
| `tasks[].ide` | chaîne | Nom de l'IDE où la tâche a été créée, par exemple `WebStorm` ou `IntelliJ IDEA`. |
| `tasks[].createdAt` | chaîne | Date de création (ISO 8601, UTC). |
| `tasks[].updatedAt` | chaîne | Date de dernière modification (ISO 8601, UTC). |
| `tasks[].project` | objet | Projet de la tâche ; absent pour une tâche générale. `name` est affiché, `path` (dossier, `~` = dossier personnel) sert à reconnaître le projet. |
| `tasks[].link` | objet | Ligne de code reliée ; absent sans lien. `file` : chemin du fichier ; `line` : numéro, à partir de 1 ; `text` : contenu de la ligne, sans les espaces autour (200 caractères au plus). |

Les champs inconnus (ajoutés par une version plus récente de Tsili, par exemple) sont conservés à chaque écriture.

`settings.json` (seulement si un autre dossier a été choisi) :

```json
{ "directory": "/home/moi/Dropbox/tsili" }
```

---

## Architecture du code

```
src/main/kotlin/com/meindonsa/tsili/
├── model/Task.kt                    # Task, TaskProject, TaskLink et TaskDocument (format JSON)
├── storage/TaskFileStore.kt         # Lecture, modification sous verrou, écriture atomique du fichier
├── storage/TsiliLocation.kt         # Emplacement par défaut (dossier de configuration JetBrains) et dossier choisi
├── service/TsiliTaskService.kt      # État partagé, surveillance du fichier, file d'opérations
├── service/ProjectTasks.kt          # Projet ouvert et tâches qui lui sont rattachées
├── service/CodeLinks.kt             # Création et ouverture des liens vers le code
├── settings/TsiliConfigurable.kt    # Page Paramètres › Outils › Tsili (emplacement)
├── ui/TsiliToolWindowFactory.kt     # Enregistrement de la tool window
├── ui/TsiliPanel.kt                 # Interface : saisie, liste, annulation, erreurs
├── ui/AddTaskHereAction.kt          # Action du menu de l'éditeur
├── ui/TaskRow.kt                    # Ligne d'une tâche et modification du titre
└── ui/TaskGroups.kt                 # Regroupement, tri et masquage des tâches
src/main/resources/META-INF/plugin.xml
src/test/kotlin/com/meindonsa/tsili/
```

- **Compatibilité** : le plugin ne dépend que de `com.intellij.modules.platform`, il fonctionne donc dans toutes les IDE JetBrains.
- **Langage** : Kotlin. Build avec Gradle et l'IntelliJ Platform Gradle Plugin 2.x.

---

## Développement

| Commande | Effet |
|---|---|
| `./gradlew runIde` | Lance une IDE de test avec le plugin chargé. |
| `./gradlew test` | Lance les tests unitaires (dont un test d'écriture simultanée par deux processus). |
| `./gradlew buildPlugin` | Produit le `.zip` installable dans `build/distributions/`. |
| `./gradlew verifyPlugin` | Vérifie la compatibilité avec les versions d'IDE ciblées. |

Installation manuelle : **Paramètres › Plugins › ⚙ › Install Plugin from Disk…**, puis choisir le `.zip`.

---

## Pistes d'évolution

- Filtre : n'afficher que l'IDE courante.
- Bouton pour ouvrir le dossier du fichier des tâches.
