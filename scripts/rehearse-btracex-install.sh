#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'EOT'
Usage: scripts/rehearse-btracex-install.sh <btrace-bin.tar.gz> <btrace-verify.zip> [target]

Unpacks a distribution that is not released yet, installs its verifier bundle, and has its btracex
install an extension from an existing BTrace release, with the attestation checked in process. The
release runs this before it publishes anything: 3.1.0-RC1 was on Maven Central when the same check,
then only made afterwards, failed.

Needs JAVA_HOME (11 or later) and the network. GH_TOKEN raises the GitHub API rate limit.
EOT
}

[[ $# -eq 2 || $# -eq 3 ]] || {
  usage >&2
  exit 64
}
DIST=$1
VERIFIER=$2
# Any published release with attested extensions will do
TARGET=${3:-gh:btraceio/btrace@v3.1.0-RC1/btrace-statsd}

WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
mkdir "$WORK/dist" "$WORK/home"
tar -xzf "$DIST" -C "$WORK/dist"
BTRACEX=$(find "$WORK/dist" -path '*/bin/btracex' -type f -print -quit)
[[ -n "$BTRACEX" ]] || {
  echo "No bin/btracex in $DIST" >&2
  exit 1
}

# Java takes user.home from the account, not from HOME; keep the real ~/.btrace out of this
JAVA_HOME_DIR="$WORK/home"
if command -v cygpath >/dev/null; then
  JAVA_HOME_DIR=$(cygpath -m "$JAVA_HOME_DIR")
fi
export JAVA_TOOL_OPTIONS="-Duser.home=$JAVA_HOME_DIR"
unset BTRACE_HOME

"$BTRACEX" verifier install --from "$VERIFIER"
"$BTRACEX" install "$TARGET" | tee "$WORK/install.log"
grep -qF "Verified the build provenance attestation (Sigstore (btrace-verify))" "$WORK/install.log" || {
  echo "btracex did not check the attestation in process" >&2
  exit 1
}
echo "Rehearsal passed: $TARGET installed with the attestation checked in process"
