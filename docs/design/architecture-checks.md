# Architecture checks

Read this document before you add or change an architecture check.

An architecture check is a unit test that enforces a design rule.
The checks use [ArchUnit](https://www.archunit.org), a library that reads the compiled classes and makes sure that they obey the rules.

## When to add a check

Add a check when all these conditions are true:

- The rule is in the design documents, for example in [packages.md](packages.md), or in the test rules of [CLAUDE.md](../../CLAUDE.md#libraries).
  If it is not, add it there first.
- The rule is about the structure of the code: packages, dependencies, annotations, visibility or names.
- The result is always clear: a class obeys the rule or breaks it.
  A rule that needs an opinion, for example "packages have one responsibility", stays only in the documents.

Do not use a check to test the behavior of a class.
Write a usual unit test for that.

## Code conventions

Put the checks of `asciidoctor-maven-plugin` in the test package `org.asciidoctor.maven.architecture`.
Each design document with checks has its own test class:

| Rules in | Test class |
|---|---|
| [packages.md](packages.md) | `PackagesArchitectureTest` |
| [mojos.md](mojos.md) | `MojosArchitectureTest` |
| [CLAUDE.md](../../CLAUDE.md#libraries), for the test libraries | `TestsArchitectureTest` |

End the name of each test class with `ArchitectureTest`, and add the class to this table.

The class `PluginClasses` contains the imported classes (`CLASSES` for the main code and `TEST_CLASSES` for the tests) and the package patterns that the checks share.
`PluginClasses` has constants for the usual patterns, for example `ROOT_PACKAGE` and `SUBPACKAGES`.
In a package pattern, `*` is part of one package name, and `..` is any number of packages:

| Pattern | Packages |
|---|---|
| `org.asciidoctor.maven` | Only the root package |
| `org.asciidoctor.maven..` | The root package and all its subpackages |
| `org.asciidoctor.maven.*..` | Only the subpackages |

Write one `@Test` method for each rule, so that a failure shows which rule is broken.
In the design document, add a `Test:` line with the name of the method below the rule.
A rule without this line has no test.

Use the core library (`archunit`) with the JUnit `@Test` annotation.
Do not add `archunit-junit5`: without it, the checks do not depend on the JUnit version.

The other modules do not have checks.
To add the first check to a different module, add the `archunit` dependency with `test` scope to its POM, and use the same structure there.

## How to write a check

The [ArchUnit user guide](https://www.archunit.org/userguide/html/000_Index.html) describes all the conditions.

## Make sure that the check works

A check with an incorrect condition can pass and find nothing.
Before you commit a new check:

1. Break the rule temporarily in the main code.
   For example, add this field to a class in `sources`: `private org.asciidoctor.maven.AsciidoctorMojo mojo;`.
2. Run the checks, and see the new check fail:

   ```
   ./mvnw clean test -pl asciidoctor-maven-plugin -am -Dtest='*ArchitectureTest' -Dsurefire.failIfNoSpecifiedTests=false
   ```

3. Make sure that the message names the class that breaks the rule, and gives the reason.
4. Remove the temporary change, and see the check pass.

## Limits

ArchUnit reads bytecode, not source code.
It does not find:

- The use of constants (`static final` primitives and strings), because the compiler copies their values.
- Classes that are loaded by name with reflection.
