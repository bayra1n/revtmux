#!/usr/bin/env bash
# Check out termux-packages at the pinned commit and adapt it to revtmux.
# Usage: packages/prepare.sh <new directory for the checkout>
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
. "$here/config.sh"
dest="${1:?usage: prepare.sh <directory>}"

git init -q "$dest"
git -C "$dest" fetch -q --depth 1 "$UPSTREAM_REPO" "$UPSTREAM_COMMIT"
git -C "$dest" checkout -q FETCH_HEAD
cd "$dest"

# Run sed on a file and fail if it changed nothing, so that an upstream change can't be missed.
edit() {
	local file="$1"; shift
	local before; before="$(sha256sum < "$file")"
	sed -i -E "$@" "$file"
	if [ "$before" = "$(sha256sum < "$file")" ]; then
		echo "prepare.sh: expected text not found in $file" >&2
		exit 1
	fi
}

# The package name. The Java class names (TERMUX_APP__NAMESPACE) stay com.termux, as in the app.
# TERMUX_REPO_APP__PACKAGE_NAME stays too: it stops the build from downloading com.termux packages.
edit scripts/properties.sh "s/^TERMUX_APP__PACKAGE_NAME=.*/TERMUX_APP__PACKAGE_NAME=\"$REVTMUX_PACKAGE_NAME\"/"
edit scripts/properties.sh "s/^TERMUX_API_APP__PACKAGE_NAME=.*/TERMUX_API_APP__PACKAGE_NAME=\"$REVTMUX_PACKAGE_NAME.api\"/"

# The apt repository. Termux's own repository must never be used: its packages only work in com.termux.
# Without a signing key there is no repository to point at yet.
key="$here/keys/revtmux.gpg"
cat >> packages/apt/build.sh <<EOF

eval "_revtmux_\$(declare -f termux_step_post_make_install)"
termux_step_post_make_install() {
	_revtmux_termux_step_post_make_install
	{
		echo "# The revtmux repository. Packages built for Termux do not work in revtmux."
		echo "$([ -f "$key" ] || echo '# ')deb $APT_REPO_BASE_URL-\$TERMUX_ARCH /"
	} > "\$TERMUX_PREFIX/etc/apt/sources.list"
}
EOF

# apt trusts only the revtmux key.
if [ -f "$key" ]; then
	cp "$key" packages/termux-keyring/revtmux.gpg
fi
cat >> packages/termux-keyring/build.sh <<'EOF'

eval "_revtmux_$(declare -f termux_step_make_install)"
termux_step_make_install() {
	_revtmux_termux_step_make_install
	rm -f "$TERMUX_PREFIX"/etc/apt/trusted.gpg.d/*.gpg
	if [ -f "$TERMUX_PKG_BUILDER_DIR/revtmux.gpg" ]; then
		install -Dm600 "$TERMUX_PKG_BUILDER_DIR/revtmux.gpg" "$TERMUX_PREFIX/share/termux-keyring/revtmux.gpg"
		ln -sf "$TERMUX_PREFIX/share/termux-keyring/revtmux.gpg" "$TERMUX_PREFIX/etc/apt/trusted.gpg.d/revtmux.gpg"
	fi
}
EOF

# termux-tools: no Termux mirrors, and class names that don't follow the package name.
cp "$here/termux-change-repo.in" packages/termux-tools/termux-change-repo.revtmux
cat >> packages/termux-tools/build.sh <<'EOF'

# configure falls back to com.termux when these are not in its environment.
export TERMUX_APP_PACKAGE TERMUX_BASE_DIR TERMUX_CACHE_DIR TERMUX_PREFIX TERMUX_ANDROID_HOME

termux_step_post_get_source() {
	# `pkg` would otherwise replace sources.list with a Termux mirror.
	sed -i 's/^select_mirror() {$/&\n\treturn 0 # revtmux has a single repository/' scripts/pkg.in
	grep -q 'revtmux has a single repository' scripts/pkg.in || termux_error_exit "pkg.in was not patched"
	cp "$TERMUX_PKG_BUILDER_DIR/termux-change-repo.revtmux" scripts/termux-change-repo.in
	sed -i -E 's/@TERMUX_APP_PACKAGE@\.app\.(TermuxService|TermuxOpenReceiver)/com.termux.app.\1/g' scripts/*.in
	sed -i "s|/data/data/com\.termux/|$TERMUX_APP__DATA_DIR/|g" termux.properties
	if grep -rqE '@TERMUX_APP_PACKAGE@\.app\.Termux' scripts; then termux_error_exit "class names were not patched"; fi
}
EOF

# A comment in this script is installed as is.
cat >> packages/termux-exec/build.sh <<'EOF'

termux_step_post_get_source() {
	sed -i "s|/data/data/com\.termux/|$TERMUX_APP__DATA_DIR/|g" \
		app/main/scripts/termux/api/termux_exec/service/ld_preload/termux-exec-ld-preload-lib.in
}
EOF

# Packages with changes that came after they were first built.
edit packages/termux-tools/build.sh 's/^TERMUX_PKG_REVISION=1$/TERMUX_PKG_REVISION=2/'
edit packages/termux-exec/build.sh 's/^TERMUX_PKG_REVISION=1$/TERMUX_PKG_REVISION=2/'

# libxml2 is built with the build machine's doxygen, so doxygen for Android is not needed. Building it
# fails: the source archive of the tag no longer matches the checksum in termux-packages.
edit packages/libxml2/build.sh 's/^(TERMUX_PKG_BUILD_DEPENDS=")doxygen, /\1/'

echo "Prepared termux-packages for $REVTMUX_PACKAGE_NAME in $dest"
