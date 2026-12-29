# Guide du développeur

Ce guide s'adresse à ceux qui veulent contribuer à Tsili ou en faire un fork. Pour installer et utiliser le plugin, voir
le [README](README.md).

**Sommaire** : [Démarrer](#démarrer) · [Architecture](#architecture) · [Stockage](#stockage) ·
[Format des données](#format-des-données) · [Contribuer](#contribuer) · [Publier une version](#publier-une-version) ·
[Faire un fork](#faire-un-fork)

## Démarrer

Il faut un **JDK 25** (la version utilisée par la publication) et Git. Gradle est fourni par le dépôt, et le premier
lancement télécharge IntelliJ IDEA, ce qui peut être long.

```bash
git clone https://github.com/meindonsa/tsili.git
cd tsili
./gradlew test
```

| Commande | Effet |
|---|---|
| `./gradlew runIde` | Lance une IDE de test avec le plugin chargé. |
| `./gradlew test` | Lance les tests unitaires, dont un test d'écriture simultanée par deux processus. |
| `./gradlew buildPlugin` | Produit le `.zip` installable dans `build/distributions/`. |
| `./gradlew verifyPlugin` | Vérifie la compatibilité avec les versions d'IDE ciblées. |

> **Attention** : l'IDE lancée par `runIde` utilise le même fichier que vos autres IDE, donc **vos vraies tâches**. Copier
> `tasks.json` avant de faire des essais.

## Architecture

Tsili est écrit en Kotlin et construit avec Gradle et l'IntelliJ Platform Gradle Plugin 2.x. Il ne dépend que de
`com.intellij.modules.platform` : il fonctionne donc dans toutes les IDE JetBrains.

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

- **Un seul service** : `TsiliTaskService` est commun à tous les projets ouverts dans l'IDE. Les panneaux affichent son
  état et sont prévenus de chaque changement.
- **Tâches lues et écrites en arrière-plan** : ces opérations passent par la file du service, jamais par le fil de
  l'interface.
- **Stockage sans dépendance à l'IDE** : `TaskFileStore` se teste sans lancer la plateforme.

## Stockage

Les emplacements par défaut sont dans le [README](README.md#où-sont-mes-tâches-).

### Choix de l'emplacement

- Le **dossier de configuration JetBrains** est commun à toutes les IDE et à toutes leurs versions, accessible en écriture
  et conservé lors des mises à jour. Sous Linux, `XDG_CONFIG_HOME` est respecté.
- Le **dossier d'installation des IDE** n'est volontairement pas utilisé : une IDE ne sait pas où sont installées les
  autres, ce dossier est souvent en lecture seule, et les mises à jour y créent et suppriment des dossiers.
- **Flatpak** donne à l'IDE son propre dossier de configuration (`~/.var/app/<id>/config`). Tsili l'ignore et utilise le
  fichier commun si le bac à sable y autorise l'écriture ; il importe alors les tâches laissées par la version 1.0.0 dans
  l'ancien dossier.
- Le dossier choisi par l'utilisateur est enregistré dans `settings.json`, toujours à l'emplacement par défaut, pour que
  toutes les IDE le suivent.

### Accès simultanés

- **Chaque modification** se fait sous **verrou exclusif** (fichier `tasks.json.lock`) : relire le fichier, appliquer le changement, réécrire. Deux IDE qui modifient la liste au même moment ne peuvent donc pas s'écraser.
- **L'écriture est atomique** : le nouveau contenu est écrit dans un fichier temporaire, puis renommé en `tasks.json`. Une IDE qui lit le fichier voit toujours une version complète, et une coupure en pleine écriture ne peut pas corrompre la liste.
- **Surveillance** : toutes les 2 secondes, chaque IDE vérifie si le fichier (ou l'emplacement choisi) a changé, et recharge la liste si besoin.
- **Cochage immédiat** : la case change à l'écran avant l'écriture. Si l'écriture échoue, elle revient à son état précédent et l'erreur s'affiche.
- **Fichier illisible** : si `tasks.json` n'est pas un JSON valide, Tsili affiche une erreur et ne le modifie pas.

### Liens vers le code

Un lien garde le fichier, le numéro et le texte de la ligne. À l'ouverture, `findLine` cherche la ligne de même texte la
plus proche de l'ancienne position ; si ce texte n'existe plus, l'ancien numéro est utilisé. Le numéro enregistré n'est
pas mis à jour. Seuls les fichiers présents sur le disque peuvent être reliés, pas le contenu d'une bibliothèque.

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

### Faire évoluer le format

Des IDE qui ont des versions différentes de Tsili partagent le même fichier. Il faut donc :

- ajouter des champs **facultatifs**, sans renommer ni changer le sens de ceux qui existent ;
- déclarer chaque nouveau champ dans `taskFields` (ou `documentFields`) de `TaskFileStore`, sinon il est traité comme
  inconnu ;
- garder le test « les champs d'une version plus récente sont conservés ».

La conservation des champs inconnus date de la 1.1.0 : une IDE restée en 1.0 efface le projet et le lien des tâches dès
qu'elle modifie la liste.

## Contribuer

Pour un changement important, [ouvrir d'abord un ticket](https://github.com/meindonsa/tsili/issues) pour en discuter.

1. Créer une branche à partir de `master`. Ne pas committer directement sur `master`.
2. Faire le changement, avec un test quand c'est possible. L'interface et les commentaires sont en français.
3. Ajouter une ligne dans [CHANGELOG.md](CHANGELOG.md), sous `## Unreleased`, si le changement est visible pour
   l'utilisateur. Mettre à jour le README ou ce guide si besoin.
4. Lancer `./gradlew test buildPlugin`. **GitHub ne lance pas les tests sur les pull requests**, seulement à la
   publication : indiquer le résultat dans la description.
5. Écrire les commits en anglais, au format [Conventional Commits](https://www.conventionalcommits.org/fr/v1.0.0/) :
   `feat(tasks): add a due date`.
6. Ouvrir une pull request vers `master` : ce qui change, pourquoi, et comment c'est vérifié.

Les contributions sont acceptées sous la licence du projet, [Apache 2.0](LICENSE).

**Pistes d'évolution** : un filtre pour n'afficher que l'IDE courante, un bouton pour ouvrir le dossier du fichier des
tâches.

## Publier une version

Réservé aux mainteneurs du dépôt.

1. Sur une branche, mettre le nouveau numéro dans `gradle.properties` (`version=x.y.z`), puis lancer
   `./gradlew patchChangelog` : les notes de `## Unreleased` passent dans une section datée.
2. Ouvrir une pull request et la fusionner avec un commit de fusion.
3. Sur `master` à jour, poser le tag correspondant et le pousser :

   ```bash
   git tag vx.y.z && git push origin vx.y.z
   ```

Le [workflow de publication](.github/workflows/release.yml) lance les tests, construit le plugin et publie la release avec
le `.zip`, les notes de version et `updatePlugins.xml`, le fichier que les IDE consultent pour les mises à jour.

La publication s'arrête si un test échoue, si le tag ne correspond pas à la version ou si le changelog n'a pas de section
pour elle. Une version avec un suffixe (`x.y.z-beta.1`) est publiée en préversion : elle n'est pas proposée comme mise à
jour.

## Faire un fork

Pour distribuer votre propre version à côté de Tsili, sans que les deux se gênent, changer :

| Quoi | Où |
|---|---|
| Identifiant, nom et auteur du plugin | `<id>`, `<name>` et `<vendor>` dans `src/main/resources/META-INF/plugin.xml` |
| Identifiants du panneau, de l'action et de la page de paramètres | Même fichier |
| Identifiant et nom annoncés pour les mises à jour | `updatePlugins.xml` dans `.github/scripts/prepare-release.sh` (l'`id` doit être celui de `plugin.xml`) ; la description est reprise de `plugin.xml` |
| Adresses de la capture et du guide dans la page du plugin | `<description>` de `src/main/resources/META-INF/plugin.xml` |
| Nom du `.zip` | `rootProject.name` dans `settings.gradle.kts`, puis `tsili-` et `tsili/lib/` dans `prepare-release.sh` et `release.yml` |
| Clés des préférences | `com.meindonsa.tsili.…` dans `TsiliTaskService.kt` et `TsiliPanel.kt` |
| Dossier des tâches | `"tsili"` dans `TsiliLocation.kt`, sauf pour partager la liste avec Tsili |
| Adresse des mises à jour et liens | `README.md` et ce guide |

L'adresse de téléchargement dans `updatePlugins.xml` suit automatiquement votre dépôt GitHub. Le dépôt doit être public
pour que les IDE puissent télécharger les mises à jour.

La licence [Apache 2.0](LICENSE) permet de modifier et de redistribuer Tsili, même dans un produit commercial. Il faut
joindre la licence, conserver les mentions de droits d'auteur et signaler les fichiers modifiés. Elle ne donne pas le
droit d'utiliser le nom Tsili comme marque.
