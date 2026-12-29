package org.asciidoctor.maven.conversion;

import javax.inject.Singleton;
import java.io.File;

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
     * Creates an OptionsBuilder instance with the options defined in the configuration.
     *
     * @param optionsConfiguration    values that define the options.
     * @param attributesConfiguration values that define the attributes.
     * @return initialized optionsBuilder.
     */
    public OptionsBuilder create(OptionsConfiguration optionsConfiguration, AttributesConfiguration attributesConfiguration) {

        final OptionsBuilder optionsBuilder = Options.builder()
            .backend(optionsConfiguration.backend())
            .safe(SafeMode.UNSAFE)
            .standalone(optionsConfiguration.standalone())
            .mkDirs(true);

        if (!isBlank(optionsConfiguration.eruby()))
            optionsBuilder.eruby(optionsConfiguration.eruby());

        if (optionsConfiguration.sourcemap())
            optionsBuilder.option(Options.SOURCEMAP, true);

        if (optionsConfiguration.catalogAssets())
            optionsBuilder.option(Options.CATALOG_ASSETS, true);

        if (!optionsConfiguration.templateCache())
            optionsBuilder.option(Options.TEMPLATE_CACHE, false);

        if (optionsConfiguration.doctype() != null)
            optionsBuilder.docType(optionsConfiguration.doctype());

        if (optionsConfiguration.templateEngine() != null)
            optionsBuilder.templateEngine(optionsConfiguration.templateEngine());

        if (!optionsConfiguration.templateDirs().isEmpty())
            optionsBuilder.templateDirs(optionsConfiguration.templateDirs().toArray(new File[]{}));

        final Attributes attributes = createAttributes(attributesConfiguration);
        return optionsBuilder.attributes(attributes);
    }

    /**
     * Creates an AttributesBuilder instance with the attributes defined in the configuration.
     *
     * @param configuration values that define the attributes.
     * @return initialized {@link Attributes}.
     */
    private Attributes createAttributes(AttributesConfiguration configuration) {

        final AttributesBuilder attributesBuilder = Attributes.builder();

        if (configuration.embedAssets()) {
            attributesBuilder.linkCss(false);
            attributesBuilder.dataUri(true);
        }

        AsciidoctorHelper.addProperties(configuration.projectProperties(), attributesBuilder);
        AsciidoctorHelper.addAttributes(configuration.attributes(), attributesBuilder);

        if (isNotBlank(configuration.attributesChain())) {
            logger.info("Attributes: {}", configuration.attributesChain());
            attributesBuilder.arguments(configuration.attributesChain());
        }

        return attributesBuilder.build();
    }

}
