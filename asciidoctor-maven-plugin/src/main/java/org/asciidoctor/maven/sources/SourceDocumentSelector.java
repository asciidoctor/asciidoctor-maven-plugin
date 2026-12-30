package org.asciidoctor.maven.sources;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.asciidoctor.maven.commons.StringUtils;
import org.codehaus.plexus.util.SelectorUtils;

/**
 * Decides which files of the source directory are documents to convert.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public class SourceDocumentSelector {

    private static final String SEPARATOR = "/";

    private static final List<String> DEFAULT_INCLUDES = List.of("**/*.adoc", "**/*.ad", "**/*.asc", "**/*.asciidoc");

    private final List<String> includes;
    private final List<String> excludes;

    public SourceDocumentSelector(List<String> includes, List<String> excludes) {
        final List<String> normalizedIncludes = normalize(includes);
        this.includes = normalizedIncludes.isEmpty() ? DEFAULT_INCLUDES : normalizedIncludes;
        this.excludes = normalize(excludes);
    }

    public boolean isSelected(Path relativePath) {
        if (isInternal(relativePath))
            return false;

        final String path = relativePath.toString().replace(File.separator, SEPARATOR);
        return matchesAny(includes, path) && !matchesAny(excludes, path);
    }

    // Files and directories that start with underscore or dot
    private static boolean isInternal(Path relativePath) {
        for (Path part : relativePath) {
            final String name = part.toString();
            if (name.startsWith("_") || name.startsWith("."))
                return true;
        }
        return false;
    }

    private static boolean matchesAny(List<String> patterns, String path) {
        return patterns.stream()
            .anyMatch(pattern -> SelectorUtils.matchPath(pattern, path, SEPARATOR, true));
    }

    private static List<String> normalize(List<String> patterns) {
        return patterns.stream()
            .filter(StringUtils::isNotBlank)
            .map(pattern -> pattern.trim().replace("\\", SEPARATOR))
            // as in Ant, a directory selects all its content
            .map(pattern -> pattern.endsWith(SEPARATOR) ? pattern + "**" : pattern)
            .collect(Collectors.toUnmodifiableList());
    }
}
