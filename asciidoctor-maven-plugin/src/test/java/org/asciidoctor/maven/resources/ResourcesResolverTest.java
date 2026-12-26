package org.asciidoctor.maven.resources;

import java.io.File;
import java.util.List;

import org.asciidoctor.maven.model.Resource;
import org.asciidoctor.maven.test.TestUtils.ResourceBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import static org.assertj.core.api.Assertions.assertThat;

class ResourcesResolverTest {

    private static final File SOURCE_DIR = new File("sources");

    @ParameterizedTest
    @NullAndEmptySource
    void should_use_source_directory_when_no_resources_are_configured(List<Resource> resources) {
        List<Resource> resolved = new ResourcesResolver("index.special", List.of()).resolve(resources, SOURCE_DIR);

        assertThat(resolved).hasSize(1);
        assertThat(resolved.get(0).getDirectory()).isEqualTo(SOURCE_DIR.getAbsolutePath());
        assertThat(resolved.get(0).getIncludes()).isEmpty();
        assertThat(resolved.get(0).getExcludes()).contains("index.special");
        assertHasDefaultExcludes(resolved.get(0));
    }

    @Test
    void should_return_copies_of_configured_resources() {
        Resource resource = new ResourceBuilder()
            .directory("images")
            .targetPath("target")
            .includes("**/*.jpg")
            .excludes("**/*.png")
            .build();

        List<Resource> resolved = new ResourcesResolver(null, List.of("ext1")).resolve(List.of(resource), SOURCE_DIR);

        assertThat(resolved).hasSize(1);
        Resource copy = resolved.get(0);
        assertThat(copy).isNotSameAs(resource);
        assertThat(copy.getDirectory()).isEqualTo("images");
        assertThat(copy.getTargetPath()).isEqualTo("target");
        assertThat(copy.getIncludes()).containsExactly("**/*.jpg");
        assertThat(copy.getExcludes()).contains("**/*.png", "**/*.ext1");
        assertHasDefaultExcludes(copy);
        assertThat(resource.getExcludes()).containsExactly("**/*.png");
    }

    @Test
    void should_return_copies_of_multiple_configured_resources() {
        Resource images = new ResourceBuilder()
            .directory("images")
            .targetPath("images-target")
            .includes("**/*.jpg")
            .excludes("**/*.png")
            .build();
        Resource styles = new ResourceBuilder()
            .directory("styles")
            .targetPath("styles-target")
            .includes("**/*.css")
            .excludes("**/*.scss")
            .build();

        List<Resource> resolved = new ResourcesResolver(null, List.of("ext1")).resolve(List.of(images, styles), SOURCE_DIR);

        assertThat(resolved).hasSize(2);

        Resource imagesCopy = resolved.get(0);
        assertThat(imagesCopy).isNotSameAs(images);
        assertThat(imagesCopy.getDirectory()).isEqualTo("images");
        assertThat(imagesCopy.getTargetPath()).isEqualTo("images-target");
        assertThat(imagesCopy.getIncludes()).containsExactly("**/*.jpg");
        assertThat(imagesCopy.getExcludes())
            .contains("**/*.png", "**/*.ext1")
            .doesNotContain("**/*.scss");
        assertHasDefaultExcludes(imagesCopy);

        Resource stylesCopy = resolved.get(1);
        assertThat(stylesCopy).isNotSameAs(styles);
        assertThat(stylesCopy.getDirectory()).isEqualTo("styles");
        assertThat(stylesCopy.getTargetPath()).isEqualTo("styles-target");
        assertThat(stylesCopy.getIncludes()).containsExactly("**/*.css");
        assertThat(stylesCopy.getExcludes())
            .contains("**/*.scss", "**/*.ext1")
            .doesNotContain("**/*.png");
        assertHasDefaultExcludes(stylesCopy);

        assertThat(images.getExcludes()).containsExactly("**/*.png");
        assertThat(styles.getExcludes()).containsExactly("**/*.scss");
    }

    @Test
    void should_not_exclude_default_patterns_that_are_included() {
        Resource resource = new ResourceBuilder()
            .directory("docs")
            .includes("**/*.adoc")
            .build();

        Resource copy = new ResourcesResolver(null, List.of()).copyWithDefaultExcludes(resource);

        assertThat(copy.getExcludes())
            .doesNotContain("**/*.adoc")
            .contains("**/*.asciidoc");
    }

    private static void assertHasDefaultExcludes(Resource resource) {
        assertThat(resource.getExcludes()).contains(
            // internal files and folders
            "**/_*.*", "**/_*", "**/.*", "**/_*/**/*.*",
            // docinfo files
            "**/docinfo.html", "**/docinfo-header.html", "**/docinfo-footer.html",
            "**/*-docinfo.html", "**/*-docinfo-header.html", "**/*-docinfo-footer.html",
            "**/docinfo.xml", "**/docinfo-header.xml", "**/docinfo-footer.xml",
            "**/*-docinfo.xml", "**/*-docinfo-header.xml", "**/*-docinfo-footer.xml",
            // AsciiDoc documents
            "**/*.adoc", "**/*.ad", "**/*.asc", "**/*.asciidoc");
    }
}
