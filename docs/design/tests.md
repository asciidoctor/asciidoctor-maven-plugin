# Tests

Read this document before you add or change a test.

The class `TestsArchitectureTest` enforces some of these rules in the unit tests of `asciidoctor-maven-plugin`.
If you change a rule, update this class in the same change.

## Use the latest stable JUnit version

The `main` branch uses the latest stable JUnit version.
Do not use milestone or release candidate versions.

## Use AssertJ for all assertions

Do not use other assertion libraries, for example Hamcrest or the JUnit assertions (`org.junit.jupiter.api.Assertions`).

Test: `tests_should_not_use_other_assertion_libraries`

## Use ArchUnit only for the architecture checks

1. The other tests do not use ArchUnit.

   Test: `only_architecture_checks_should_use_archunit`

2. The architecture checks use the `check` method of ArchUnit, not AssertJ.

   Test: `architecture_checks_should_not_use_assertj`
