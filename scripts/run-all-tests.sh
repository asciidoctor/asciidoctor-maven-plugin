#!/usr/bin/env bash
# Run all the tests with Maven 3 and Maven 4 at the same time.
#
# Usage: scripts/run-all-tests.sh [--timeout DURATION] [MAVEN_OPTION...]
#   Example: scripts/run-all-tests.sh --timeout 5m -Dasciidoctorj.version=3.0.1
#
# Options:
#   --timeout DURATION   maximum time for each build, for example 90s or 5m (default: 5m).
#                        The script stops a build that takes longer, and reports it as FAIL.
#                        This must be the first option.
#
# Each build uses its own copy of the sources, which includes the changes without a commit.
# Each build also has its own local repository, because the integration tests install
# the project artifacts. The builds only read ~/.m2/repository.
# Usually, there are no downloads. If a dependency is not in ~/.m2/repository, for example
# after a version update, each run downloads it again until a usual build puts it there.
#
# The script keeps the logs in a temporary directory. If a build fails, it also keeps
# the test reports there.
#
# Optional variables:
#   THREADS   number of modules that each build runs in parallel (default: 2)
#
# Requirements: tar, timeout (GNU coreutils), Java 21 or later, and SDKMAN with the two Maven versions of pom.xml.

set -euo pipefail

THREADS="${THREADS:-2}"
TIMEOUT="5m"
SHARED_REPOSITORY="$HOME/.m2/repository"
MAVEN_CANDIDATES="${SDKMAN_DIR:-$HOME/.sdkman}/candidates/maven"

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK_DIR=""
PIDS=()

abort() {
  echo "Error: $1" >&2
  exit 2
}

read_version() {
  sed -n "s|.*<$1>\($2\..*\)</$1>.*|\1|p" "$PROJECT_DIR/pom.xml"
}

check_requirements() {
  local version java_version

  command -v timeout >/dev/null 2>&1 || abort "timeout (GNU coreutils) is not installed."
  for version in "$@"; do
    [[ -x "$MAVEN_CANDIDATES/$version/bin/mvn" ]] \
      || abort "Maven $version is not installed. Run: sdk install maven $version"
  done
  java_version="$("${JAVA_HOME:+$JAVA_HOME/bin/}java" -XshowSettings:properties -version 2>&1 \
    | sed -n 's/.*java.specification.version = //p')"
  [[ "${java_version%%.*}" -ge 21 ]] || abort "Java 21 or later is necessary. Found: $java_version"
}

stop_builds() {
  trap - INT TERM
  kill "${PIDS[@]}" 2>/dev/null || true
  wait || true
  echo "Stopped. Files: $WORK_DIR" >&2
  exit 130
}

copy_sources() {
  mkdir -p "$1"
  tar -C "$PROJECT_DIR" --exclude=.git --exclude=target --exclude=./docs -cf - . | tar -C "$1" -xf -
}

# Replaces the current shell, thus call it in the background.
run_build() {
  local name="$1" version="$2"
  shift 2

  cd "$WORK_DIR/$name"
  # The integration tests start other Maven processes, which read MAVEN_ARGS
  export MAVEN_ARGS="${MAVEN_ARGS:-} -Dmaven.repo.local.tail=$SHARED_REPOSITORY"
  exec timeout --kill-after=10s "$TIMEOUT" "$MAVEN_CANDIDATES/$version/bin/mvn" -B clean verify -Prun-its "-T$THREADS" \
    "-Dmaven.repo.local=$WORK_DIR/$name-repository" "$@" > "$WORK_DIR/$name.log" 2>&1
}

print_result() {
  local name="$1" status="$2"

  case "$status" in
    0) echo "PASS  $name" ;;
    # 124: stopped by timeout, 137: killed because it did not stop
    124 | 137) echo "FAIL  $name (stopped after the timeout of $TIMEOUT)" ;;
    *) echo "FAIL  $name" ;;
  esac
  grep -E '^\[INFO\] Total time|^\[(ERROR|WARNING|INFO)\] +(Tests run: [0-9]+, Failures: [0-9]+, Errors: [0-9]+, Skipped: [0-9]+$|Passed: )' \
    "$WORK_DIR/$name.log" | sed 's/^\[[A-Z]*\] */      /' || true
}

main() {
  local maven3 maven4 status3=0 status4=0

  if [[ "${1:-}" == "--timeout" ]]; then
    TIMEOUT="${2:-}"
    [[ "$TIMEOUT" =~ ^[1-9][0-9]*[smh]$ ]] || abort "--timeout needs a duration, for example 90s or 5m."
    shift 2
  fi

  maven3="$(read_version maven.version 3)"
  maven4="$(read_version maven4.version 4)"
  check_requirements "$maven3" "$maven4"

  WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/asciidoctor-maven-plugin-tests.XXXXXX")"
  trap stop_builds INT TERM
  copy_sources "$WORK_DIR/maven-3"
  copy_sources "$WORK_DIR/maven-4"

  echo "Running Maven $maven3 and Maven $maven4."
  echo "Logs: $WORK_DIR/maven-*.log"

  run_build maven-3 "$maven3" "$@" &
  PIDS+=($!)
  run_build maven-4 "$maven4" -Pmaven4 "$@" &
  PIDS+=($!)
  wait "${PIDS[0]}" || status3=$?
  wait "${PIDS[1]}" || status4=$?

  print_result maven-3 "$status3"
  print_result maven-4 "$status4"

  if [[ "$status3" -ne 0 || "$status4" -ne 0 ]]; then
    echo "The logs and the reports are in $WORK_DIR"
    exit 1
  fi
  rm -rf "$WORK_DIR"/maven-{3,4}{,-repository}
}

main "$@"
