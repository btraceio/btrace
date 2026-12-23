#!/usr/bin/env bash
set -euo pipefail

DIST=""
SDKMAN_ARCHIVE=""
MAVEN_POM=""
VERSION=""
CONTAINER_IMAGE=""

usage() {
  cat <<'EOF'
Usage: scripts/verify-release-artifacts.sh --distribution <dir> --sdkman-archive <zip>
       --maven-pom <file> --version <version> [--container-image <tag>]

Verifies release artifact layout and metadata without consulting download counts or analytics.
EOF
}

while (($#)); do
  case "$1" in
    --distribution)
      DIST=$2
      shift 2
      ;;
    --sdkman-archive)
      SDKMAN_ARCHIVE=$2
      shift 2
      ;;
    --maven-pom)
      MAVEN_POM=$2
      shift 2
      ;;
    --version)
      VERSION=$2
      shift 2
      ;;
    --container-image)
      CONTAINER_IMAGE=$2
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown argument: $1" >&2
      usage >&2
      exit 64
      ;;
  esac
done

fail() {
  echo "release artifact verification FAILED: $*" >&2
  exit 1
}

[[ -n "$DIST" && -d "$DIST" ]] || fail "--distribution must name an extracted distribution"
[[ -n "$SDKMAN_ARCHIVE" && -f "$SDKMAN_ARCHIVE" ]] || fail "--sdkman-archive must name a ZIP"
[[ -n "$MAVEN_POM" && -f "$MAVEN_POM" ]] || fail "--maven-pom must name a POM file"
[[ -n "$VERSION" ]] || fail "--version is required"
[[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]] || fail "JAVA_HOME must point to a JDK"

masked_jar="$DIST/libs/btrace.jar"
[[ -f "$masked_jar" ]] || fail "distribution does not contain libs/btrace.jar"
[[ -x "$DIST/bin/btrace" ]] || fail "distribution does not contain executable bin/btrace"

version_output=$(BTRACE_HOME="$DIST" "$DIST/bin/btrace" --version 2>&1) \
  || fail "btrace --version failed: $version_output"
[[ "$version_output" == *"$VERSION"* ]] || fail "btrace --version did not contain $VERSION: $version_output"

manifest=$(unzip -p "$masked_jar" META-INF/MANIFEST.MF) \
  || fail "could not read the masked JAR manifest"
for entry in \
  "Main-Class: io.btrace.boot.Loader" \
  "Premain-Class: io.btrace.boot.Loader" \
  "Agent-Class: io.btrace.boot.Loader" \
  "BTrace-Version: $VERSION"; do
  [[ "$manifest" == *"$entry"* ]] || fail "masked JAR manifest missing $entry"
done

# btrace.jar sits on the boot class path of instrumented JVMs; a service entry for an annotation
# processor there is discovered by any javac running inside them (e.g. single-file source launch).
if unzip -Z1 "$masked_jar" | grep -Fx "META-INF/services/javax.annotation.processing.Processor" >/dev/null; then
  fail "masked JAR must not register an annotation processor service"
fi

sdkman_entries=$(unzip -Z1 "$SDKMAN_ARCHIVE") \
  || fail "could not list the SDKMAN archive"
for entry in bin/btrace bin/btracec libs/btrace.jar; do
  grep -Fx "$entry" <<<"$sdkman_entries" >/dev/null \
    || fail "SDKMAN archive is not installable at its root; missing $entry"
done
if grep -E "^v${VERSION}/(bin|libs)/" <<<"$sdkman_entries" >/dev/null; then
  fail "SDKMAN archive contains an extra v$VERSION directory"
fi

license_file="$DIST/LICENSE"
[[ -f "$license_file" ]] || fail "distribution does not contain LICENSE"
grep -q "Apache License" "$license_file" || fail "distribution LICENSE is not the Apache License"
if grep -q "GNU General Public License" "$license_file"; then
  fail "distribution LICENSE still contains GPL text"
fi
grep -q "LICENSE-GPLv2-CPE.txt" "$license_file" \
  || fail "distribution LICENSE does not point to LICENSE-GPLv2-CPE.txt"
sdkman_license=$(unzip -p "$SDKMAN_ARCHIVE" LICENSE 2>/dev/null) \
  || fail "SDKMAN archive does not contain LICENSE at its root"
[[ "$sdkman_license" == *"Apache License"* ]] || fail "SDKMAN archive LICENSE is not the Apache License"

# btrace-jvmstat and btrace-jmx carry code Sun Microsystems developed for BTrace and stay under
# GPLv2 with the Classpath Exception; each must ship that license and the attribution with it.
[[ -d "$DIST/extensions" ]] || fail "distribution does not contain an extensions directory"
for gpl_ext in btrace-jvmstat btrace-jmx; do
  ext_zip=$(find "$DIST/extensions" -maxdepth 1 -name "${gpl_ext}-*-extension.zip" -print -quit 2>/dev/null || true)
  [[ -n "$ext_zip" ]] || fail "distribution does not contain the $gpl_ext extension"
  ext_license=$(unzip -p "$ext_zip" LICENSE 2>/dev/null) || fail "$gpl_ext does not contain LICENSE"
  [[ "$ext_license" == *"GNU General Public License"* && "$ext_license" == *'"CLASSPATH" EXCEPTION TO THE GPL'* ]] \
    || fail "$gpl_ext LICENSE is not GPLv2 with the Classpath Exception"
  ext_notice=$(unzip -p "$ext_zip" NOTICE 2>/dev/null) || fail "$gpl_ext does not contain NOTICE"
  [[ "$ext_notice" == *"Sun Microsystems"* && "$ext_notice" == *"Sundararajan"* ]] \
    || fail "$gpl_ext NOTICE does not attribute Sun Microsystems and A. Sundararajan"
done
# Files carried over from the Sun Microsystems code base remain under GPLv2 with the Classpath
# Exception: NOTICE names them and LICENSE-GPLv2-CPE.txt holds that license. Both ship next to
# LICENSE in the distribution and the SDKMAN archive, and in META-INF of btrace.jar.
check_notice() { # <where> <text>
  [[ "$2" == *"Sun Microsystems"* ]] || fail "$1 NOTICE does not name Sun Microsystems"
  [[ "$2" == *"LICENSE-GPLv2-CPE.txt"* ]] || fail "$1 NOTICE does not point to LICENSE-GPLv2-CPE.txt"
}
check_gpl_text() { # <where> <text>
  [[ "$2" == *"GNU General Public License"* ]] || fail "$1 LICENSE-GPLv2-CPE.txt is not the GPL text"
  [[ "$2" == *'"CLASSPATH" EXCEPTION TO THE GPL'* ]] \
    || fail "$1 LICENSE-GPLv2-CPE.txt lacks the Classpath Exception"
}
[[ -f "$DIST/NOTICE" ]] || fail "distribution does not contain NOTICE"
check_notice distribution "$(cat "$DIST/NOTICE")"
[[ -f "$DIST/LICENSE-GPLv2-CPE.txt" ]] || fail "distribution does not contain LICENSE-GPLv2-CPE.txt"
check_gpl_text distribution "$(cat "$DIST/LICENSE-GPLv2-CPE.txt")"
sdkman_notice=$(unzip -p "$SDKMAN_ARCHIVE" NOTICE 2>/dev/null) \
  || fail "SDKMAN archive does not contain NOTICE at its root"
check_notice "SDKMAN archive" "$sdkman_notice"
sdkman_gpl=$(unzip -p "$SDKMAN_ARCHIVE" LICENSE-GPLv2-CPE.txt 2>/dev/null) \
  || fail "SDKMAN archive does not contain LICENSE-GPLv2-CPE.txt at its root"
check_gpl_text "SDKMAN archive" "$sdkman_gpl"
jar_license=$(unzip -p "$masked_jar" META-INF/LICENSE 2>/dev/null) \
  || fail "masked JAR does not contain META-INF/LICENSE"
[[ "$jar_license" == *"Apache License"* ]] || fail "masked JAR META-INF/LICENSE is not the Apache License"
jar_notice=$(unzip -p "$masked_jar" META-INF/NOTICE 2>/dev/null) \
  || fail "masked JAR does not contain META-INF/NOTICE"
check_notice "masked JAR" "$jar_notice"
jar_gpl=$(unzip -p "$masked_jar" META-INF/LICENSE-GPLv2-CPE.txt 2>/dev/null) \
  || fail "masked JAR does not contain META-INF/LICENSE-GPLv2-CPE.txt"
check_gpl_text "masked JAR" "$jar_gpl"

grep -F "<name>The Apache License, Version 2.0</name>" "$MAVEN_POM" >/dev/null \
  || fail "Maven POM is missing the Apache 2.0 license name"
grep -F "<url>https://www.apache.org/licenses/LICENSE-2.0.txt</url>" "$MAVEN_POM" >/dev/null \
  || fail "Maven POM is missing the Apache 2.0 license URL"

if [[ -n "$CONTAINER_IMAGE" ]]; then
  command -v docker >/dev/null 2>&1 || fail "docker is required for --container-image"
  image_license=$(docker image inspect --format '{{ index .Config.Labels "org.opencontainers.image.licenses" }}' "$CONTAINER_IMAGE") \
    || fail "could not inspect the container OCI license"
  [[ "$image_license" == "Apache-2.0 AND GPL-2.0-only WITH Classpath-exception-2.0" ]] \
    || fail "container OCI license is $image_license"
  image_version=$(docker image inspect --format '{{ index .Config.Labels "org.opencontainers.image.version" }}' "$CONTAINER_IMAGE") \
    || fail "could not inspect the container OCI version"
  [[ "$image_version" == "$VERSION" ]] || fail "container OCI version is $image_version"
  docker run --rm --entrypoint /bin/sh "$CONTAINER_IMAGE" -c \
    'test -f /opt/btrace/libs/btrace.jar && test ! -f /opt/btrace/libs/btrace-agent.jar' \
    || fail "container does not contain the intended masked JAR layout"
  docker run --rm --entrypoint /bin/sh "$CONTAINER_IMAGE" -c \
    'test -f /opt/btrace/LICENSE && test -f /opt/btrace/NOTICE && test -f /opt/btrace/LICENSE-GPLv2-CPE.txt' \
    || fail "container does not contain LICENSE, NOTICE and LICENSE-GPLv2-CPE.txt"
fi

echo "release artifact verification PASSED"
