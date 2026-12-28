package org.asciidoctor.maven.resources;

import java.io.File;

/**
 * @since 2.1.0
 */
public interface ResourcesProcessor {

    /**
     * Identifies requires resources and prepares them based on configuration.
     *
     * @param sourceRootDirectory starting directory to search resources. 'configuration' may add or modify it.
     * @param outputRootDirectory target directory to place final resources when copying is required.
     * @param configuration       configuration of the resources to process
     */
    void process(File sourceRootDirectory, File outputRootDirectory, ResourcesConfiguration configuration);

}
