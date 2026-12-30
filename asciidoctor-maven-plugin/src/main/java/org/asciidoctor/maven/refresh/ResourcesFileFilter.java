package org.asciidoctor.maven.refresh;

import java.io.File;
import java.io.FileFilter;
import java.nio.file.Path;

import org.asciidoctor.maven.resources.ResourcesResolver;
import org.asciidoctor.maven.sources.SourceDocumentSelector;

/**
 * Accepts the resources of the source directory, and the directories that can contain them.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public class ResourcesFileFilter implements FileFilter {

    private final File sourceDirectory;
    private final SourceDocumentSelector selector;

    public ResourcesFileFilter(File sourceDirectory, SourceDocumentSelector selector) {
        this.sourceDirectory = sourceDirectory;
        this.selector = selector;
    }

    @Override
    public boolean accept(File file) {
        if (file.isDirectory())
            return true;

        final Path relativePath = sourceDirectory.toPath().relativize(file.toPath());
        return !selector.isSelected(relativePath) && !ResourcesResolver.isExcludedByDefault(relativePath);
    }
}
