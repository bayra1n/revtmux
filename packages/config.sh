# Settings for building the revtmux bootstrap and packages. Sourced by the scripts in this directory.

# Android package name of the app. Must equal TERMUX_PACKAGE_NAME in TermuxConstants.java and
# applicationId in app/build.gradle, because its data directory is compiled into every binary.
REVTMUX_PACKAGE_NAME="com.revtmux"

# Commit of https://github.com/termux/termux-packages that the packages are built from.
UPSTREAM_REPO="https://github.com/termux/termux-packages"
UPSTREAM_COMMIT="fad313df2fcff4338a98f7c8ce5860d62c86cd8e"

# Base url of the apt repository. "-<arch>" is appended, one GitHub release per architecture.
APT_REPO_BASE_URL="https://github.com/bayra1n/revtmux/releases/download/apt"

# Source packages needed by the bootstrap. Everything they depend on is built too.
# These hold the binary packages that termux-packages' scripts/generate-bootstraps.sh pulls in.
BOOTSTRAP_PACKAGES="apt bash libbz2 command-not-found coreutils libcurl dash diffutils findutils gawk
grep gzip less procps psmisc sed tar termux-core termux-exec termux-keyring termux-tools util-linux
liblzma ed debianutils dos2unix inetutils lsof nano net-tools patch unzip"

# More source packages to offer through `pkg install`. Not part of the bootstrap.
EXTRA_PACKAGES=""
