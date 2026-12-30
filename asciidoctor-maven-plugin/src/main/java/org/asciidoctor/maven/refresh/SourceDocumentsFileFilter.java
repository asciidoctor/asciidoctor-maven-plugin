package org.asciidoctor.maven.refresh;

import java.io.File;
import java.io.FileFilter;

import org.asciidoctor.maven.sources.SourceDocumentSelector;

/**
 * Accepts the documents to convert, and the directories that can contain them.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public class SourceDocumentsFileFilter implements FileFilter {

    private final File sourceDirectory;
    private final SourceDocumentSelector selector;

    public SourceDocumentsFileFilter(File sourceDirectory, SourceDocumentSelector selector) {
        this.sourceDirectory = sourceDirectory;
        this.selector = selector;
    }

    @Override
    public boolean accept(File file) {
        return file.isDirectory() || selector.isSelected(sourceDirectory.toPath().relativize(file.toPath()));
    }
}
