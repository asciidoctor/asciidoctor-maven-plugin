package org.asciidoctor.maven.refresh;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.asciidoctor.maven.resources.Resource;
import org.asciidoctor.maven.resources.ResourcesConfiguration;
import org.asciidoctor.maven.resources.ResourcesResolver;
import org.codehaus.plexus.util.DirectoryScanner;
import org.codehaus.plexus.util.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.asciidoctor.maven.commons.StringUtils.isBlank;

public class ResourceCopyFileAlterationListenerAdaptor extends AbstractFileAlterationListenerAdaptor {

    private static final Logger logger = LoggerFactory.getLogger(ResourceCopyFileAlterationListenerAdaptor.class);

    private final ResourcesConfiguration configuration;
    private final File sourceDirectory;
    private final File outputDirectory;

    public ResourceCopyFileAlterationListenerAdaptor(ResourcesConfiguration configuration, File sourceDirectory, File outputDirectory, Runnable postAction) {
        super(postAction);
        this.configuration = configuration;
        this.sourceDirectory = sourceDirectory;
        this.outputDirectory = outputDirectory;
    }

    @Override
    synchronized void processFile(File file, String actionName) {
        logger.info("Resource file {} {}", file.getAbsolutePath(), actionName);
        long timeInMillis = TimeCounter.timed(() -> {
            try {
                final List<Resource> matchingResources = findMatchingResources(file);
                if (matchingResources.isEmpty()) {
                    final String relativePath = file.getParentFile().getCanonicalPath().substring(sourceDirectory.getCanonicalPath().length());
                    final File destinationDirectory = new File(outputDirectory, relativePath);

                    FileUtils.forceMkdir(outputDirectory);
                    FileUtils.copyFileToDirectory(file, destinationDirectory);
                } else {
                    for (Resource matchingResource : matchingResources) {
                        DirectoryScanner scanner = new DirectoryScanner();
                        File basedir = new File(matchingResource.getDirectory());
                        scanner.setBasedir(basedir);
                        if (matchingResource.getIncludes().isEmpty())
                            scanner.setIncludes(new String[]{"**/**"});
                        else
                            scanner.setIncludes(matchingResource.getIncludes().toArray(new String[]{}));
                        scanner.setExcludes(matchingResource.getExcludes().toArray(new String[]{}));
                        scanner.scan();
                        if (containsFile(scanner.getIncludedFiles(), basedir, file)) {
                            final File destDir = isBlank(matchingResource.getTargetPath())
                                    ? outputDirectory
                                    : new File(outputDirectory, matchingResource.getTargetPath());
                            FileUtils.forceMkdir(destDir);
                            FileUtils.copyFileToDirectory(file, destDir);
                        }
                    }
                }

            } catch (Exception e) {
                logger.error("Could not copy file: {}", file.getAbsolutePath());
            }
        });

        logger.info("Copied resource in {}ms", timeInMillis);
    }

    private boolean containsFile(String[] includedFiles, File basedir, File file) {
        for (String includedFile : includedFiles) {
            if (equalFiles(new File(basedir, includedFile), file))
                return true;
        }
        return false;
    }

    /**
     * Provides resources that could match with a given file.
     * It does not take into consideration exclusions.
     * NOTE: The goal is to reduce the amount of file processing done, not to be 100% accurate.
     */
    private List<Resource> findMatchingResources(File file) {
        final List<Resource> resources = configuration.resources();
        if (resources == null || resources.isEmpty())
            return Collections.emptyList();

        return new ResourcesResolver(configuration).resolve(sourceDirectory).stream()
                .filter(resource -> {
                    File resourceDirectory = new File(resource.getDirectory());
                    if (resource.getIncludes().isEmpty()) {
                        return equalDirectories(resourceDirectory, file.getParentFile());
                    }
                    if (containsRecursiveIncludes(resource)) {
                        return isSubDirectory(resourceDirectory, file);
                    }
                    return false;
                })
                .collect(Collectors.toList());
    }

    private boolean equalDirectories(File dir1, File dir2) {
        return dir1.isDirectory()
                && dir2.isDirectory()
                && equalFiles(dir1, dir2);
    }

    private boolean equalFiles(File file1, File file2) {
        try {
            return file1.getCanonicalPath().equals(file2.getCanonicalPath());
        } catch (IOException e) {
            return false;
        }
    }

    private boolean containsRecursiveIncludes(Resource resource) {
        return resource.getIncludes().stream().anyMatch(include -> include.contains("**/") || include.contains("**\\"));
    }

    private boolean isSubDirectory(File parent, File file) {
        try {
            return file.getParentFile().getCanonicalPath()
                    .startsWith(parent.getCanonicalPath());
        } catch (IOException e) {
            return false;
        }
    }

}
