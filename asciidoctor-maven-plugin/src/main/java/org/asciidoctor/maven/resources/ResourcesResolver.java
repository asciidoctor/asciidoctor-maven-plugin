package org.asciidoctor.maven.resources;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.asciidoctor.maven.model.Resource;

import static org.asciidoctor.maven.commons.StringUtils.isNotBlank;

/**
 * Resolves the resources to copy from the configured ones, without changes to the configuration.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public class ResourcesResolver {

    // docinfo snippets should not be copied
    public static final String[] IGNORED_FILE_NAMES = {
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

    private final String sourceDocumentName;
    private final List<String> sourceDocumentExtensions;

    public ResourcesResolver(String sourceDocumentName, List<String> sourceDocumentExtensions) {
        this.sourceDocumentName = sourceDocumentName;
        this.sourceDocumentExtensions = sourceDocumentExtensions;
    }

    /**
     * Provides the resources to copy to the output directory.
     * If no resources are configured, everything in the source directory is copied.
     * AsciiDoc documents, docinfo files, and internal files and folders are excluded by default.
     *
     * @param configuredResources Resources set by the user, can be null or empty.
     * @param sourceDirectory     Directory to use when no resources are configured.
     * @return Resources to copy.
     */
    public List<Resource> resolve(List<Resource> configuredResources, File sourceDirectory) {
        final List<Resource> resources = configuredResources == null || configuredResources.isEmpty()
            ? List.of(sourceDirectoryResource(sourceDirectory))
            : configuredResources;

        return resources.stream()
            .map(this::copyWithDefaultExcludes)
            .collect(Collectors.toList());
    }

    /**
     * Provides a copy of a resource that also excludes the files that must not be in the output directory:
     * AsciiDoc documents, docinfo files, and internal files and folders.
     * To copy some of these files, set the default exclude pattern as an include, for example <code>**&#47;*.adoc</code>.
     *
     * @param resource Resource set by the user.
     * @return Copy of the resource with the default excludes.
     */
    public Resource copyWithDefaultExcludes(Resource resource) {
        final List<String> excludes = new ArrayList<>(resource.getExcludes());
        sourceDocumentExtensions.forEach(extension -> excludes.add("**/*." + extension));
        // in case someone wants to include some of the default excluded files (e.g. AsciiDoc sources)
        DEFAULT_EXCLUDES.stream()
            .filter(pattern -> !resource.getIncludes().contains(pattern))
            .forEach(excludes::add);

        final Resource copy = new Resource();
        copy.setDirectory(resource.getDirectory());
        copy.setTargetPath(resource.getTargetPath());
        copy.setIncludes(new ArrayList<>(resource.getIncludes()));
        copy.setExcludes(excludes);
        return copy;
    }

    private Resource sourceDirectoryResource(File sourceDirectory) {
        final Resource resource = new Resource();
        resource.setDirectory(sourceDirectory.getAbsolutePath());
        if (isNotBlank(sourceDocumentName)) {
            resource.getExcludes().add(sourceDocumentName);
        }
        return resource;
    }
}
