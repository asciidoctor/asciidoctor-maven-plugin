# Mojos

Read this document before you add or change a mojo.

[Architecture checks](architecture-checks.md) enforce some of these rules in the unit tests.
If you change a rule, update `MojosArchitectureTest` in the same change.

The mojos connect Maven with the other classes.
[packages.md](packages.md) has the rules for the other packages.

## Mojos stay in one package

All the mojos must stay in the package `org.asciidoctor.maven`.
Do not move a mojo to a different package, and add each new mojo to this one:

- The [rules for the packages](packages.md#dependencies-go-in-one-direction) use the package to identify the mojos.
- The mojos use package-private methods, for example `AsciidoctorJFactory.create` and `AsciidoctorMojo.createResourcesConfiguration`.

## Mojos are only input data

The mojos read the Maven parameters, and they are only input data: never modify the values of a mojo.
Make a copy or a transformation of a value before you pass it to a different class.

## Only Maven calls the setters

Do not call the setters of the parameters from the code of the plugin.

## Mojos handle the Maven exceptions

Do not let the Maven exceptions go to other classes.
If a mojo gives a lambda to another class, for example a `Runnable`, the mojo catches the Maven exceptions inside the lambda.
