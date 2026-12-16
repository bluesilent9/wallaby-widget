#!/usr/bin/env bash
set -euo pipefail
base="$(cd "$(dirname "$0")" && pwd)"
out="${1:-$base/../release-artifacts/Wallaby-Widget-Kubuntu.zip}"
mkdir -p "$(dirname "$out")"
out="$(realpath -m "$out")"
scratch="$(mktemp -d -p /tmp codex-reserve-package.XXXXXX)"
trap 'rm -rf -- "$scratch"' EXIT
export COPYFILE_DISABLE=1
# Explicit file sets keep test files and cached readings out of both packages.
(cd "$base/desktop" && zip -X -qr "$scratch/Codex-Reserve.plasmoid" metadata.json contents -x '*/__pycache__/*' '*.pyc')
(cd "$base/label" && zip -X -qr "$scratch/Wallaby-Computer-Label.plasmoid" metadata.json contents)
(cd "$base/lockscreen" && zip -X -qr "$scratch/Codex-Reserve-Lockscreen.zip" metadata.json contents)
install -m 0755 "$base/install.sh" "$scratch/install.sh"
install -m 0755 "$base/desktop/contents/code/codex-reserve.py" "$scratch/codex-reserve.py"
cp "$base"/systemd/codex-reserve.{service,timer} "$scratch/"
cp "$base/KUBUNTU.md" "$scratch/README.md"
cp "$base/../LICENSE" "$scratch/LICENSE"
(
    cd "$scratch"
    zip -X -q bundle.zip Wallaby-Computer-Label.plasmoid Codex-Reserve.plasmoid Codex-Reserve-Lockscreen.zip install.sh codex-reserve.py \
        codex-reserve.service codex-reserve.timer README.md LICENSE
    unzip -tq bundle.zip
)
install -m 0644 "$scratch/bundle.zip" "$out"
printf '%s\n' "$out"
