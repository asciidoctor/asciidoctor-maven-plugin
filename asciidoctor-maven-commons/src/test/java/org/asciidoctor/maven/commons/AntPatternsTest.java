package org.asciidoctor.maven.commons;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class AntPatternsTest {

    @ParameterizedTest
    @CsvSource({
        "*.adoc,         index.adoc,            true",
        "*.adoc,         guides/index.adoc,     false",
        "**/*.adoc,      index.adoc,            true",
        "**/*.adoc,      guides/a/index.adoc,   true",
        "**/*.adoc,      guides/index.ADOC,     false",
        "guides/**,      guides/a/index.adoc,   true",
        "guides/**,      other/index.adoc,      false",
        "index.adoc,     guides/index.adoc,     false"
    })
    void should_match_path_with_pattern(String pattern, String path, boolean expected) {
        assertThat(AntPatterns.matchesAny(List.of(pattern), Path.of(path))).isEqualTo(expected);
    }

    @Test
    void should_match_when_any_pattern_matches() {
        assertThat(AntPatterns.matchesAny(List.of("*.txt", "*.adoc"), Path.of("index.adoc"))).isTrue();
    }

    @Test
    void should_not_match_without_patterns() {
        assertThat(AntPatterns.matchesAny(List.of(), Path.of("index.adoc"))).isFalse();
    }
}
