package org.asciidoctor.maven.resources;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Predicate;

import org.apache.commons.io.FileUtils;
import org.asciidoctor.maven.model.Resource;
import org.codehaus.plexus.util.DirectoryScanner;

/**
 * Copies the files of a {@link Resource} to the output directory.
 *
 * @since 4.0.0
 */
public class ResourceCopier {

    private final File projectDirectory;
    private final File outputDirectory;

    /**
     * @param projectDirectory Directory to resolve relative resource directories.
     * @param outputDirectory  Directory where to copy resources.
     */
    public ResourceCopier(File projectDirectory, File outputDirectory) {
        this.projectDirectory = projectDirectory;
        this.outputDirectory = outputDirectory;
    }

    /**
     * Copies all the files that the resource selects.
     * Nothing is copied if the resource directory does not exist.
     *
     * @param resource Resource to copy.
     * @throws IOException if a file cannot be copied.
     */
    public void copy(Resource resource) throws IOException {
        copy(resource, file -> true);
    }

    /**
     * Copies one file, only if the resource selects it.
     *
     * @param resource Resource that can contain the file.
     * @param file     File to copy.
     * @throws IOException if the file cannot be copied.
     */
    public void copyFile(Resource resource, File file) throws IOException {
        final Path directory = resourceDirectory(resource).getCanonicalFile().toPath();
        final Path canonicalFile = file.getCanonicalFile().toPath();
        if (canonicalFile.startsWith(directory)) {
            final File relativeFile = directory.relativize(canonicalFile).toFile();
            copy(resource, relativeFile::equals);
        }
    }

    private void copy(Resource resource, Predicate<File> filter) throws IOException {
        final File directory = resourceDirectory(resource);
        if (!directory.exists())
            return;

        final DirectoryScanner directoryScanner = new DirectoryScanner();
        directoryScanner.setBasedir(directory);

        if (resource.getIncludes().isEmpty())
            directoryScanner.setIncludes(new String[]{"**/*.*", "**/*"});
        else
            directoryScanner.setIncludes(resource.getIncludes().toArray(new String[0]));

        directoryScanner.setExcludes(resource.getExcludes().toArray(new String[0]));
        directoryScanner.setFollowSymlinks(false);
        directoryScanner.scan();

        final File target = targetDirectory(resource);
        for (String includedFile : directoryScanner.getIncludedFiles()) {
            if (filter.test(new File(includedFile))) {
                FileUtils.copyFile(new File(directory, includedFile), new File(target, includedFile));
            }
        }
    }

    private File resourceDirectory(Resource resource) {
        final File candidate = new File(resource.getDirectory());
        return candidate.isAbsolute() ? candidate : new File(projectDirectory, resource.getDirectory());
    }

    private File targetDirectory(Resource resource) {
        if (resource.getTargetPath() == null)
            return outputDirectory;

        final File targetPath = new File(resource.getTargetPath());
        return targetPath.isAbsolute() ? targetPath : new File(outputDirectory, resource.getTargetPath());
    }
}
