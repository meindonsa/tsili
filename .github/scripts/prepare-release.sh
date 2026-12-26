#!/usr/bin/env bash
# Prépare build/release/notes.md et build/release/updatePlugins.xml, après ./gradlew buildPlugin.
# Usage : prepare-release.sh <version> <url du dépôt>
set -euo pipefail

VERSION=$1
REPO_URL=$2
OUT=build/release
ZIP="tsili-$VERSION.zip"

test -f "build/distributions/$ZIP"
mkdir -p "$OUT"

./gradlew getChangelog --project-version="$VERSION" --no-header --no-links --no-empty-sections \
  --output-file="$OUT/notes.md" --console=plain -q

# Version minimale d'IDE, telle qu'elle est inscrite dans le plugin construit
SINCE_BUILD=$(unzip -p "build/distributions/$ZIP" "tsili/lib/tsili-$VERSION.jar" > "$OUT/plugin.jar" \
  && unzip -p "$OUT/plugin.jar" META-INF/plugin.xml | sed -n 's/.*since-build="\([^"]*\)".*/\1/p')
rm -f "$OUT/plugin.jar"
test -n "$SINCE_BUILD"

cat >> "$OUT/notes.md" <<NOTES

### Installation

1. Télécharger \`$ZIP\` ci-dessous, sans le décompresser.
2. Dans l'IDE : **Paramètres › Plugins › ⚙ › Install Plugin from Disk…**, puis choisir le fichier.

Compatible avec les IDE JetBrains de build $SINCE_BUILD et plus récentes.
NOTES

cat > "$OUT/updatePlugins.xml" <<XML
<?xml version="1.0" encoding="UTF-8"?>
<plugins>
    <plugin id="com.meindonsa.tsili" url="$REPO_URL/releases/download/v$VERSION/$ZIP" version="$VERSION">
        <idea-version since-build="$SINCE_BUILD"/>
        <name>Tsili</name>
        <description>Liste de tâches partagée entre toutes les IDE JetBrains.</description>
    </plugin>
</plugins>
XML
