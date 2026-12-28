# Architecture checks

Read this document before you add or change an architecture check.

An architecture check is a unit test that enforces a design rule.
The checks use [ArchUnit](https://www.archunit.org), a library that reads the compiled classes and makes sure that they obey the rules.

## When to add a check

Add a check when all these conditions are true:

- The rule is in the design documents, for example in [packages.md](packages.md).
  If it is not, add it there first.
- The rule is about the structure of the code: packages, dependencies, annotations, visibility or names.
- The result is always clear: a class obeys the rule or breaks it.
  A rule that needs an opinion, for example "each package has one responsibility", stays only in the documents.

Do not use a check to test the behavior of a class.
Write a usual unit test for that.

## Where to put it

Put the checks of `asciidoctor-maven-plugin` in the test package `org.asciidoctor.maven.architecture`.
Each design document has its own test class:

| Rules in | Test class |
|---|---|
| [packages.md](packages.md) | `PackagesArchitectureTest` |
| [classes.md](classes.md) | `ClassesArchitectureTest` |

If you add a test class, end its name with `ArchitectureTest`, and add it to this table.
The class `PluginClasses` contains the imported classes and the package patterns that the checks share.

Write one `@Test` method for each rule, so that a failure shows which rule is broken.

Use the core library (`archunit`) with the JUnit `@Test` annotation.
Do not add `archunit-junit5`: without it, the checks do not depend on the JUnit version.

The other modules do not have checks.
To add the first check to a different module, add the `archunit` dependency with `test` scope to its POM, and use the same structure there.

## How to write a check

1. Import the classes.
   `PluginClasses` does this one time, in the `CLASSES` constant, and all the checks use it.
   The constant does not include the test classes, but it includes the classes of `asciidoctor-maven-commons`, because they are also in `org.asciidoctor.maven`.
2. Select the classes with `classes()` or `noClasses()`, and `that()`.
3. Set the condition with `should()`.
4. Give the reason with `because`.
   The failure message shows it, so write why the rule exists, and do not repeat the condition.
5. Run the rule with `check(CLASSES)`.

```java
@Test
void subpackages_should_not_depend_on_mojos() {
    noClasses()
        .that().resideInAPackage(SUBPACKAGES)
        .should().dependOnClassesThat().areAnnotatedWith(Mojo.class)
        .because("the mojos are the entry point, and the other packages must not know them")
        .check(CLASSES);
}
```

`PluginClasses` has constants for the usual patterns, for example `ROOT_PACKAGE` and `SUBPACKAGES`.
In a package pattern, `*` is part of one package name, and `..` is any number of packages:

| Pattern | Packages |
|---|---|
| `org.asciidoctor.maven` | Only the root package |
| `org.asciidoctor.maven..` | The root package and all its subpackages |
| `org.asciidoctor.maven.*..` | Only the subpackages |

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
