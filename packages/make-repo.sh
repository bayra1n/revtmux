#!/usr/bin/env bash
# Turn a directory of .deb files into a flat apt repository that can be served from a GitHub release.
# Usage: make-repo.sh <directory with debs> <arch> <output directory> [signing key id]
set -euo pipefail

debs="$1"; arch="$2"; out="$3"; key="${4:-}"
mkdir -p "$out"
for deb in "$debs"/*_"$arch".deb "$debs"/*_all.deb; do
	[ -e "$deb" ] || continue
	name="$(basename "$deb")"
	case "$name" in *-static_*) continue ;; esac
	# GitHub replaces other characters in the names of release files.
	cp "$deb" "$out/$(sed 's/[^A-Za-z0-9._+-]/./g' <<< "$name")"
done

cd "$out"
dpkg-scanpackages . /dev/null 2> /dev/null | sed 's|^Filename: \./|Filename: |' > Packages
# Only the newest version of a package is listed. Drop the others.
for deb in *.deb; do
	grep -qxF "Filename: $deb" Packages || rm "$deb"
done
gzip -9nkf Packages
{
	echo "Origin: revtmux"
	echo "Label: revtmux"
	echo "Suite: stable"
	echo "Architectures: $arch"
	echo "Date: $(LC_ALL=C date -u '+%a, %d %b %Y %H:%M:%S UTC')"
	echo "SHA256:"
	for file in Packages Packages.gz; do
		echo " $(sha256sum "$file" | cut -d' ' -f1) $(stat -c %s "$file") $file"
	done
} > Release
if [ -n "$key" ]; then
	gpg --batch --yes --local-user "$key" --clearsign --output InRelease Release
fi
echo "$(grep -c '^Package:' Packages) packages for $arch in $out"
