package org.asciidoctor.maven.resources;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.codehaus.plexus.util.SelectorUtils;

/**
 * Resolves the resources to copy from the configured ones, without changes to the configuration.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public class ResourcesResolver {

    // docinfo snippets should not be copied
    static final String[] IGNORED_FILE_NAMES = {
        "docinfo.html",
        "docinfo-header.html",
        "docinfo-footer.html",
        "*-docinfo.html",
        "*-docinfo-header.html",
        "*-docinfo-footer.html",
        "docinfo.xml",
        "docinfo-header.xml",
        "docinfo-footer.xml",
        "*-docinfo.xml",
        "*-docinfo-header.xml",
        "*-docinfo-footer.xml"
    };

    private static final String[] ASCIIDOC_PATTERNS = {"**/*.adoc", "**/*.ad", "**/*.asc", "**/*.asciidoc"};

    // Files and directories beginning with underscore are ignored
    private static final String[] INTERNAL_FOLDERS_AND_FILES_PATTERNS = {
        "**/_*.*",
        "**/_*",
        "**/.*",
        "**/_*/**/*.*",
    };

    private static final List<String> DEFAULT_EXCLUDES = Stream.of(
            Stream.of(INTERNAL_FOLDERS_AND_FILES_PATTERNS),
            Stream.of(IGNORED_FILE_NAMES).map(name -> "**/" + name),
            Stream.of(ASCIIDOC_PATTERNS))
        .flatMap(patterns -> patterns)
        .collect(Collectors.toUnmodifiableList());

    private static final String SEPARATOR = "/";

    private final ResourcesConfiguration configuration;

    public ResourcesResolver(ResourcesConfiguration configuration) {
        this.configuration = configuration;
    }

    /**
     * Provides the resources to copy to the output directory.
     * If no resources are configured, everything in the source directory is copied.
     * Documents to convert, AsciiDoc documents, docinfo files, and internal files and folders are excluded by default.
     * To copy some of these files, set the default exclude pattern as an include, for example <code>**&#47;*.adoc</code>.
     *
     * @param sourceDirectory Directory to use when no resources are configured.
     * @return Copies of the resources, with absolute directories and the default excludes.
     */
    public List<Resource> resolve(File sourceDirectory) {
        final List<Resource> configuredResources = configuration.resources();
        final List<Resource> resources = configuredResources == null || configuredResources.isEmpty()
            ? List.of(sourceDirectoryResource(sourceDirectory))
            : configuredResources;

        return resources.stream()
            .map(this::applyDefaults)
            .collect(Collectors.toList());
    }

    public static boolean isExcludedByDefault(Path relativePath) {
        return matchesAny(DEFAULT_EXCLUDES.stream(), relativePath);
    }

    private static boolean matchesAny(Stream<String> patterns, Path relativePath) {
        final String path = toPattern(relativePath);
        return patterns.anyMatch(pattern -> SelectorUtils.matchPath(pattern, path, SEPARATOR, true));
    }

    private static String toPattern(Path relativePath) {
        return relativePath.toString().replace(File.separator, SEPARATOR);
    }

    private Resource applyDefaults(Resource resource) {
        final String directory = absoluteDirectory(resource.getDirectory());
        final List<String> excludes = new ArrayList<>(resource.getExcludes());
        excludes.addAll(convertedDocuments(directory));
        // in case someone wants to include some of the default excluded files (e.g. AsciiDoc sources)
        DEFAULT_EXCLUDES.stream()
            .filter(pattern -> !resource.getIncludes().contains(pattern))
            .forEach(excludes::add);

        final Resource copy = new Resource();
        copy.setDirectory(directory);
        copy.setTargetPath(resource.getTargetPath());
        copy.setIncludes(new ArrayList<>(resource.getIncludes()));
        copy.setExcludes(excludes);
        return copy;
    }

    // The default excludes already contain the documents with AsciiDoc extensions, and users can include them explicitly
    private List<String> convertedDocuments(String resourceDirectory) {
        final Path directory = Path.of(resourceDirectory).normalize();
        return configuration.sourceDocuments().stream()
            .map(document -> document.toPath().toAbsolutePath().normalize())
            .filter(document -> document.startsWith(directory))
            .map(directory::relativize)
            .filter(document -> !matchesAny(Stream.of(ASCIIDOC_PATTERNS), document))
            .map(ResourcesResolver::toPattern)
            .collect(Collectors.toList());
    }

    private String absoluteDirectory(String configuredDirectory) {
        final String directory = configuredDirectory.replace('\\', '/');
        final File candidate = new File(directory);
        final File resolved = candidate.isAbsolute() ? candidate : new File(configuration.projectDirectory(), directory);
        return resolved.getAbsolutePath();
    }

    private Resource sourceDirectoryResource(File sourceDirectory) {
        final Resource resource = new Resource();
        resource.setDirectory(sourceDirectory.getAbsolutePath());
        return resource;
    }
}
