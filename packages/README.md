# Packages for revtmux

revtmux uses the package name `com.revtmux`, so its files live in `/data/data/com.revtmux/files`.
That path is compiled into every program, which means that packages built for Termux (`com.termux`)
do not work here. This directory builds our own from [termux-packages](https://github.com/termux/termux-packages).

| File | Purpose |
| --- | --- |
| `config.sh` | Package name, pinned termux-packages commit, and the lists of packages to build |
| `prepare.sh` | Checks out termux-packages and adapts it to revtmux |
| `add-mirrors.sh` | Adds source mirrors for when the site of a package is down |
| `build.sh` | Builds the packages for one architecture, inside Termux's build container |
| `make-repo.sh` | Makes a flat apt repository from the built `.deb` files |
| `make-bootstrap.sh` | Makes `bootstrap-<arch>.zip`, which is built into the app |

`.github/workflows/packages.yml` runs all of it when this directory changes, and publishes the
bootstrap as a pre-release named `bootstrap-r<run>.<attempt>`. If a build runs out of time, re-run the
failed jobs: they continue from the packages that are already finished.

Finished packages are kept between runs. After changing how `prepare.sh` adapts a package, also raise
its `TERMUX_PKG_REVISION` there, or the old build is kept.

## Use a new bootstrap in the app

Copy the version and the four checksums (`sha256sums` in the release) to `downloadBootstraps` in
`app/build.gradle`. Delete `app/.cxx` and `app/build` before a local build: Gradle does not notice that
the archive changed.

## Not done yet: `pkg install`

The apt repository is not published yet, because it has to be signed. Until then `sources.list` in the
app is commented out. What is needed:

1. A GPG signing key. The private key goes in a GitHub Actions secret, the public key in `keys/revtmux.gpg`
   (`gpg --export`, not armored). `prepare.sh` then turns on the repository and trusts only that key.
   Raise the revision of `apt` and `termux-keyring` in `prepare.sh`, so that they are rebuilt with it.
2. A workflow job that runs `make-repo.sh` with the key and uploads the result to the releases
   `apt-aarch64`, `apt-arm`, `apt-i686` and `apt-x86_64`.
3. Packages to offer, in `EXTRA_PACKAGES` in `config.sh`.
