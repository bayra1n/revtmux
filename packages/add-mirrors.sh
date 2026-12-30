#!/usr/bin/env bash
# Let a termux-packages checkout fall back to source mirrors when the site of a package is down.
# A mirror is only used for files with a known checksum, so it can't change what is built.
# Usage: add-mirrors.sh <termux-packages checkout>
set -euo pipefail

python3 - "$1/scripts/build/termux_download.sh" <<'EOF'
import sys
path = sys.argv[1]
text = open(path).read()
old = '''			echo "Failed to download $URL" 1>&2
			return 1
'''
new = '''			echo "Failed to download $URL" 1>&2
			_revtmux_download_from_mirror || return 1
'''
assert text.count(old) == 1, "termux_download.sh has changed"
function = r'''
# Uses URL, CHECKSUM and TMPFILE of termux_download.
_revtmux_download_from_mirror() {
	[[ "$CHECKSUM" =~ ^[0-9a-f]{64}$ ]] || return 1
	local name="${URL##*/}" mirror stem
	stem="${name%%-[0-9]*}"
	for mirror in \
		"https://distfiles.gentoo.org/distfiles/$(printf '%s' "$name" | b2sum | cut -c1-2)/$name" \
		"https://sources.openwrt.org/$name" \
		"https://sources.buildroot.net/$stem/$name" \
		"https://distcache.freebsd.org/ports-distfiles/$name"; do
		echo "Trying mirror $mirror"
		if curl --fail --location --no-progress-meter --connect-timeout 30 --max-time 300 --output "$TMPFILE" "$mirror" &&
			[[ "$(sha256sum "$TMPFILE" | cut -d' ' -f1)" == "$CHECKSUM" ]]; then
			return 0
		fi
	done
	return 1
}
'''
text = text.replace(old, new)
text = text.replace("\ntermux_download() {", function + "\ntermux_download() {", 1)
open(path, "w").write(text)
EOF
