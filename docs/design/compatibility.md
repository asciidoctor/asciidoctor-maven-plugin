# Compatibility

Read this document before you change a goal, a parameter, an option of the site modules, the output or a `public` class.

## The API is what users configure

Users configure `asciidoctor-maven-plugin` and the site modules in the POM or in the command line.
They are not expected to extend them with Java code.
The Java classes are internal, also when they are `public`, and you can change them in any version.

| Module | API |
|---|---|
| `asciidoctor-maven-plugin` | The goals and their parameters |
| `asciidoctor-converter-doxia-module` and `asciidoctor-parser-doxia-module` | The name of the module, the options in the `<asciidoc>` element, the source directory and the file extensions |

## Versions strictly follow semantic versioning

The project strictly follows [Semantic Versioning](https://semver.org), applied to this API:

| Version | Changes | Examples |
|---|---|---|
| Major | Breaking changes | Remove or rename a goal, a parameter or an option of `<asciidoc>`, change a default value, increase the minimal Java version |
| Minor | New features that do not break the configuration of the users | Add a new option to a mojo of `asciidoctor-maven-plugin`, or to the `<asciidoc>` section of the site modules |
| Patch | Bug fixes that do not break the configuration of the users | Attributes not being passed to converter |

- Never make a breaking change in a minor or patch version.
- If possible, deprecate a goal or a parameter in a minor version before you remove it in a major version.
  This is good to have, but it is not mandatory.

## Supported versions of the build tools

The removal of support for an older version of Apache Maven or `maven-site-plugin` is not a breaking change:

- **`asciidoctor-maven-plugin`:** it must support the newest release of Apache Maven that is at least 12 months old, and all the later ones.
  Compatibility with older versions is not mandatory.
- **Site modules:** the latest version must be compatible with the latest version of `maven-site-plugin`.
  Compatibility with older versions is good to have, but it is not mandatory.

When the supported versions change, add the change to the changelog and update the compatibility matrix:

- `asciidoctor-maven-plugin`: `docs/modules/plugin/pages/compatibility-matrix.adoc`
- Site modules: `docs/modules/site-integration/pages/compatibility-matrix.adoc`

## Site modules

- Keep the options of the `<asciidoc>` element the same in the two modules, so that users can change from one to the other.
  The exception is `templateDirs`: `asciidoctor-parser-doxia-module` has its own converter and does not support templates.
- `asciidoctor-parser-doxia-module` is in beta, so its HTML output can change in a minor version.
  Its configuration follows the same rules as the other modules.

## Tell the users about the changes

- Add each change that affects users to the changelog.
- Add each breaking change also to the migration guide of the major version.
