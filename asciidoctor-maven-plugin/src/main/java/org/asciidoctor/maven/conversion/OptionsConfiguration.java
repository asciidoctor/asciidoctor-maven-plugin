package org.asciidoctor.maven.conversion;

import java.io.File;
import java.util.List;

/**
 * Contains the configured values that define the options of a conversion.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public record OptionsConfiguration(
    String backend,
    String doctype,
    String eruby,
    boolean standalone,
    boolean sourcemap,
    boolean catalogAssets,
    List<File> templateDirs,
    String templateEngine,
    boolean templateCache) {
}
