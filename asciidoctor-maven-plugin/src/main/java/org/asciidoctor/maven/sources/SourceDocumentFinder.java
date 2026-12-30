package org.asciidoctor.maven.sources;

import javax.inject.Singleton;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Finds the documents to convert in a source directory and all its subdirectories.
 *
 * @author stdll
 * @since 2.2.0
 */
@Singleton
public class SourceDocumentFinder {

    /**
     * Finds all the selected documents inside the source directory.
     *
     * @param sourceDirectory source directory
     * @param selector        rules to select the documents
     * @return the sorted list of all selected documents.
     */
    public List<File> find(Path sourceDirectory, SourceDocumentSelector selector) {
        try (Stream<Path> candidates = Files.walk(sourceDirectory)) {
            return candidates
                    .filter(Files::isRegularFile)
                    .filter(path -> selector.isSelected(sourceDirectory.relativize(path)))
                    .map(Path::toFile)
                    .sorted()
                    .collect(Collectors.toList());
        } catch (IOException e) {
            return Collections.emptyList();
        }
    }
}
