package org.asciidoctor.maven.process;

import javax.inject.Named;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.apache.commons.io.FileUtils;
import org.asciidoctor.maven.AsciidoctorMojo;
import org.asciidoctor.maven.model.Resource;
import org.asciidoctor.maven.resources.ResourcesResolver;
import org.codehaus.plexus.util.DirectoryScanner;


/**
 * {@link ResourcesProcessor} implementation that copies all valid resources from
 * a source directory to an output one.
 * <p>
 * Following resources are not valid:
 * - AsciiDoc documents: based on file extension.
 * - Asciidoctor Docinfo files.
 * - Internal files and folders: those not starting with underscore '_'.
 *
 * @since 3.0.0
 */
@Named
public class CopyResourcesProcessor implements ResourcesProcessor {

    /*
     * (non-Javadoc)
     *
     * @see
     * org.asciidoctor.maven.process.ResourcesProcessor#process(File sourceRootDirectory, File outputRootDirectory, AsciidoctorMojo configuration)
     */
    @Override
    public void process(File sourceRootDirectory, File outputRootDirectory, AsciidoctorMojo configuration) {
        final List<Resource> finalResources = new ResourcesResolver(configuration.getSourceDocumentName(), configuration.getSourceDocumentExtensions())
            .resolve(configuration.getResources(), sourceRootDirectory);
        copyResources(finalResources, outputRootDirectory, configuration);
    }

    /**
     * Copies the resources defined in the 'resources' attribute.
     *
     * @param resources       Collection of {@link Resource} defining what resources to {@code outputDirectory}.
     * @param outputDirectory Directory where to copy resources.
     * @param configuration   Project configuration
     */
    private void copyResources(List<Resource> resources, File outputDirectory, AsciidoctorMojo configuration) {

        resources.stream()
            .map(resource -> {
                final File candidate = new File(resource.getDirectory());
                final File sourceDir = candidate.isAbsolute() ? candidate : new File(configuration.getProjectDirectory(), resource.getDirectory());

                final Resource sanitizedResource = new Resource();
                sanitizedResource.setDirectory(sourceDir.getAbsolutePath());
                sanitizedResource.setTargetPath(resource.getTargetPath());
                sanitizedResource.setIncludes(resource.getIncludes());
                sanitizedResource.setExcludes(resource.getExcludes());
                return sanitizedResource;
            })
            .filter(resource -> new File(resource.getDirectory()).exists())
            .forEach(resource -> {
                DirectoryScanner directoryScanner = new DirectoryScanner();
                directoryScanner.setBasedir(resource.getDirectory());

                if (resource.getIncludes().isEmpty())
                    directoryScanner.setIncludes(new String[]{"**/*.*", "**/*"});
                else
                    directoryScanner.setIncludes(resource.getIncludes().toArray(new String[0]));

                directoryScanner.setExcludes(resource.getExcludes().toArray(new String[0]));
                directoryScanner.setFollowSymlinks(false);
                directoryScanner.scan();

                for (String includedFile : directoryScanner.getIncludedFiles()) {
                    File source = new File(directoryScanner.getBasedir(), includedFile);
                    copyFileToDirectory(source, resource, outputDirectory);
                }
            });
    }


    private void copyFileToDirectory(File source, Resource resource, File outputDirectory) {
        try {
            final File target = resource.getTargetPath() == null
                ? outputDirectory
                : composeTargetPath(resource, outputDirectory);

            Path sourceDirectoryPath = new File(resource.getDirectory()).toPath();
            Path sourcePath = source.toPath();
            Path relativize = sourceDirectoryPath.relativize(sourcePath);

            if (relativize.getParent() == null) {
                FileUtils.copyFileToDirectory(source, target);
            } else {
                Path realTarget = target.toPath().resolve(relativize.getParent());
                File realTargetFile = realTarget.toFile();
                FileUtils.forceMkdir(realTargetFile);
                FileUtils.copyFileToDirectory(source, realTargetFile);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static File composeTargetPath(Resource resource, File outputDirectory) {
        final File targetFile = new File(resource.getTargetPath());
        return targetFile.isAbsolute()
            ? targetFile
            : new File(outputDirectory, resource.getTargetPath());
    }
}
