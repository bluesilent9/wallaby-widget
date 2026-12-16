#!/usr/bin/env bash
# Isolated offscreen KScreenLocker test; never locks the actual session.
set -euo pipefail
package="$(cd "$(dirname "$0")/../lockscreen" && pwd)"
tmp="$(mktemp -d -p /tmp codex-reserve-locker.XXXXXX)"
trap 'rm -rf -- "$tmp"' EXIT
export XDG_CONFIG_HOME="$tmp/config" XDG_DATA_HOME="$tmp/data" XDG_CACHE_HOME="$tmp/cache" XDG_RUNTIME_DIR="$tmp/runtime"
export QT_QPA_PLATFORM=offscreen QT_QUICK_BACKEND=software QT_LOGGING_RULES='*.debug=false'
mkdir -p "$XDG_CONFIG_HOME" "$XDG_DATA_HOME" "$XDG_CACHE_HOME/codex-reserve" "$XDG_RUNTIME_DIR"
chmod 700 "$XDG_RUNTIME_DIR"
unset DISPLAY WAYLAND_DISPLAY DBUS_SESSION_BUS_ADDRESS
id=au.calder.codexreserve.lockscreen
test_photo="$tmp/photo.svg"
printf '<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100"><rect width="100" height="100" fill="navy"/></svg>' > "$test_photo"
feed="$XDG_CACHE_HOME/codex-reserve/display.svg"
printf '<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100"><rect width="100" height="100" fill="green"/></svg>' > "$feed"
cp -a "$package" "$tmp/plugin"
sed -i '/root.displayed = index/a\                    console.info("RESERVE_RING_READY", root.generation); grabToImage(r => r.saveToFile("'"$tmp"'/ring-" + root.generation + ".png"))' "$tmp/plugin/contents/ui/RingCache.qml"
sed -i '/source: mediaProxy.modelImage/a\        onStatusChanged: if (status === Image.Ready) console.info("RESERVE_PHOTO_READY", source)' "$tmp/plugin/contents/ui/LocalPhoto.qml"
# Load the stock KCM entry point in an offscreen copy as well; use a separate visual item.
sed -i '/objectName: "codexReserveLockWallpaper"/a\    Loader { width: 560; height: 380; visible: false; source: "config.qml"; onLoaded: { item.placeRing(280, 140); if (item.cfg_PositionX > 0.4 \&\& item.cfg_PositionX < 0.6) console.info("RESERVE_PLACEMENT_READY") } }' "$tmp/plugin/contents/ui/main.qml"
sed -i '/objectName: "codexReserveLabelledRing"/a\            onDisplayedChanged: if (displayed >= 0 \&\& ringTitle.visible \&\& ringTitle.text === "Codex" \&\& y >= ringTitle.height + 1) console.info("RESERVE_LABEL_ABOVE_RING")' "$tmp/plugin/contents/ui/main.qml"
kpackagetool6 --type Plasma/Wallpaper --install "$tmp/plugin"
printf '[General]\nhostname=wallaby-test.local\nsubtitle=Second line test\n' > "$XDG_CONFIG_HOME/wallaby-widget-label.ini"
sed -i '/id: deviceLabel/a\        onVisibleChanged: if (visible && subtitle === "Second line test") console.info("WALLABY_SHARED_LABEL_READY"); Component.onCompleted: if (visible && subtitle === "Second line test") console.info("WALLABY_SHARED_LABEL_READY")' "$tmp/plugin/contents/ui/main.qml"
# Install again so the instrumentation is copied into the isolated data directory.
kpackagetool6 --type Plasma/Wallpaper --upgrade "$tmp/plugin" || cp "$tmp/plugin/contents/ui/main.qml" "$XDG_DATA_HOME/plasma/wallpapers/$id/contents/ui/main.qml"
kwriteconfig6 --file kscreenlockerrc --group Greeter --key WallpaperPlugin "$id"
kwriteconfig6 --file kscreenlockerrc --group Greeter --group Wallpaper --group "$id" --group General --key Image "file://$test_photo"
(
   sleep 4
   printf '<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100"><rect width="100" height="100" fill="red"/></svg>' > "$feed.next"
   mv "$feed.next" "$feed"
) &
greeter=${KSCREENLOCKER_GREETER:-/usr/lib/x86_64-linux-gnu/libexec/kscreenlocker_greet}
code=0
timeout 14s dbus-run-session -- "$greeter" --testing --immediateLock > "$tmp/run.log" 2>&1 || code=$?
cat "$tmp/run.log"
test "$code" -eq 124
test "$(grep -c RESERVE_RING_READY "$tmp/run.log")" -ge 2
grep -q WALLABY_SHARED_LABEL_READY "$tmp/run.log"
grep -q RESERVE_PHOTO_READY "$tmp/run.log"
grep -q RESERVE_PLACEMENT_READY "$tmp/run.log"
grep -q RESERVE_LABEL_ABOVE_RING "$tmp/run.log"
test -s "$tmp/ring-1.png"; test -s "$tmp/ring-2.png"
test "$(sha256sum "$tmp/ring-1.png" | cut -d' ' -f1)" != "$(sha256sum "$tmp/ring-2.png" | cut -d' ' -f1)"
echo "KDE greeter loaded the custom wallpaper and picked up an atomic cache image replacement."
