package org.asciidoctor.maven.conversion;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class AsciidoctorOptionsFactoryTest {

    private final ConfigurationBuilder configuration = new ConfigurationBuilder();

    @Test
    void should_create_options_with_default_values() {
        Map<String, Object> options = createOptions();

        assertThat(options).containsOnly(
            entry(Options.BACKEND, "html5"),
            entry(Options.SAFE, SafeMode.UNSAFE.getLevel()),
            entry(Options.STANDALONE, true),
            entry(Options.MKDIRS, true),
            entry(Options.ATTRIBUTES, Map.of()));
    }

    @Nested
    class OptionValues {

        @Test
        void should_set_backend() {
            configuration.backend = "docbook5";

            assertThat(createOptions()).containsEntry(Options.BACKEND, "docbook5");
        }

        @Test
        void should_disable_standalone() {
            configuration.standalone = false;

            assertThat(createOptions()).containsEntry(Options.STANDALONE, false);
        }

        @Test
        void should_set_doctype() {
            configuration.doctype = "book";

            assertThat(createOptions()).containsEntry(Options.DOCTYPE, "book");
        }

        @Test
        void should_set_eruby() {
            configuration.eruby = "erubis";

            assertThat(createOptions()).containsEntry(Options.ERUBY, "erubis");
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = " ")
        void should_not_set_eruby_when_it_is_blank(String eruby) {
            configuration.eruby = eruby;

            assertThat(createOptions()).doesNotContainKey(Options.ERUBY);
        }

        @Test
        void should_enable_sourcemap() {
            configuration.sourcemap = true;

            assertThat(createOptions()).containsEntry(Options.SOURCEMAP, true);
        }

        @Test
        void should_enable_catalog_assets() {
            configuration.catalogAssets = true;

            assertThat(createOptions()).containsEntry(Options.CATALOG_ASSETS, true);
        }

        @Test
        void should_disable_template_cache() {
            configuration.templateCache = false;

            assertThat(createOptions()).containsEntry(Options.TEMPLATE_CACHE, false);
        }

        @Test
        void should_set_template_engine() {
            configuration.templateEngine = "slim";

            assertThat(createOptions()).containsEntry(Options.TEMPLATE_ENGINE, "slim");
        }

        @Test
        void should_set_template_dirs() {
            File first = new File("templates-1");
            File second = new File("templates-2");
            configuration.templateDirs = List.of(first, second);

            assertThat(createOptions())
                .containsEntry(Options.TEMPLATE_DIRS, List.of(first.getAbsolutePath(), second.getAbsolutePath()));
        }
    }

    @Nested
    class AttributeValues {

        @Test
        void should_embed_assets() {
            configuration.embedAssets = true;

            assertThat(createAttributes()).containsOnly(entry("linkcss", null), entry("data-uri", ""));
        }

        @Test
        void should_add_attributes() {
            configuration.attributes.put("toc", "left");

            assertThat(createAttributes()).containsOnly(entry("toc", "left"));
        }

        @Test
        void should_add_attribute_with_null_value_as_empty() {
            configuration.attributes.put("toc", null);

            assertThat(createAttributes()).containsOnly(entry("toc", ""));
        }

        @Test
        void should_add_project_properties_with_dashes_in_place_of_dots() {
            configuration.projectProperties.setProperty("my.property", "value");

            assertThat(createAttributes()).containsOnly(entry("my-property", "value"));
        }

        @Test
        void should_accept_null_project_properties() {
            configuration.projectProperties = null;

            assertThat(createAttributes()).isEmpty();
        }

        @Test
        void should_add_attributes_chain() {
            configuration.attributesChain = "toc=left icons=font";

            assertThat(createAttributes()).containsOnly(entry("toc", "left"), entry("icons", "font"));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = " ")
        void should_ignore_blank_attributes_chain(String attributesChain) {
            configuration.attributesChain = attributesChain;

            assertThat(createAttributes()).isEmpty();
        }
    }

    @Nested
    class AttributesOrder {

        @Test
        void project_properties_should_replace_embed_assets() {
            configuration.embedAssets = true;
            configuration.projectProperties.setProperty("data-uri", "from-properties");

            assertThat(createAttributes()).containsEntry("data-uri", "from-properties");
        }

        @Test
        void attributes_should_replace_project_properties() {
            configuration.projectProperties.setProperty("name", "from-properties");
            configuration.attributes.put("name", "from-attributes");

            assertThat(createAttributes()).containsOnly(entry("name", "from-attributes"));
        }

        @Test
        void attributes_chain_should_replace_attributes() {
            configuration.projectProperties.setProperty("name", "from-properties");
            configuration.attributes.put("name", "from-attributes");
            configuration.attributesChain = "name=from-chain";

            assertThat(createAttributes()).containsOnly(entry("name", "from-chain"));
        }
    }

    private Map<String, Object> createOptions() {
        return new AsciidoctorOptionsFactory().create(configuration.buildOptions(), configuration.buildAttributes()).build().map();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> createAttributes() {
        return (Map<String, Object>) createOptions().get(Options.ATTRIBUTES);
    }

    // Starts with the default values of the mojo parameters
    private static class ConfigurationBuilder {
        private String backend = "html5";
        private String doctype;
        private String eruby;
        private boolean standalone = true;
        private boolean sourcemap;
        private boolean catalogAssets;
        private List<File> templateDirs = List.of();
        private String templateEngine;
        private boolean templateCache = true;
        private boolean embedAssets;
        private final Map<String, Object> attributes = new HashMap<>();
        private String attributesChain;
        private Properties projectProperties = new Properties();

        private OptionsConfiguration buildOptions() {
            return new OptionsConfiguration(backend, doctype, eruby, standalone, sourcemap, catalogAssets,
                templateDirs, templateEngine, templateCache);
        }

        private AttributesConfiguration buildAttributes() {
            return new AttributesConfiguration(embedAssets, attributes, attributesChain, projectProperties);
        }
    }
}
