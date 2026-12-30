#!/usr/bin/env bash
# Build packages for one architecture. Runs inside the termux package-builder container, in a
# checkout made by prepare.sh. Packages that are already built are skipped, so it can be resumed.
# Usage: build.sh <arch> <minutes before stopping> <package>...
# Exits with 75 when it stopped because of the time limit.
set -euo pipefail

arch="$1"; limit="$2"; shift 2
order=()
for package in "$@"; do
	while read -r name _; do
		[[ " ${order[*]-} " == *" $name "* ]] || order+=("$name")
	done < <(./scripts/buildorder.py "packages/$package" packages)
	[[ " ${order[*]-} " == *" $package "* ]] || order+=("$package")
done
echo "${#order[@]} source packages for $arch: ${order[*]}"

n=0
for package in "${order[@]}"; do
	n=$((n + 1))
	if (( SECONDS > limit * 60 )); then
		echo "Time limit reached before $package ($n of ${#order[@]})"
		exit 75
	fi
	started=$SECONDS
	echo "::group::[$n/${#order[@]}] $package"
	./build-package.sh -a "$arch" "$package"
	echo "::endgroup::"
	echo "[$n/${#order[@]}] $package: $((SECONDS - started)) s"
done
