# Plan: Support the line separator (`<hr>`) in the parser module

Issue: [#946](https://github.com/asciidoctor/asciidoctor-maven-plugin/issues/946)

## Goal

`asciidoctor-parser-doxia-module` must write a horizontal rule (`<hr>`) for an AsciiDoc thematic break.
The issue asks for the `---` separator, as shown in the
[Fluido skin sample](https://maven.apache.org/skins/maven-fluido-skin/sample.html).

## Analysis

### Current behaviour

`NodeSinker` has no processor for the `thematic_break` node.
Thus, `NoOpNodeProcessor` gets the node.
It logs `Fallback behaviour for node: thematic_break` and writes no output, because the node has no child blocks.

### Syntax

Asciidoctor (2.0.26, in AsciidoctorJ 3.0.1) makes the same `thematic_break` node for these forms:

- The AsciiDoc form: `'''`.
- The Markdown forms: `---`, `- - -`, `***` and `* * *`.

These are the forms in the
[Asciidoctor documentation about breaks](https://docs.asciidoctor.org/asciidoc/latest/blocks/breaks/).

The module gets the AST from Asciidoctor.
Thus, one processor supports all these forms, and no change to the parsing is necessary.

A break line usually needs an empty line before it.
Without that line, Asciidoctor can read it as part of the block before it.

### Output

The Doxia `Sink` API has the `horizontalRule()` method.
Use this method, not `rawText("<hr>")`.
The expected HTML is `<hr />`. Confirm this with the unit test.

### Other module

`asciidoctor-converter-doxia-module` uses the Asciidoctor HTML5 converter, which already writes `<hr/>`.
No change to the production code is necessary in that module.
A unit test (`should_convert_thematic_break` in `AsciidoctorConverterDoxiaParserTest`)
and the `maven-site-plugin` integration test validate this behaviour.

## Changes

All paths in steps 1 to 3 are relative to `asciidoctor-parser-doxia-module/`.
All Java paths are in the package `org.asciidoctor.maven.site.parser`.

### 1. Add the processor

New file: `src/main/java/org/asciidoctor/maven/site/parser/processors/ThematicBreakNodeProcessor.java`.

- Extend `AbstractSinkNodeProcessor` and implement `NodeProcessor`.
- Supply the `(Sink, NodeSinker)` constructor. `TestNodeProcessorFactory` needs it.
- `applies`: return `"thematic_break".equals(node.getNodeName())`.
- `process`: call `getSink().horizontalRule()`.
- Do not add JavaDoc comments.

### 2. Register the processor

In `NodeSinker.java`, add `new ThematicBreakNodeProcessor(sink, this)` to the list, after `TableNodeProcessor`.

### 3. Add the tests

Write the tests first. Make sure that they fail before you do steps 1 and 2.
The new unit test does not compile until the processor class exists.

**Unit test**: new file `src/test/java/org/asciidoctor/maven/site/parser/processors/ThematicBreakNodeProcessorTest.java`.

- Use `@NodeProcessorTest(ThematicBreakNodeProcessor.class)`, as in `ParagraphNodeProcessorTest`.
- Find the node with the context `:thematic_break`.
- Use a parameterized test for `'''`, `---`, `- - -`, `***` and `* * *`.
- Make sure that the output is `<hr />`.

**Registration test**: in `NodeSinkerTest.java`, add `should_process_thematic_break_node`.
Use `mockNode("thematic_break")`, and make sure that the sink output is not blank.

**Integration test**:

- In `src/it/maven-site-plugin/src/site/asciidoc/sample.adoc`, add a `=== Thematic break` section at the end.
  Put a `---` line between two paragraphs, with empty lines around it.
- In `src/it/maven-site-plugin/validate.groovy`, assert the section title.
  Then assert the full sequence: first paragraph, `<hr />`, second paragraph.

Do not search for `<hr />` only.
The page layout of the skin can contain other `<hr>` elements, which can make the test pass incorrectly.

### 4. Update the documentation

- `docs/modules/site-integration/pages/parser-module-setup-and-configuration.adoc`:
  in "Supported AsciiDoc elements", add "Thematic breaks (horizontal rules)".
- `CHANGELOG.adoc`: in "Unreleased", add an `Improvements (Site Modules)::` entry:
  "Add support for thematic breaks (`<hr>`) in asciidoctor-parser-doxia-module (#946)".

## Out of scope

- Page breaks (`<<<`). Asciidoctor makes a different node (`page_break`) for them.
- Roles and other attributes on a thematic break. The other simple processors, such as the paragraph processor, do not copy them.

## Validation

1. Create a branch with the name `issue-946-<description>`.
2. Run the full test suite:

   ```
   ./mvnw clean verify -Prun-its
   ```

3. Open `target/site/sample.html` from the integration test of the parser module.
   Make sure that the rule shows correctly in the skin.
4. If you push the branch, push it to `origin` only.

## Acceptance criteria

- Each of the tested forms writes one `<hr />` in the generated site.
- The build log does not show `Fallback behaviour for node: thematic_break`.
- The new tests and the full test suite pass.
- The documentation and the changelog include the new feature.
