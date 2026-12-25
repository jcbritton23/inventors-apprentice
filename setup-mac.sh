#!/bin/bash
# Sets up the free test copy of Inventor's Apprentice on a Mac, then starts it.
# Everything goes in one folder: ~/InventorsApprentice. To remove it, delete that folder.
# Running this again updates the mod and keeps your test worlds.
set -eu

HERE="$(cd "$(dirname "$0")" && pwd)"
DEST="${INVENTORS_HOME:-$HOME/InventorsApprentice}"
JAVA_BUILD="25.0.5.1_2"
JAVA_URL="https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2"

stop() { echo; echo "STOPPED: $1"; exit 1; }

[ "$(uname -s)" = "Darwin" ] || stop "This script is only for Macs."
[ -f "$HERE/mod/build.gradle" ] && [ -f "$HERE/rules.json" ] || stop "Some files are missing. Download the zip again."
[ "$HERE" != "$DEST" ] || stop "Run the copy in your Downloads folder, not this one."
if [ -e "$DEST" ] && [ ! -f "$DEST/.inventors-apprentice" ]; then
  stop "There is already a folder at $DEST that this script didn't make. Rename it, then try again."
fi

# Apple chip or Intel?
if [ "$(sysctl -n hw.optional.arm64 2>/dev/null || echo 0)" = "1" ]; then
  CHIP="aarch64"; SUM="248353ea41be39d5d2c1c67c7ce0ae4d1668966aacd0c5308464bc1be42f677b"
else
  CHIP="x64"; SUM="b4b96fb7b9babd1b4faab1238e1835d0d7dd77b0690d220643c749a9ac00db36"
fi

if [ ! -d "$DEST/tools/jdk" ]; then
  FREE_MB="$(df -m "$HOME" | awk 'NR==2 {print $4}')"
  [ "$FREE_MB" -ge 3000 ] || stop "This needs about 3 GB free while it sets up. This Mac has $FREE_MB MB."
fi

mkdir -p "$DEST/tools" "$DEST/mod"
touch "$DEST/.inventors-apprentice"

echo "1 of 3  Copying the mod"
rm -rf "$DEST/mod/src" "$DEST/mod/gradle"
cp -RX "$HERE/mod/." "$DEST/mod/"
cp -X "$HERE/rules.json" "$DEST/rules.json"

if [ ! -d "$DEST/tools/jdk" ]; then
  echo "2 of 3  Downloading Java (about 130 MB)"
  FILE="OpenJDK25U-jdk_${CHIP}_mac_hotspot_${JAVA_BUILD}.tar.gz"
  curl -fL --progress-bar --retry 3 -o "$DEST/tools/java.tgz" "$JAVA_URL/$FILE" || stop "The Java download failed. Check the internet and try again."
  echo "$SUM  $DEST/tools/java.tgz" | shasum -a 256 -c - >/dev/null || { rm -f "$DEST/tools/java.tgz"; stop "The Java download was damaged. Try again."; }
  rm -rf "$DEST/tools/unpack"; mkdir "$DEST/tools/unpack"
  tar -xzf "$DEST/tools/java.tgz" -C "$DEST/tools/unpack"
  mv "$DEST"/tools/unpack/jdk-* "$DEST/tools/jdk"
  rm -rf "$DEST/tools/unpack" "$DEST/tools/java.tgz"
else
  echo "2 of 3  Java is already here"
fi

cat > "$DEST/Play.command" <<'PLAY'
#!/bin/bash
# Gets the newest version if there is one, then opens the free test copy. Worlds are kept in mod/run.
HOME_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$HOME_DIR/mod" || exit 1
WEB="${INVENTORS_WEB:-https://github.com/jcbritton23/inventors-apprentice}"
if [ -z "${INVENTORS_UPDATED:-}" ]; then
  export INVENTORS_UPDATED=1
  OLD="$(sed -n 's/^version=//p' gradle.properties)"
  NEW="$(curl -fsSL --max-time 8 "$WEB/raw/main/mod/gradle.properties" 2>/dev/null | sed -n 's/^version=//p')"
  if echo "$NEW" | grep -qE '^[0-9]+\.[0-9]+\.[0-9]+$' && [ "$NEW" != "$OLD" ]; then
    echo "Getting version $NEW (you have $OLD). Your worlds are kept."
    NEWDIR="$(mktemp -d)"
    if curl -fsSL --max-time 180 -o "$NEWDIR/new.tgz" "$WEB/archive/refs/heads/main.tar.gz" && tar -xzf "$NEWDIR/new.tgz" -C "$NEWDIR" && [ -f "$NEWDIR/inventors-apprentice-main/setup-mac.sh" ]; then
      INVENTORS_HOME="$HOME_DIR" exec bash "$NEWDIR/inventors-apprentice-main/setup-mac.sh"
    fi
    echo "That didn't work, so here's the version you have."
  fi
fi
export JAVA_HOME="$PWD/../tools/jdk/Contents/Home" GRADLE_USER_HOME="$PWD/../tools/gradle"
exec sh ./gradlew runClient --console=plain
PLAY
chmod +x "$DEST/Play.command"

echo "3 of 3  Starting Minecraft."
echo "        The first time, it downloads about 1 GB. That usually takes 5 to 15 minutes, and"
echo "        nothing new may show up here for a while. That's normal: it isn't stuck."
echo "        Leave this window open while you play."
echo "        Next time, double-click Play in the InventorsApprentice folder in your home folder."
exec "$DEST/Play.command"
