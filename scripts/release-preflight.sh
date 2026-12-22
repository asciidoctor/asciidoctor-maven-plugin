#!/usr/bin/env bash
# Check that the project is ready before you start the "Release" workflow.
#
# Usage: scripts/release-preflight.sh VERSION
#   Example: scripts/release-preflight.sh 3.3.0
#
# The script does not change the repository, GitHub or Maven Central.
# It examines the 'main' branch of the official repository in a temporary clone,
# because the "Release" workflow uses that code and not your local copy.
#
# Results:
#   FAIL  the release fails or publishes incorrect data. Fix it first.
#   WARN  the release can continue, but you must examine the item.
#   SKIP  the check did not run, because it has no input.
#
# The results have colors only in a terminal. To remove the colors, set NO_COLOR.
#
# GitHub does not let you read the value of a secret. To validate the credentials,
# set these optional variables with the same values as the GitHub secrets:
#   CENTRAL_TOKEN_USERNAME, CENTRAL_TOKEN_PASSWORD
#   GPG_KEYNAME                       checks the public key in the keyservers
#   GPG_PASSPHRASE, GPG_PRIVATE_KEY   check the signature (also need GPG_KEYNAME)
#
# Requirements: gh (with admin access to the repository), git, curl, jq, gpg, Java 11.

set -euo pipefail

REPOSITORY="asciidoctor/asciidoctor-maven-plugin"
CENTRAL_URL="https://repo1.maven.org/maven2/org/asciidoctor"
TAG_PREFIX="asciidoctor-maven-tools"
ARTIFACTS=(
  asciidoctor-maven-tools
  asciidoctor-maven-commons
  asciidoctor-maven-plugin
  asciidoctor-converter-doxia-module
  asciidoctor-parser-doxia-module
)

VERSION="${1:-}"
WORK_DIR=""
CHECKOUT=""

pass() { echo "PASS  $1"; }
warn() { echo "WARN  $1"; }
fail() { echo "FAIL  $1"; }
skip() { echo "SKIP  $1"; }

abort() {
  echo "Error: $1" >&2
  exit 2
}

cleanup() {
  if [[ -d "$WORK_DIR/gnupg" ]]; then
    GNUPGHOME="$WORK_DIR/gnupg" gpgconf --kill gpg-agent || true
  fi
  rm -rf "$WORK_DIR"
}

http_status() {
  curl --silent --output /dev/null --max-time 20 --write-out '%{http_code}' "$@" || true
}

check_requirements() {
  local tool
  [[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[A-Za-z0-9.]+)?$ ]] \
    || abort "give the version to release. Example: $0 3.3.0"
  for tool in gh git curl jq gpg; do
    command -v "$tool" >/dev/null || abort "$tool is not installed."
  done
  gh auth status >/dev/null 2>&1 || abort "gh has no session. Run 'gh auth login'."
}

check_version() {
  local pom_version status artifact tag="$TAG_PREFIX-$VERSION"

  pom_version="$(sed -n 's|^    <version>\(.*\)</version>.*|\1|p' "$CHECKOUT/pom.xml" | head -n 1)"
  if [[ "$pom_version" == "$VERSION-SNAPSHOT" ]]; then
    pass "pom.xml has version $pom_version"
  else
    fail "pom.xml has version $pom_version. The workflow releases ${pom_version%-SNAPSHOT}, not $VERSION"
  fi

  status="$(git -C "$CHECKOUT" ls-remote --tags origin "refs/tags/$tag")" || status="error"
  if [[ -z "$status" ]]; then
    pass "tag $tag does not exist"
  else
    fail "tag $tag exists, or the script cannot read the tags"
  fi

  for artifact in "${ARTIFACTS[@]}"; do
    status="$(http_status "$CENTRAL_URL/$artifact/$VERSION/$artifact-$VERSION.pom")"
    case "$status" in
      404) pass "$artifact $VERSION is not in Maven Central" ;;
      200) fail "$artifact $VERSION is already in Maven Central" ;;
      *)   fail "cannot read $artifact from Maven Central (HTTP $status)" ;;
    esac
  done
}

# The workflow updates the docs and the changelog with this script. Run it on copies of the files:
# the dry run uses the checkout at the same time and fails if a file changes.
check_docs() {
  local script="$CHECKOUT/.github/scripts/update-docs-version.sh" dir="$WORK_DIR/docs-check" output site_plugin_version

  if [[ ! -x "$script" ]]; then
    fail "the workflow cannot update the docs: .github/scripts/update-docs-version.sh not found"
    return
  fi
  # Same command as the workflow
  site_plugin_version="$(cd "$CHECKOUT" && ./mvnw -N -q help:evaluate -Dexpression=maven-site-plugin.version -DforceStdout 2>&1 </dev/null)" || {
    fail "cannot read 'maven-site-plugin.version' from pom.xml: $site_plugin_version"
    return
  }
  mkdir -p "$dir/docs"
  cp "$CHECKOUT/docs/antora.yml" "$dir/docs/"
  cp "$CHECKOUT/README.adoc" "$CHECKOUT/CHANGELOG.adoc" "$dir/"
  if output="$(cd "$dir" && "$script" "$VERSION" "$site_plugin_version" "$(date -u +%F)" 2>&1)"; then
    pass "the workflow can update the docs and the changelog for $VERSION"
  else
    fail "the workflow cannot update the docs: $output"
  fi
}

# The workflow changes the "Unreleased" section into the section of the version,
# and makes the notes of the GitHub release from it.
check_changelog() {
  local changelog="$CHECKOUT/CHANGELOG.adoc" unreleased

  if grep -qF "== v$VERSION (" "$changelog"; then
    fail "CHANGELOG.adoc already has a section for v$VERSION. The workflow creates it"
  fi
  if ! grep -qx '== Unreleased' "$changelog"; then
    fail "CHANGELOG.adoc has no 'Unreleased' section"
    return
  fi
  unreleased="$(awk '/^== /{found = ($0 == "== Unreleased")} found' "$changelog")"
  if ! grep -qE '^ *\* ' <<<"$unreleased"; then
    warn "the 'Unreleased' section of CHANGELOG.adoc is empty"
  elif grep -qE '^[^ ].*::$' <<<"$unreleased" || ! grep -q '^=== ' <<<"$unreleased"; then
    warn "the 'Unreleased' section of CHANGELOG.adoc must use '=== Category', not 'Category::'"
  else
    pass "the 'Unreleased' section of CHANGELOG.adoc has the correct format"
  fi
  check_changelog_ids "$unreleased"
}

# Each entry must have the ID of an issue or a pull request, for example '(#123)'.
# An entry can continue on the next lines.
check_changelog_ids() {
  local entry missing

  missing="$(awk '
    function flush() { if (entry != "" && entry !~ /(^|[^[:alnum:]_&])#[0-9]+/) print entry; entry = "" }
    /^ *[*-]+ /   { flush(); sub(/^ *[*-]+ +/, ""); entry = $0; next }
    /^ *$|^=/     { flush(); next }
    entry != ""   { sub(/^ +/, ""); entry = entry " " $0 }
    END           { flush() }
  ' <<<"$1")"
  if [[ -z "$missing" ]]; then
    pass "all entries in the 'Unreleased' section of CHANGELOG.adoc have an ID"
    return
  fi
  while IFS= read -r entry; do
    warn "CHANGELOG.adoc entry without an issue or PR ID: $entry"
  done <<<"$missing"
}

# The builds ignore commits that change only documentation. Thus, the last build can be
# older than the last commit. Then, make sure that no other file changed after the build.
check_build() {
  local workflow="$1" head run sha conclusion url changed

  head="$(git -C "$CHECKOUT" rev-parse HEAD)"
  run="$(gh api "repos/$REPOSITORY/actions/workflows/$workflow/runs?branch=main&event=push&per_page=1" \
    --jq '.workflow_runs[0] | [.head_sha, (.conclusion // .status), .html_url] | @tsv')" || run=""
  read -r sha conclusion url <<<"$run" || true

  if [[ "$conclusion" != "success" ]]; then
    fail "$workflow: the last build of main is '${conclusion:-unknown}' $url"
    return
  fi
  if [[ "$sha" != "$head" ]]; then
    changed="$(gh api "repos/$REPOSITORY/compare/$sha...$head" \
      --jq '[.files[].filename | select(test("^docs/|^[^/]*\\.adoc$") | not)] | length')" || changed="unknown"
    if [[ "$changed" != "0" ]]; then
      fail "$workflow: no build for the last commit of main (changed files: $changed)"
      return
    fi
  fi
  pass "$workflow: the last build of main is correct"
}

check_names() {
  local kind="$1" environment="$2" names name
  shift 2

  names="$(gh api "repos/$REPOSITORY/environments/$environment/$kind?per_page=100" --jq ".$kind[].name" 2>/dev/null)" || {
    fail "cannot read the $kind of environment '$environment'. Make sure that it exists"
    return
  }
  for name in "$@"; do
    if grep -qx "$name" <<<"$names"; then
      pass "environment '$environment' has $name in $kind"
    else
      fail "environment '$environment' does not have $name in $kind"
    fi
  done
}

check_github() {
  local state active

  check_build build.yaml
  check_build build-maven-4.yaml

  state="$(gh api "repos/$REPOSITORY/actions/workflows/release.yaml" --jq .state)" || state="unknown"
  if [[ "$state" == "active" ]]; then
    pass "the Release workflow is active"
  else
    fail "the state of the Release workflow is '$state'"
  fi
  active="$(gh api "repos/$REPOSITORY/actions/workflows/release.yaml/runs?per_page=20" \
    --jq '[.workflow_runs[] | select(.status != "completed")] | length')" || active="unknown"
  if [[ "$active" == "0" ]]; then
    pass "no other release is in progress"
  else
    fail "releases in progress: $active"
  fi

  check_names secrets release \
    CENTRAL_TOKEN_USERNAME CENTRAL_TOKEN_PASSWORD GPG_KEYNAME GPG_PASSPHRASE GPG_PRIVATE_KEY
  check_names secrets announce ZULIP_API_KEY
  check_names variables announce ZULIP_BOT_EMAIL ZULIP_CHANNEL_ID
}

check_central_token() {
  local token status

  if [[ -z "${CENTRAL_TOKEN_USERNAME:-}" || -z "${CENTRAL_TOKEN_PASSWORD:-}" ]]; then
    skip "Central token: set CENTRAL_TOKEN_USERNAME and CENTRAL_TOKEN_PASSWORD to validate it"
    return
  fi
  token="$(printf '%s:%s' "$CENTRAL_TOKEN_USERNAME" "$CENTRAL_TOKEN_PASSWORD" | base64 | tr -d '\n')"
  status="$(printf 'header = "Authorization: Bearer %s"\n' "$token" | http_status --config - \
    "https://central.sonatype.com/api/v1/publisher/published?namespace=org.asciidoctor&name=asciidoctor-maven-plugin&version=$VERSION")"
  if [[ "$status" == "200" ]]; then
    pass "Central accepts the token"
  else
    fail "Central does not accept the token (HTTP $status)"
  fi
}

# Central needs the public key in only one of its keyservers.
check_public_key() {
  if [[ -z "${GPG_KEYNAME:-}" ]]; then
    skip "public GPG key: set GPG_KEYNAME to find it in the keyservers"
    return
  fi
  if [[ "$(http_status "https://keyserver.ubuntu.com/pks/lookup?op=get&options=mr&search=0x$GPG_KEYNAME")" == "200" \
    || "$(http_status "https://keys.openpgp.org/vks/v1/by-fingerprint/$GPG_KEYNAME")" == "200" ]]; then
    pass "the public GPG key is in a keyserver"
  else
    fail "the public GPG key is not in keyserver.ubuntu.com or keys.openpgp.org"
  fi
}

check_signature() {
  if [[ -z "${GPG_KEYNAME:-}" || -z "${GPG_PASSPHRASE:-}" || -z "${GPG_PRIVATE_KEY:-}" ]]; then
    skip "GPG signature: set GPG_KEYNAME, GPG_PASSPHRASE and GPG_PRIVATE_KEY to validate it"
    return
  fi
  # A separate directory, to keep the keys of the user unchanged
  local -x GNUPGHOME="$WORK_DIR/gnupg"
  mkdir -m 700 "$GNUPGHOME"
  echo "test" > "$WORK_DIR/to-sign"
  # '%b' reads the '\n' sequences, the same as 'echo -e' in the workflow
  if printf '%b\n' "$GPG_PRIVATE_KEY" | gpg --batch --quiet --import 2>"$WORK_DIR/gpg.log" \
    && gpg --batch --quiet --pinentry-mode loopback --passphrase-fd 3 --local-user "$GPG_KEYNAME" \
      --armor --detach-sign "$WORK_DIR/to-sign" 3<<<"$GPG_PASSPHRASE" 2>>"$WORK_DIR/gpg.log" \
    && gpg --batch --quiet --verify "$WORK_DIR/to-sign.asc" "$WORK_DIR/to-sign" 2>>"$WORK_DIR/gpg.log"; then
    pass "the GPG key makes a correct signature"
  else
    fail "the GPG key cannot sign:"
    sed 's/^/        /' "$WORK_DIR/gpg.log"
  fi
}

check_credentials() {
  check_central_token
  check_public_key
  check_signature
}

is_java_11() {
  "$1/bin/java" -version 2>&1 | grep -q 'version "11\.'
}

find_java_11() {
  local candidate
  for candidate in "${JAVA_HOME:-}" "${SDKMAN_DIR:-$HOME/.sdkman}"/candidates/java/11.*; do
    if [[ -x "$candidate/bin/java" ]] && is_java_11 "$candidate"; then
      echo "$candidate"
      return
    fi
  done
  return 1
}

# Same command as the workflow, but with no commit, tag, push, signature or deployment.
check_dry_run() {
  local java_home log="$WORK_DIR/dry-run.log" artifact classifier missing=0

  java_home="$(find_java_11)" || {
    fail "dry run: Java 11 is not available. Run 'sdk install java' with an 11 version"
    return
  }
  if ! (cd "$CHECKOUT" && JAVA_HOME="$java_home" ./mvnw -B -e -ntp release:prepare -DdryRun=true \
    -Darguments="-Prelease -Dmaven.test.skip -Dgpg.skip") >"$log" 2>&1 </dev/null; then
    fail "dry run of release:prepare:"
    { grep -E '^\[ERROR\]' "$log" || tail -n 20 "$log"; } | head -n 20 | sed 's/^/        /'
    return
  fi
  pass "dry run of release:prepare"

  for artifact in "${ARTIFACTS[@]:1}"; do
    for classifier in "" -sources -javadoc; do
      if ! compgen -G "$CHECKOUT/$artifact/target/$artifact-*SNAPSHOT$classifier.jar" >/dev/null; then
        fail "$artifact has no '${classifier:-main}' JAR"
        missing=1
      fi
    done
  done
  if [[ "$missing" == "0" ]]; then
    pass "all modules have the main, sources and javadoc JARs"
  fi
}

# The result files have no colors, because the checks write to files and not to the terminal.
colorize() {
  if [[ -t 1 && -z "${NO_COLOR:-}" ]]; then
    sed -e $'s/^PASS /\e[32mPASS\e[0m /' -e $'s/^WARN /\e[33mWARN\e[0m /' -e $'s/^FAIL /\e[31mFAIL\e[0m /'
  else
    cat
  fi
}

print_results() {
  local group failures warnings skipped

  for group in version docs changelog github credentials dry_run; do
    printf '\n== %s\n' "$group"
    colorize <"$WORK_DIR/$group.result"
  done
  failures="$(cat "$WORK_DIR"/*.result | grep -c '^FAIL')" || true
  warnings="$(cat "$WORK_DIR"/*.result | grep -c '^WARN')" || true
  skipped="$(cat "$WORK_DIR"/*.result | grep -c '^SKIP')" || true

  printf '\nResult for %s: %s failed, %s warnings, %s skipped\n' "$VERSION" "$failures" "$warnings" "$skipped"
  [[ "$failures" == "0" ]]
}

main() {
  local group pid
  local -A pids=()

  check_requirements
  WORK_DIR="$(mktemp -d)"
  trap cleanup EXIT
  CHECKOUT="$WORK_DIR/checkout"

  git clone --quiet --depth 1 --branch main "https://github.com/$REPOSITORY.git" "$CHECKOUT" \
    || abort "cannot clone $REPOSITORY."
  echo "Examining $REPOSITORY, main at $(git -C "$CHECKOUT" log -1 --format='%h %s')"

  for group in version docs changelog github credentials dry_run; do
    "check_$group" >"$WORK_DIR/$group.result" 2>&1 &
    pids[$group]=$!
  done
  for group in "${!pids[@]}"; do
    pid="${pids[$group]}"
    wait "$pid" || echo "FAIL  the group '$group' stopped before its end" >>"$WORK_DIR/$group.result"
  done

  print_results
}

main
