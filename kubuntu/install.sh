#!/usr/bin/env bash
# Install the Plasma 6 packages for the current user. No sudo needed.
set -euo pipefail
cd "$(dirname "$0")"
background=0
while (($#)); do
    case $1 in
        --enable-background) background=1 ;;
        --help) printf 'Usage: ./install.sh [--enable-background]\n'; exit 0 ;;
        *) printf 'Unknown option: %s\n' "$1" >&2; exit 2 ;;
    esac
    shift
done
command -v kpackagetool6 >/dev/null
packages=(Codex-Reserve.plasmoid Codex-Reserve-Lockscreen.zip Wallaby-Computer-Label.plasmoid)
for f in "${packages[@]}" codex-reserve.py codex-reserve.service codex-reserve.timer; do
    [[ -f $f ]] || { echo "Missing bundled file: $f" >&2; exit 1; }
done
data_home="${XDG_DATA_HOME:-$HOME/.local/share}"
config_home="${XDG_CONFIG_HOME:-$HOME/.config}"
desktop_id=vip.calder.codexreserve
locker_id=au.calder.codexreserve.lockscreen
install_package() {
    local type=$1 group=$2 id=$3 file=$4
    if [[ -d "$data_home/plasma/$group/$id" ]]; then
        kpackagetool6 --type "$type" --upgrade "$file"
    else
        kpackagetool6 --type "$type" --install "$file"
    fi
}
install -D -m 0755 codex-reserve.py "$HOME/.local/libexec/codex-reserve.py"
install_package Plasma/Applet plasmoids "$desktop_id" "${packages[0]}"
install_package Plasma/Wallpaper wallpapers "$locker_id" "${packages[1]}"
install_package Plasma/Applet plasmoids vip.calder.wallabywidget.devicelabel "${packages[2]}"
command -v kwriteconfig6 >/dev/null
local_name="$(hostname)"
[[ "$local_name" =~ ^[A-Za-z0-9][A-Za-z0-9.-]*$ ]] || { echo "Invalid local hostname" >&2; exit 1; }
if [[ $local_name != *.* ]]; then local_name="$local_name.local"; fi
mkdir -p "$config_home"
kwriteconfig6 --file "$config_home/wallaby-widget-label.ini" --group General --key hostname "$local_name"

# Copy a pre-existing static lock-screen photo to the *new* wallpaper only.
# Never change the selected wallpaper type, unlocking, or the desktop photo.
if command -v kreadconfig6 >/dev/null && command -v kwriteconfig6 >/dev/null; then
    current="$(kreadconfig6 --file kscreenlockerrc --group Greeter --key WallpaperPlugin --default org.kde.image)"
    if [[ $current == org.kde.image ]]; then
        groups=(--file kscreenlockerrc --group Greeter --group Wallpaper)
        old="$(kreadconfig6 "${groups[@]}" --group "$current" --group General --key Image)"
        new="$(kreadconfig6 "${groups[@]}" --group "$locker_id" --group General --key Image)"
        if [[ -z $new && -n $old && ( $old == file:* || $old == /* || $old =~ ^[A-Za-z0-9._-]+$ ) ]]; then
            kwriteconfig6 "${groups[@]}" --group "$locker_id" --group General --key Image "$old"
        fi
    fi
fi
if ((background)); then
    for unit in codex-reserve.service codex-reserve.timer; do
        install -D -m 0644 "$unit" "$config_home/systemd/user/$unit"
    done
    systemctl --user daemon-reload
    systemctl --user enable --now codex-reserve.timer
else
    # Update previously opted-in units, but don't opt in automatically.
    if [[ -f "$config_home/systemd/user/codex-reserve.timer" ]]; then
        for unit in codex-reserve.service codex-reserve.timer; do
            install -D -m 0644 "$unit" "$config_home/systemd/user/$unit"
        done
        systemctl --user daemon-reload
    fi
fi
printf '%s\n' 'Add Codex Reserve and Computer Label using Plasma’s Add Widgets menu.' \
    'Optional: in Screen Locking → Appearance, select Wallaby Widget (photo + ring + label), drag the preview, and Apply.'
