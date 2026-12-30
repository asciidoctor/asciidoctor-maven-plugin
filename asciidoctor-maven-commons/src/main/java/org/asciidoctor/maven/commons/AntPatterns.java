package org.asciidoctor.maven.commons;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

import org.codehaus.plexus.util.SelectorUtils;

/**
 * Compares paths with Ant-style patterns, in the same way on all operating systems.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public class AntPatterns {

    private static final String SEPARATOR = "/";

    private AntPatterns() {
    }

    public static boolean matchesAny(List<String> patterns, Path relativePath) {
        final String path = relativePath.toString().replace(File.separator, SEPARATOR);
        return patterns.stream()
            .anyMatch(pattern -> SelectorUtils.matchPath(pattern, path, SEPARATOR, true));
    }
}
