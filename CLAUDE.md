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
- Before you add or change a test, read [tests.md](docs/design/tests.md).
- Before you add or change an architecture check, read [architecture-checks.md](docs/design/architecture-checks.md).

## Tests

### Requirements

- SDKMAN, to select the Maven version.
- Java 21 or later. JRuby 10 does not run on earlier versions.
- Maven 3.10.3, the same version as `.mvn/wrapper/maven-wrapper.properties`.
- Maven 4.0.0-rc-7, the same version as `maven4.version` in `pom.xml`.

### Run the tests

A full and complete test run must include both Maven 3 and Maven 4.
To validate each change, run this script before you report that the change is done:

```
scripts/run-all-tests.sh --timeout 5m
```

The script runs all the unit tests and integration tests with the two Maven versions at the same time.
It includes the changes without a commit.

- Always use the script. Do not run the Maven 3 and Maven 4 builds with individual `mvn` commands.
- The script stops a build that takes more than 5 minutes, and reports it as `FAIL`.
- Run the script in the background, so that the timeout of the script applies and not the timeout of the command tool.
- The change is valid only if the script shows `PASS` for `maven-3` and `maven-4`.
- If a build fails, read the logs and the test reports in the directory that the script shows.
- If the cause of a failure is not clear, run `THREADS=1 scripts/run-all-tests.sh` to find if the parallel build of modules is the cause.
- Ignore the warning that `plexus-component-metadata` is not marked as thread-safe.
- Never use `install`.
