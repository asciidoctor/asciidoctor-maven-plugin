#!/usr/bin/env bash
# Update the documentation for a release.
#
# Usage: .github/scripts/update-docs-version.sh VERSION SITE_PLUGIN_VERSION DATE
#   VERSION               Version of the release, for example 3.3.0.
#   SITE_PLUGIN_VERSION   Version of maven-site-plugin to show in the docs, for example 3.22.0.
#   DATE                  Date of the release, in format YYYY-MM-DD.
# The caller must give all the values: the script does not calculate them.
#
# Run the script from the root of the repository. It changes these files:
#   docs/antora.yml   'version', 'release-version' and 'maven-site-plugin-version'
#   README.adoc       'release-version' and 'maven-site-plugin-version'
#   CHANGELOG.adoc    the 'Unreleased' changes go into a section for the release
#
# The script does not make a commit. It examines all the files before it changes one.
# It fails if CHANGELOG.adoc already has a section for the release.

set -euo pipefail

ANTORA="docs/antora.yml"
README="README.adoc"
CHANGELOG="CHANGELOG.adoc"

abort() {
  echo "Error: $1" >&2
  exit 1
}

require_line() {
  local file="$1" prefix="$2"
  grep -q "^$prefix" "$file" || abort "$file has no line that starts with '$prefix'."
}

# Replace the value of the first line that starts with PREFIX.
replace_line() {
  local file="$1" prefix="$2" value="$3"
  sed -i "0,/^$prefix.*/s||$prefix$value|" "$file"
}

check_files() {
  local file
  for file in "$ANTORA" "$README" "$CHANGELOG"; do
    [[ -f "$file" ]] || abort "$file not found. Run the script from the root of the repository."
  done
  require_line "$ANTORA" "version: "
  require_line "$ANTORA" "    release-version: "
  require_line "$ANTORA" "    maven-site-plugin-version: "
  require_line "$README" ":release-version: "
  require_line "$README" ":maven-site-plugin-version: "
  grep -qx "== Unreleased" "$CHANGELOG" || abort "$CHANGELOG has no 'Unreleased' section."
  ! grep -qF "== v$VERSION (" "$CHANGELOG" || abort "$CHANGELOG already has a section for v$VERSION."
}

update_antora() {
  replace_line "$ANTORA" "version: " "'$MINOR'"
  replace_line "$ANTORA" "    release-version: " "$VERSION"
  replace_line "$ANTORA" "    maven-site-plugin-version: " "$SITE_PLUGIN_VERSION"
}

update_readme() {
  replace_line "$README" ":release-version: " "$VERSION"
  replace_line "$README" ":maven-site-plugin-version: " "$SITE_PLUGIN_VERSION"
}

update_changelog() {
  sed -i "0,/^== Unreleased\$/s//== Unreleased\n\n== v$VERSION ($DATE)/" "$CHANGELOG"
}

main() {
  VERSION="${1:-}"
  SITE_PLUGIN_VERSION="${2:-}"
  DATE="${3:-}"
  [[ -n "$VERSION" && -n "$SITE_PLUGIN_VERSION" && -n "$DATE" ]] \
    || abort "give the version of the release, the version of maven-site-plugin and the date of the release. Example: $0 3.3.0 3.22.0 2026-12-22"
  [[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] \
    || abort "version '$VERSION' is not a final version. Example: 3.3.0"
  [[ "$SITE_PLUGIN_VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] \
    || abort "maven-site-plugin version '$SITE_PLUGIN_VERSION' is not a final version. Example: 3.22.0"
  [[ "$DATE" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]] \
    || abort "date '$DATE' does not have the format YYYY-MM-DD."
  MINOR="${VERSION%.*}"

  check_files
  update_antora
  update_readme
  update_changelog
  echo "Documentation updated for v$VERSION ($DATE)."
}

main "$@"
