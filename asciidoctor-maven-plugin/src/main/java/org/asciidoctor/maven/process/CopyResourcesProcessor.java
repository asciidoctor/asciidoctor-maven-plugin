package org.asciidoctor.maven.process;

import javax.inject.Named;
import java.io.File;
import java.io.IOException;
import java.util.List;

import org.asciidoctor.maven.AsciidoctorMojo;
import org.asciidoctor.maven.model.Resource;
import org.asciidoctor.maven.resources.ResourceCopier;
import org.asciidoctor.maven.resources.ResourcesResolver;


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

        final ResourceCopier resourceCopier = new ResourceCopier(configuration.getProjectDirectory(), outputRootDirectory);
        try {
            for (Resource resource : finalResources) {
                resourceCopier.copy(resource);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
