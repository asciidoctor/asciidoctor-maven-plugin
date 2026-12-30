package org.asciidoctor.maven.sources;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SourceDocumentSelectorTest {

    @ParameterizedTest
    @ValueSource(strings = {"index.adoc", "index.ad", "index.asc", "index.asciidoc", "guides/book.adoc"})
    void should_select_asciidoc_extensions_by_default(String path) {
        assertThat(isSelected(List.of(), List.of(), path)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"index.txt", "adoc", "image.png", "guides/image.png"})
    void should_not_select_other_files_by_default(String path) {
        assertThat(isSelected(List.of(), List.of(), path)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
        "*.adoc,           index.adoc,             true",
        "*.adoc,           guides/book.adoc,       false",
        "**/book.adoc,     book.adoc,              true",
        "**/book.adoc,     guides/java/book.adoc,  true",
        "guides/book.adoc, guides/book.adoc,       true",
        "guides/book.adoc, book.adoc,              false",
        "guides\\book.adoc, guides/book.adoc,      true",
        "guides/**,        guides/java/notes.txt,  true",
        "guides/,          guides/java/notes.txt,  true",
        "**/*.txt,         index.adoc,             false",
        "chapter-?.adoc,   chapter-1.adoc,         true",
        "chapter-?.adoc,   chapter-10.adoc,        false"
    })
    void should_select_files_that_match_the_includes(String include, String path, boolean expected) {
        assertThat(isSelected(List.of(include), List.of(), path)).isEqualTo(expected);
    }

    @Test
    void should_select_files_that_match_any_include() {
        final List<String> includes = List.of("index.adoc", " **/*.txt ");

        assertThat(isSelected(includes, List.of(), "index.adoc")).isTrue();
        assertThat(isSelected(includes, List.of(), "guides/notes.txt")).isTrue();
        assertThat(isSelected(includes, List.of(), "other.adoc")).isFalse();
    }

    @Test
    void should_not_select_excluded_files() {
        final List<String> excludes = List.of("drafts/**", "**/old-*.adoc");

        assertThat(isSelected(List.of(), excludes, "index.adoc")).isTrue();
        assertThat(isSelected(List.of(), excludes, "drafts/index.adoc")).isFalse();
        assertThat(isSelected(List.of(), excludes, "guides/old-book.adoc")).isFalse();
        assertThat(isSelected(List.of("drafts/index.adoc"), excludes, "drafts/index.adoc")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"_part.adoc", ".hidden.adoc", "_parts/part.adoc", "guides/.hidden/part.adoc"})
    void should_never_select_internal_files(String path) {
        assertThat(isSelected(List.of("**", path), List.of(), path)).isFalse();
    }

    private static boolean isSelected(List<String> includes, List<String> excludes, String path) {
        return new SourceDocumentSelector(includes, excludes).isSelected(Path.of(path));
    }
}
