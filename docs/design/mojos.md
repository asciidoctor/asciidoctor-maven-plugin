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
- The mojos use package-private methods, for example `AsciidoctorMojo.createResourcesConfiguration`.

Test: `mojos_should_reside_in_the_root_package`

Do not add other classes to this package.
The only exception is `AsciidoctorMaven`, which contains the prefix that the parameters of the mojos share.

Test: `root_package_should_only_contain_mojos`

## Mojos are only input data

The mojos read the Maven parameters, and they are only input data: never modify the values of a mojo.
Make a copy or a transformation of a value before you pass it to a different class.

Test: `mojo_parameters_should_only_be_set_by_their_setters`

## Only Maven calls the setters

Do not call the setters of the parameters from the code of the plugin.

Test: `mojo_parameter_setters_should_not_be_called`

## Mojos handle the Maven exceptions

Do not let the Maven exceptions go to other classes.
If a mojo gives a lambda to another class, for example a `Runnable`, the mojo catches the Maven exceptions inside the lambda.
