#!/usr/bin/env bash
# Make bootstrap-<arch>.zip from a directory made by make-repo.sh.
# Usage: make-bootstrap.sh <termux-packages checkout> <arch> <repo directory> <output directory>
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
. "$here/config.sh"
checkout="$(realpath "$1")"; arch="$2"; repo="$(realpath "$3")"; out="$(realpath "$4")"

# generate-bootstraps.sh expects the layout of Termux's repository.
index="$repo/dists/stable/main/binary-$arch"
mkdir -p "$index"
cp "$repo/Packages" "$index/Packages"
(cd "$out" && "$checkout/scripts/generate-bootstraps.sh" --architectures "$arch" --repository "file://$repo")
rm -r "$repo/dists"

# Nothing in the bootstrap may point at Termux's data directory.
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
unzip -q "$out/bootstrap-$arch.zip" -d "$tmp"
grep -rlaE '/data/data/com\.termux(/|$)' "$tmp" | sed "s|^$tmp/||" > "$out/com.termux-paths-$arch.txt" || true
if grep -E '^(bin|lib|libexec|etc)/' "$out/com.termux-paths-$arch.txt"; then
	echo "The files above contain /data/data/com.termux" >&2
	exit 1
fi
for file in bin/bash bin/apt bin/dpkg bin/login etc/apt/sources.list; do
	[ -e "$tmp/$file" ] || grep -q "←./$file\$" "$tmp/SYMLINKS.txt" || { echo "Missing $file" >&2; exit 1; }
done
grep -raqF "/data/data/$REVTMUX_PACKAGE_NAME/files/usr" "$tmp/bin/bash"
