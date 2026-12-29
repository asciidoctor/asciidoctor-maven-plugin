# Packages

Read this document before you add or move a class, or add a dependency between packages.

> [!NOTE]
> This document is only about `asciidoctor-maven-plugin`, the module with the Maven mojos.
> Review this document when working on site modules.

## Dependencies go in one direction

The mojos (`org.asciidoctor.maven`) are the entry point.
They create the other classes and call them.
The other packages do not know the mojos.
An [architecture check](architecture-checks.md) enforces this rule.

NOTE: Relationships below are WIP and must be updated in future refactors.

Any package can depend on `commons`.
The table shows the other permitted dependencies:

| Package | Can depend on |
|---|---|
| `org.asciidoctor.maven` (mojos) | All the packages |
| `refresh` | `sources`, `resources` |
| `sources` | No other package of the plugin |
| `resources` | No other package of the plugin |
| `extensions` | No other package of the plugin |
| `http` | No other package of the plugin |

An architecture check enforces these dependencies.
If you change them or add a package, update `PackagesArchitectureTest` in the same change.

## The mojos connect Maven with the other classes

The mojos read the Maven parameters, and they handle the Maven exceptions.
The other packages do not throw, catch or declare any Maven exceptions (`org.apache.maven`), checked or unchecked.
If a mojo gives a lambda to another class, for example a `Runnable`, the mojo catches the Maven exceptions inside the lambda.
An [architecture check](architecture-checks.md) enforces this rule for the code of the other packages.

All the mojos must stay in the package `org.asciidoctor.maven`.
Do not move a mojo to a different package, and add each new mojo to this one.
An [architecture check](architecture-checks.md) enforces this rule, for these reasons:

- The rules in the table use the package to identify the mojos.
- The mojos use package-private methods, for example `AsciidoctorJFactory.create` and `AsciidoctorMojo.createResourcesConfiguration`.

## Packages define whole features

A package contains all the classes of its feature:

- The classes that Maven maps to elements of the configuration, for example `Resource` in `resources` and `ExtensionConfiguration` in `extensions`.
- The classes that are necessary for the implementation of the feature, for example `ResourcesResolver` and `CopyResourcesProcessor` in `resources`.

Do not make a package for only one type of class, for example a package with only configuration classes.

## Each package has clear entry points

The entry points of a package are the few classes that expose its functionality.
The other packages use only the entry points, and do not need to know how the package works.

For example, `AsciidoctorHttpServer` is the entry point of `http`: the mojo only starts and stops the server.
`AsciidoctorHttpHandler` is an internal class, so it is package-private.

- Make only the entry points and the types that they use `public`, and [keep the other classes package-private](classes.md#keep-the-visibility-low).
- If a different package needs an internal class, first check if an entry point can expose that functionality.

## The layers are not independent

We can see two layers in the code: the Maven layer (the mojos and the types that Maven maps), and the implementation services.
For now, we do not aim for independence between these layers.
An implementation service can use a type that Maven maps, for example `ResourcesResolver` uses `Resource`.
Do not add a second type or a conversion only to separate the layers.

The services can use the mapped types, but [not the mojos](#dependencies-go-in-one-direction).

## Each package has one responsibility

The `package-info.java` file of each package describes its responsibility.
Keep the classes of a package cohesive:

- Before you add or move a class, read the `package-info.java` file of the package.
  The class must agree with the responsibility in it.
- If a class does not agree with it, put the class in a different package.
  Do not make the description wider only to include the class.
- If you add a package, add its `package-info.java` file with its responsibility.
- If you change the responsibility of a package, update its `package-info.java` file in the same change.
