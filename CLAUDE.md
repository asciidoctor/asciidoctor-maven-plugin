# CLAUDE.md

## Setup

The local copy must have these git remotes:

- `origin`: points to a personal fork of the project.
- `upstream`: points to the official repository, https://github.com/asciidoctor/asciidoctor-maven-plugin.

Never push to `upstream`. Always push to `origin`.

To add the `upstream` remote, run:

```
git remote add upstream git@github.com:asciidoctor/asciidoctor-maven-plugin.git
```

## Tests

A full and complete test run must include both Maven 3 and Maven 4. Run the two builds to validate each change.
Run them one after the other, because they use the same `target` directories.

Maven 3 (the version in the Maven wrapper):

```
./mvnw clean verify -Prun-its
```

Maven 4 (requires Java 17 or later and the `maven4` profile):

```
MAVEN4_WRAPPER=$(mktemp -d)
mkdir -p "$MAVEN4_WRAPPER/.mvn/wrapper"
cp mvnw "$MAVEN4_WRAPPER"
echo "distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/4.0.0-rc-7/apache-maven-4.0.0-rc-7-bin.zip" > "$MAVEN4_WRAPPER/.mvn/wrapper/maven-wrapper.properties"
"$MAVEN4_WRAPPER/mvnw" clean verify -Prun-its -Pmaven4
```

These commands use a temporary copy of the wrapper, so they do not change the files of the project.
Use the same Maven 4 version as `.github/workflows/build-maven-4.yaml`.

Run the two builds before you report that a change is done. Never use `install`.
