package org.asciidoctor.maven.refresh;

import java.io.File;
import java.util.List;

import org.apache.maven.plugin.logging.Log;
import org.asciidoctor.maven.AsciidoctorRefreshMojo;
import org.asciidoctor.maven.model.Resource;
import org.asciidoctor.maven.resources.ResourceCopier;
import org.asciidoctor.maven.resources.ResourcesResolver;
import org.codehaus.plexus.util.FileUtils;


public class ResourceCopyFileAlterationListenerAdaptor extends AbstractFileAlterationListenerAdaptor {

    public ResourceCopyFileAlterationListenerAdaptor(AsciidoctorRefreshMojo mojo, Runnable postAction, Log log) {
        super(mojo, postAction, log);
    }

    @Override
    synchronized void processFile(File file, String actionName) {
        getLog().info(String.format("Resource file %s %s", file.getAbsolutePath(), actionName));
        long timeInMillis = TimeCounter.timed(() -> {
            try {
                AsciidoctorRefreshMojo mojo = getMojo();
                final File sourceDirectory = mojo.findSourceDirectory().get();
                final File outputDirectory = mojo.getOutputDirectory();

                final List<Resource> resources = mojo.getResources();
                if (resources == null || resources.isEmpty()) {
                    final String relativePath = file.getParentFile().getCanonicalPath().substring(sourceDirectory.getCanonicalPath().length());
                    final File destinationDirectory = new File(outputDirectory, relativePath);

                    FileUtils.forceMkdir(outputDirectory);
                    FileUtils.copyFileToDirectory(file, destinationDirectory);
                } else {
                    final ResourceCopier resourceCopier = new ResourceCopier(mojo.getProjectDirectory(), outputDirectory);
                    final ResourcesResolver resourcesResolver = new ResourcesResolver(mojo.getSourceDocumentName(), mojo.getSourceDocumentExtensions());
                    for (Resource resource : resourcesResolver.resolve(resources, sourceDirectory)) {
                        resourceCopier.copyFile(resource, file);
                    }
                }

            } catch (Exception e) {
                getLog().error("Could not copy file: " + file.getAbsolutePath());
            }
        });

        getLog().info("Copied resource in " + timeInMillis + "ms");
    }
}
