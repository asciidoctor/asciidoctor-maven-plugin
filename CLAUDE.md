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

## Design principles

- Write one sentence per line in the documentation.
- Minimize third-party dependencies. Use the JDK or the current dependencies of the project when possible.
- Before you add or move a class, or add a dependency between packages, read [packages.md](docs/design/packages.md).
- Before you add a class or a method, read [classes.md](docs/design/classes.md).
- Before you add or change a mojo, read [mojos.md](docs/design/mojos.md).
- Before you change a goal, a parameter, an option of the site modules, the output or a `public` class, read [compatibility.md](docs/design/compatibility.md).
- Before you add or change an architecture check, read [architecture-checks.md](docs/design/architecture-checks.md).

## Tests

### Requirements

- SDKMAN, to select the Maven version.
- Java 21 or later. JRuby 10 does not run on earlier versions.
- Maven 3.10.3, the same version as `.mvn/wrapper/maven-wrapper.properties`.
- Maven 4.0.0-rc-7, the same version as `maven4.version` in `pom.xml`.

### Libraries

- JUnit: the `main` branch uses the latest stable JUnit version. Do not use milestone or release candidate versions.
- AssertJ: use AssertJ for all assertions. Do not use other assertion libraries, for example Hamcrest or the JUnit assertions (`org.junit.jupiter.api.Assertions`).

  Test: `tests_should_not_use_other_assertion_libraries`

- ArchUnit: use it only for the architecture checks. These checks use the `check` method of ArchUnit, not AssertJ.

  Tests: `only_architecture_checks_should_use_archunit` and `architecture_checks_should_not_use_assertj`

The checks are in `TestsArchitectureTest`, see [architecture-checks.md](docs/design/architecture-checks.md).

### Run the tests

A full and complete test run must include both Maven 3 and Maven 4.
Run the two builds to validate each change, before you report that the change is done.

- Run the builds one after the other, because they use the same `target` directories.
- Run the commands of each build in the same shell.
- Never use `install`.

Maven 3:

```
sdk use maven 3.10.3
mvn clean verify -Prun-its
```

Maven 4:

```
sdk use maven 4.0.0-rc-7
mvn clean verify -Prun-its -Pmaven4
```
