package org.asciidoctor.maven;

import javax.inject.Singleton;
import java.io.File;

import org.apache.maven.project.MavenProject;
import org.asciidoctor.Attributes;
import org.asciidoctor.AttributesBuilder;
import org.asciidoctor.Options;
import org.asciidoctor.OptionsBuilder;
import org.asciidoctor.SafeMode;
import org.asciidoctor.maven.commons.AsciidoctorHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.asciidoctor.maven.commons.StringUtils.isBlank;
import static org.asciidoctor.maven.commons.StringUtils.isNotBlank;

/**
 * Creates an {@link OptionsBuilder} instance taking into consideration the project's
 * configurations to be used or further customized.
 * The instance also contains initialized {@link Attributes}.
 *
 * @author abelsromero
 * @since 3.1.1
 */
@Singleton
public class AsciidoctorOptionsFactory {

    private static final Logger logger = LoggerFactory.getLogger(AsciidoctorOptionsFactory.class);

    /**
     * Creates an AttributesBuilder instance with the attributes defined in the configuration.
     *
     * @param configuration AsciidoctorMojo containing conversion configuration.
     * @param mavenProject  Current {@link MavenProject} instance.
     * @return initialized {@link Attributes}.
     */
    private Attributes createAttributes(AsciidoctorMojo configuration, MavenProject mavenProject) {

        final AttributesBuilder attributesBuilder = Attributes.builder();

        if (configuration.embedAssets) {
            attributesBuilder.linkCss(false);
            attributesBuilder.dataUri(true);
        }

        AsciidoctorHelper.addProperties(mavenProject.getProperties(), attributesBuilder);
        AsciidoctorHelper.addAttributes(configuration.attributes, attributesBuilder);

        if (isNotBlank(configuration.attributesChain)) {
            logger.info("Attributes: {}", configuration.attributesChain);
            attributesBuilder.arguments(configuration.attributesChain);
        }

        return attributesBuilder.build();
    }

    /**
     * Creates an OptionsBuilder instance with the options defined in the configuration.
     *
     * @param configuration AsciidoctorMojo containing conversion configuration.
     * @param mavenProject  Current {@link MavenProject} instance.
     * @return initialized optionsBuilder.
     */
    OptionsBuilder create(AsciidoctorMojo configuration, MavenProject mavenProject) {

        final OptionsBuilder optionsBuilder = Options.builder()
            .backend(configuration.backend)
            .safe(SafeMode.UNSAFE)
            .standalone(configuration.standalone)
            .mkDirs(true);

        if (!isBlank(configuration.eruby))
            optionsBuilder.eruby(configuration.eruby);

        if (configuration.sourcemap)
            optionsBuilder.option(Options.SOURCEMAP, true);

        if (configuration.catalogAssets)
            optionsBuilder.option(Options.CATALOG_ASSETS, true);

        if (!configuration.templateCache)
            optionsBuilder.option(Options.TEMPLATE_CACHE, false);

        if (configuration.doctype != null)
            optionsBuilder.docType(configuration.doctype);

        if (configuration.templateEngine != null)
            optionsBuilder.templateEngine(configuration.templateEngine);

        if (!configuration.templateDirs.isEmpty())
            optionsBuilder.templateDirs(configuration.templateDirs.toArray(new File[]{}));

        final Attributes attributes = createAttributes(configuration, mavenProject);
        return optionsBuilder.attributes(attributes);
    }

}
