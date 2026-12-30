package org.asciidoctor.maven.refresh;

import java.io.File;
import java.util.List;

import org.asciidoctor.maven.sources.SourceDocumentSelector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.asciidoctor.maven.io.TestFilesHelper.createFileWithContent;
import static org.assertj.core.api.Assertions.assertThat;

class SourceDocumentsFileFilterTest {

    @TempDir
    File sourceDir;

    @Test
    void should_accept_directories_and_selected_documents() {
        final SourceDocumentsFileFilter filter = new SourceDocumentsFileFilter(sourceDir,
            new SourceDocumentSelector(List.of("guides/book.adoc"), List.of()));
        final File guides = new File(sourceDir, "guides");

        assertThat(filter.accept(createFileWithContent(guides, "book.adoc"))).isTrue();
        assertThat(filter.accept(guides)).isTrue();
        assertThat(filter.accept(createFileWithContent(guides, "chapter.adoc"))).isFalse();
        assertThat(filter.accept(createFileWithContent(sourceDir, "book.adoc"))).isFalse();
    }
}
