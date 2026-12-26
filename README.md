# Tsili

Plugin de gestion de tâches pour les IDE JetBrains (IntelliJ IDEA, WebStorm, PhpStorm…).

Tsili ajoute une tool window **« Tsili »** dans la barre latérale droite pour noter ses tâches sans quitter l'IDE.
Les tâches sont **groupées par IDE de création** et **enregistrées localement dans un fichier commun à toutes
les IDE JetBrains** (dossier de configuration JetBrains, par exemple `~/.config/JetBrains/tsili/tasks.json`
sous Linux) : une tâche ajoutée dans une IDE apparaît aussitôt dans les autres. Aucun compte ni serveur.

```
WebStorm (1/2)
  [x] Gestion des utilisateurs
  [ ] Configuration
IntelliJ IDEA (0/1)
  [ ] Définition de l'API
```

## Démarrage rapide

1. Télécharger `tsili-x.y.z.zip` depuis la [dernière release](../../releases/latest), sans le décompresser.
2. Dans chaque IDE JetBrains (2026.2 ou plus récente) : **Paramètres › Plugins › ⚙ › Install Plugin from Disk…**,
   puis choisir le fichier.
3. Ouvrir la tool window **Tsili** et ajouter des tâches.
4. Optionnel : **Paramètres › Outils › Tsili** pour placer le fichier dans un autre dossier
   (par exemple un dossier synchronisé, pour partager la liste entre plusieurs machines).

### Mises à jour automatiques

Pour que l'IDE propose les nouvelles versions, ajouter cette adresse une seule fois dans
**Paramètres › Plugins › ⚙ › Manage Plugin Repositories…** (le dépôt GitHub doit être public) :

```
https://github.com/meindonsa/tsili/releases/latest/download/updatePlugins.xml
```

## Développement

| Commande | Effet |
|---|---|
| `./gradlew runIde` | Lance une IDE de test avec le plugin chargé. |
| `./gradlew test` | Lance les tests unitaires. |
| `./gradlew buildPlugin` | Produit le `.zip` installable dans `build/distributions/`. |
| `./gradlew verifyPlugin` | Vérifie la compatibilité avec les versions d'IDE ciblées. |

Kotlin, Gradle et IntelliJ Platform Gradle Plugin 2.x.

## Publier une version

1. Noter les changements dans [CHANGELOG.md](CHANGELOG.md), sous `## Unreleased`.
2. Mettre le nouveau numéro dans `gradle.properties` (`version=1.1.0`), puis lancer `./gradlew patchChangelog` :
   les notes passent dans une section `1.1.0` datée.
3. Committer, puis pousser le tag correspondant :

   ```bash
   git tag v1.1.0 && git push origin master v1.1.0
   ```

GitHub Actions lance les tests, construit le plugin et publie la release avec le `.zip` et les notes de version.
La publication s'arrête si le tag ne correspond pas à la version ou si le changelog n'a pas de section pour elle.
Une version avec un suffixe (`1.1.0-beta.1`) est publiée en préversion.

## Documentation

La documentation complète (stockage, accès simultanés, format des données, architecture)
est dans [PLUGIN.md](PLUGIN.md).

## Licence

Copyright 2026 meindonsa. Tsili est distribué sous licence [Apache 2.0](LICENSE).
