#!/bin/sh
# All Clear server: installs or updates itself, then starts. Run it with: sh start.sh
cd "$(dirname "$0")" || exit 1
NEO=@NEOFORGE@
JAVA=${JAVA:-java}

"$JAVA" -version 2>&1 | grep -q 'version "21' || { echo "Java 21 is needed (https://adoptium.net). Set JAVA to its path if it isn't the default."; exit 1; }
mkdir -p mods
[ -f server.properties ] || cp defaults/server.properties server.properties
[ -f user_jvm_args.txt ] || cp defaults/user_jvm_args.txt user_jvm_args.txt

ARGS="libraries/net/neoforged/neoforge/$NEO/unix_args.txt"
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) ARGS="libraries/net/neoforged/neoforge/$NEO/win_args.txt";; esac
if [ ! -f "$ARGS" ]; then
    echo "Installing NeoForge $NEO..."
    curl -fL -o neoforge-installer.jar "https://maven.neoforged.net/releases/net/neoforged/neoforge/$NEO/neoforge-$NEO-installer.jar" || exit 1
    "$JAVA" -jar neoforge-installer.jar --installServer . || exit 1
    rm -f neoforge-installer.jar
fi

echo "Checking the mods..."
"$JAVA" -jar packwiz-installer-bootstrap.jar -g -s server pack/pack.toml || { echo "Some mods are missing. If the list above names files to download by hand, see README.txt."; exit 1; }

if ! grep -qi '^eula=true' eula.txt 2>/dev/null; then
    [ -f eula.txt ] || echo "eula=false" > eula.txt
    echo "Read https://aka.ms/MinecraftEULA. If you agree, set eula=true in eula.txt and start again."
    exit 1
fi
exec "$JAVA" @user_jvm_args.txt "@$ARGS" nogui
