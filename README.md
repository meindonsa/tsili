# Tsili

**Votre liste de tâches dans l'IDE, partagée entre toutes vos IDE JetBrains.**

Tsili est un plugin gratuit pour IntelliJ IDEA, WebStorm, PhpStorm, PyCharm et les autres IDE JetBrains. Il ajoute un
panneau où noter ce que vous avez à faire, sans quitter votre code.

- **Une seule liste** : une tâche ajoutée dans WebStorm apparaît dans IntelliJ IDEA en 2 secondes environ.
- **Reliée à votre travail** : chaque tâche connaît son projet et peut mener à une ligne de code.
- **Chez vous** : les tâches restent dans un fichier sur votre ordinateur. Aucun compte, aucun serveur.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/panneau-dark.png">
  <img src="docs/images/panneau-light.png" alt="Panneau Tsili : tâches groupées par IDE, avec leur projet et leur lien vers le code" width="340">
</picture>

**Sommaire** : [Installation](#installation) · [Mises à jour automatiques](#mises-à-jour-automatiques) ·
[Utilisation](#utilisation) · [Où sont mes tâches ?](#où-sont-mes-tâches-) ·
[Questions fréquentes](#questions-fréquentes)

## Installation

Il faut une IDE JetBrains **2026.2 ou plus récente**.

1. Télécharger `tsili-x.y.z.zip` depuis la [dernière version](https://github.com/meindonsa/tsili/releases/latest),
   **sans le décompresser**.
2. Dans l'IDE, ouvrir **Paramètres › Plugins**, cliquer sur **⚙**, puis sur **Install Plugin from Disk…** et choisir
   le fichier.
3. Redémarrer l'IDE si elle le demande.
4. Ouvrir le panneau **Tsili**, dans la barre latérale droite.

Répéter ces étapes dans chaque IDE où vous voulez voir vos tâches. Il n'y a rien d'autre à configurer.

## Mises à jour automatiques

Tsili n'est pas sur la Marketplace JetBrains. Pour que l'IDE vous propose les nouvelles versions, donnez-lui l'adresse
de Tsili, **une seule fois par IDE** :

1. Ouvrir **Paramètres › Plugins**, cliquer sur **⚙**, puis sur **Manage Plugin Repositories…**
2. Cliquer sur **+**, coller cette adresse et valider :

   ```
   https://github.com/meindonsa/tsili/releases/latest/download/updatePlugins.xml
   ```

L'IDE propose ensuite les nouvelles versions comme pour les autres plugins. Pour vérifier tout de suite :
**Paramètres › Plugins › ⚙ › Check for Plugin Updates**.

Gardez la même version de Tsili dans toutes vos IDE. Les nouveautés de chaque version sont dans le
[journal des modifications](CHANGELOG.md).

## Utilisation

### Gérer ses tâches

| Pour… | Il faut… |
|---|---|
| Ajouter une tâche | Écrire dans le champ en haut du panneau, puis appuyer sur **Entrée** ou cliquer sur **Ajouter**. |
| Terminer une tâche | Cocher sa case. La décocher rouvre la tâche. |
| Modifier une tâche | Double-cliquer sur son titre, ou appuyer sur **F2** quand sa case est sélectionnée. **Entrée** valide, **Échap** annule. |
| Supprimer une tâche | Cliquer sur la corbeille. Le lien **Annuler** la rétablit pendant 10 secondes. |
| Voir les autres actions | Faire un clic droit sur la tâche. |

Les tâches sont groupées selon l'IDE où elles ont été créées, celle que vous utilisez en premier. Le compteur à côté du
nom indique les tâches terminées et le total : `(1/2)`.

### Retrouver le bon projet

Une nouvelle tâche est rattachée au projet ouvert, dont le nom s'affiche sous le titre. Le bouton **Ce projet
uniquement** de la barre d'outils n'affiche que les tâches de ce projet ; le choix est retenu pour chaque projet.

Le clic droit sur une tâche permet de la **rattacher à ce projet** ou de la **détacher du projet**.

### Relier une tâche au code

1. Dans l'éditeur, faire un clic droit sur la ligne concernée, puis choisir **Ajouter une tâche Tsili ici…**
2. Donner un titre à la tâche. Si du texte était sélectionné, il est déjà proposé.

Un lien comme `OrderService.java:12` s'affiche sous le titre. Un clic ouvre le fichier et met la ligne en surbrillance
pendant 2 secondes. Si du code a été ajouté ou retiré au-dessus, Tsili retrouve la ligne grâce à son texte.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/lien-dark.png">
  <img src="docs/images/lien-light.png" alt="Ligne de code mise en surbrillance après un clic sur le lien de la tâche" width="900">
</picture>

Pour une tâche qui existe déjà, placer le curseur sur la ligne, puis faire un clic droit sur la tâche et choisir
**Relier à…**. Le même menu permet de retirer le lien.

### Barre d'outils

| Bouton | Effet |
|---|---|
| Rafraîchir | Relit la liste tout de suite. |
| Ce projet uniquement | N'affiche que les tâches du projet ouvert. |
| Masquer les tâches terminées | Les cache sans les supprimer, dans cette IDE seulement. |
| Effacer les tâches terminées | Les supprime toutes, dans tous les groupes, ou seulement celles du projet ouvert si **Ce projet uniquement** est actif. Peut être annulé pendant 10 secondes. |
| Paramètres | Permet de choisir le dossier où sont enregistrées les tâches. |

## Où sont mes tâches ?

Dans un seul fichier, `tasks.json`, commun à toutes vos IDE JetBrains :

| Système | Emplacement |
|---|---|
| Linux | `~/.config/JetBrains/tsili/tasks.json` |
| macOS | `~/Library/Application Support/JetBrains/tsili/tasks.json` |
| Windows | `%APPDATA%\JetBrains\tsili\tasks.json` |

Sous Linux, si `XDG_CONFIG_HOME` est défini, il remplace `~/.config`.

L'emplacement utilisé est affiché dans **Paramètres › Outils › Tsili**. Pour **sauvegarder** vos tâches, il suffit de
copier ce fichier.

### Changer de dossier, ou partager la liste entre plusieurs machines

Dans **Paramètres › Outils › Tsili**, choisir un autre **Dossier**, par exemple un dossier synchronisé (Dropbox,
Syncthing, Nextcloud…).

- Le choix s'applique à toutes vos IDE sur cette machine.
- Si le dossier ne contient pas encore de liste, la vôtre y est copiée. S'il en contient déjà une, c'est elle qui est
  utilisée.
- Laisser le champ vide pour revenir à l'emplacement par défaut.

## Questions fréquentes

**Mes tâches sont-elles envoyées sur Internet ?**
Non. Tsili lit et écrit seulement des fichiers sur votre ordinateur. Elles n'en sortent que si vous choisissez vous-même
un dossier synchronisé. Seule la capture d'écran de la page du plugin (**Paramètres › Plugins**) est chargée depuis
GitHub, par l'IDE.

**Puis-je utiliser plusieurs IDE en même temps ?**
Oui. Deux IDE ne peuvent pas écraser leurs modifications, même faites au même moment.

**Une de mes IDE n'affiche pas la même liste.**
Vérifiez que toutes vos IDE ont la même version de Tsili et le même fichier dans **Paramètres › Outils › Tsili**. Une IDE
installée avec Flatpak garde sa propre liste si elle n'a pas le droit d'écrire dans votre dossier personnel.

**J'ai déplacé ou renommé un projet, et ses tâches ont disparu du filtre.**
Un projet est reconnu par son dossier. Désactivez **Ce projet uniquement** pour retrouver ses tâches, puis rattachez-les
par le clic droit.

**Tsili indique que le projet, le fichier ou la ligne n'existe plus.**
Le code relié à la tâche a été supprimé, déplacé, renommé ou modifié. Si c'est la ligne, le fichier s'ouvre à son ancienne
position. Pour refaire le lien, placez le curseur au bon endroit, puis choisissez **Relier à…** dans le menu de la
tâche.

**Tsili indique que le fichier des tâches est illisible.**
Le fichier a sans doute été modifié à la main. Tsili n'y touche pas, pour ne rien perdre : corrigez-le, ou renommez-le
pour repartir d'une liste vide.

**Il y a une « copie en conflit » dans mon dossier synchronisé.**
Deux machines ont modifié la liste pendant que la synchronisation était coupée. Tsili utilise uniquement `tasks.json` :
gardez la version que vous voulez sous ce nom.

**Que deviennent mes tâches si je désinstalle Tsili ?**
Le fichier reste en place. Supprimez le dossier `tsili` si vous n'en voulez plus.

## Aide et contributions

- Un problème ou une idée : [ouvrir un ticket](https://github.com/meindonsa/tsili/issues).
- Contribuer au code ou créer votre propre version : [DEVELOPER.md](DEVELOPER.md).

## Licence

Copyright 2026 meindonsa. Tsili est distribué sous licence [Apache 2.0](LICENSE).
