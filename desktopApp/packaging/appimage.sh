#!/usr/bin/env bash
#
# Wraps the app image jpackage produced into an AppImage, the one Linux format
# Gradle cannot make itself.
#
# Usage: desktopApp/packaging/appimage.sh <app-image-dir> <out.AppImage> [appimagetool]
#
# With APPIMAGE_UPDATE_INFO set (such as
# "gh-releases-zsync|owner|repo|latest|BitChord-*-x86_64.AppImage.zsync"), the AppImage carries it
# for AppImageUpdate and the matching <out.AppImage>.zsync is written next to it. That needs
# zsyncmake on the PATH.
set -euo pipefail

APP_DIR_SRC=${1:?usage: appimage.sh <app-image-dir> <out.AppImage> [appimagetool]}
OUT=${2:?usage: appimage.sh <app-image-dir> <out.AppImage> [appimagetool]}
TOOL=${3:-appimagetool}

[ -x "$APP_DIR_SRC/bin/BitChord" ] || { echo "no launcher in $APP_DIR_SRC" >&2; exit 1; }

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
STAGE=$(mktemp -d)
trap 'rm -rf "$STAGE"' EXIT
APPDIR="$STAGE/BitChord.AppDir"

mkdir -p "$APPDIR/usr"
cp -a "$APP_DIR_SRC/." "$APPDIR/usr/"

# The mount point differs every run, so nothing may be hard-coded.
cat > "$APPDIR/AppRun" <<'APPRUN'
#!/bin/sh
HERE="$(dirname "$(readlink -f "$0")")"
exec "$HERE/usr/bin/BitChord" "$@"
APPRUN
chmod +x "$APPDIR/AppRun"

cat > "$APPDIR/bitchord.desktop" <<'DESKTOP'
[Desktop Entry]
Type=Application
Name=BitChord
GenericName=Music Player
Comment=Aesthetic YouTube Music client
Exec=BitChord
Icon=bitchord
Categories=AudioVideo;Audio;Player;
Terminal=false
StartupWMClass=com-music-bitchord-desktop-MainKt
DESKTOP

# appimagetool reads the icon by the desktop entry; the desktop reads .DirIcon.
cp "$ROOT/desktopApp/packaging/icons/AppIcon.png" "$APPDIR/bitchord.png"
cp "$ROOT/desktopApp/packaging/icons/AppIcon.png" "$APPDIR/.DirIcon"

mkdir -p "$(dirname "$OUT")"
OUT="$(cd "$(dirname "$OUT")" && pwd)/$(basename "$OUT")"
UPDATE_ARGS=()
if [ -n "${APPIMAGE_UPDATE_INFO:-}" ]; then
  command -v zsyncmake >/dev/null || { echo "APPIMAGE_UPDATE_INFO needs zsyncmake" >&2; exit 1; }
  UPDATE_ARGS=(-u "$APPIMAGE_UPDATE_INFO")
  rm -f "$OUT.zsync"
fi
# APPIMAGE_EXTRACT_AND_RUN rather than the flag of the same name: it is read by the AppImage
# runtime, so it covers a CI runner with no FUSE, and a natively built appimagetool — which has
# no such flag and would refuse to start — simply ignores it.
# Run from the output's folder: zsyncmake writes the .zsync into the current one.
(cd "$(dirname "$OUT")" && ARCH=x86_64 APPIMAGE_EXTRACT_AND_RUN=1 "$TOOL" ${UPDATE_ARGS[@]+"${UPDATE_ARGS[@]}"} "$APPDIR" "$OUT")
echo "appimage: $OUT"
if [ -n "${APPIMAGE_UPDATE_INFO:-}" ]; then
  [ -s "$OUT.zsync" ] || { echo "no $OUT.zsync was written" >&2; exit 1; }
  echo "zsync: $OUT.zsync"
fi
