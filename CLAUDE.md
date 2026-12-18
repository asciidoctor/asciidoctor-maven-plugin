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
The two builds require SDKMAN. Run the commands of each build in the same shell.

Maven 3 (the same version as `.mvn/wrapper/maven-wrapper.properties`):

```
sdk use maven 3.10.2
mvn clean verify -Prun-its
```

Maven 4 (the same version as `.github/workflows/build-maven-4.yaml`, requires Java 17 or later):

```
sdk use maven 4.0.0-rc-7
mvn clean verify -Prun-its -Pmaven4
```

Run the two builds before you report that a change is done. Never use `install`.
