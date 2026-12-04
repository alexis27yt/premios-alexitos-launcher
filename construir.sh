#!/usr/bin/env bash
# Compila launcher.jar (con Gson adentro) y arranque.jar para Java 21.
# Uso: ./construir.sh   → deja los jars en salida/
set -euo pipefail
cd "$(dirname "$0")"
JAVAC="${JAVAC:-/opt/jdk25/bin/javac}"
JAR="${JAR:-/opt/jdk25/bin/jar}"
GSON_VER=2.13.2
GSON="lib/gson-$GSON_VER.jar"
mkdir -p lib salida
if [ ! -f "$GSON" ]; then
  curl -fsSL -o "$GSON" "https://maven-central.storage-download.googleapis.com/maven2/com/google/code/gson/gson/$GSON_VER/gson-$GSON_VER.jar"
fi
rm -rf build && mkdir -p build/l build/a

# launcher
"$JAVAC" --release 21 -encoding UTF-8 -nowarn -cp "$GSON" -d build/l $(find launcher/src/main/java -name '*.java')
cp -r launcher/src/main/resources/* build/l/
(cd build/l && "$JAR" xf "../../$GSON" com && rm -rf META-INF)
printf 'Main-Class: com.premiosalexitos.lanzador.Lanzador\n' > build/l.mf
"$JAR" cfm salida/launcher.jar build/l.mf -C build/l .

# arranque
"$JAVAC" --release 21 -encoding UTF-8 -d build/a $(find arranque/src/main/java -name '*.java')
printf 'Main-Class: com.premiosalexitos.arranque.Arranque\n' > build/a.mf
"$JAR" cfm salida/arranque.jar build/a.mf -C build/a .
ls -l salida
