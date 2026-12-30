package org.asciidoctor.maven.refresh;

import java.io.File;
import java.util.List;

import org.asciidoctor.maven.sources.SourceDocumentSelector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.asciidoctor.maven.io.TestFilesHelper.createFileWithContent;
import static org.assertj.core.api.Assertions.assertThat;

class ResourcesFileFilterTest {

    @TempDir
    File sourceDir;

    @ParameterizedTest
    @ValueSource(strings = {"image.png", "LICENSE", "notes.txt", "my.adoc.png"})
    void should_accept_resources(String name) {
        assertThat(createFilter().accept(createFileWithContent(sourceDir, name))).isTrue();
        assertThat(createFilter().accept(createFileWithContent(new File(sourceDir, "images"), name))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"index.txt", "other.adoc", "other.asciidoc", "docinfo.html", "my-docinfo-header.xml", "_image.png", ".hidden"})
    void should_not_accept_documents_docinfo_and_internal_files(String name) {
        assertThat(createFilter().accept(createFileWithContent(sourceDir, name))).isFalse();
    }

    @Test
    void should_not_accept_files_in_internal_directories() {
        assertThat(createFilter().accept(createFileWithContent(new File(sourceDir, "_parts"), "image.png"))).isFalse();
    }

    @Test
    void should_accept_directories() {
        assertThat(createFilter().accept(sourceDir)).isTrue();
    }

    private ResourcesFileFilter createFilter() {
        return new ResourcesFileFilter(sourceDir, new SourceDocumentSelector(List.of("index.txt"), List.of()));
    }
}
