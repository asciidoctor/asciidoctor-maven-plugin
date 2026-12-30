package org.asciidoctor.maven.resources;

import java.io.File;
import java.util.List;

import org.asciidoctor.maven.test.TestUtils.ResourceBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ResourcesResolverTest {

    private static final File SOURCE_DIR = new File("sources");
    private static final File PROJECT_DIR = new File("project");

    @ParameterizedTest
    @NullAndEmptySource
    void should_use_source_directory_when_no_resources_are_configured(List<Resource> resources) {
        List<Resource> resolved = createResolver(List.of(new File(SOURCE_DIR, "docs/index.special")), resources).resolve(SOURCE_DIR);

        assertThat(resolved).hasSize(1);
        assertThat(resolved.get(0).getDirectory()).isEqualTo(SOURCE_DIR.getAbsolutePath());
        assertThat(resolved.get(0).getIncludes()).isEmpty();
        assertThat(resolved.get(0).getExcludes()).contains("docs/index.special");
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

        List<Resource> resolved = createResolver(List.of(new File(PROJECT_DIR, "images/index.ext1"), new File(PROJECT_DIR, "styles/main.ext1")), List.of(resource)).resolve(SOURCE_DIR);

        assertThat(resolved).hasSize(1);
        Resource copy = resolved.get(0);
        assertThat(copy).isNotSameAs(resource);
        assertThat(copy.getDirectory()).isEqualTo(projectPath("images"));
        assertThat(copy.getTargetPath()).isEqualTo("target");
        assertThat(copy.getIncludes()).containsExactly("**/*.jpg");
        assertThat(copy.getExcludes()).contains("**/*.png", "index.ext1").doesNotContain("main.ext1");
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

        List<Resource> resolved = createResolver(List.of(new File(PROJECT_DIR, "images/index.ext1"), new File(PROJECT_DIR, "styles/main.ext1")), List.of(images, styles)).resolve(SOURCE_DIR);

        assertThat(resolved).hasSize(2);

        Resource imagesCopy = resolved.get(0);
        assertThat(imagesCopy).isNotSameAs(images);
        assertThat(imagesCopy.getDirectory()).isEqualTo(projectPath("images"));
        assertThat(imagesCopy.getTargetPath()).isEqualTo("images-target");
        assertThat(imagesCopy.getIncludes()).containsExactly("**/*.jpg");
        assertThat(imagesCopy.getExcludes())
            .contains("**/*.png", "index.ext1")
            .doesNotContain("**/*.scss", "main.ext1");
        assertHasDefaultExcludes(imagesCopy);

        Resource stylesCopy = resolved.get(1);
        assertThat(stylesCopy).isNotSameAs(styles);
        assertThat(stylesCopy.getDirectory()).isEqualTo(projectPath("styles"));
        assertThat(stylesCopy.getTargetPath()).isEqualTo("styles-target");
        assertThat(stylesCopy.getIncludes()).containsExactly("**/*.css");
        assertThat(stylesCopy.getExcludes())
            .contains("**/*.scss", "main.ext1")
            .doesNotContain("**/*.png", "index.ext1");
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
        File sourceDocument = new File(PROJECT_DIR, "docs/index.adoc");

        Resource copy = createResolver(List.of(sourceDocument), List.of(resource)).resolve(SOURCE_DIR).get(0);

        assertThat(copy.getExcludes())
            .doesNotContain("**/*.adoc", "index.adoc")
            .contains("**/*.asciidoc");
    }

    @Test
    void should_not_change_absolute_resource_directory() {
        File directory = new File("images").getAbsoluteFile();
        Resource resource = new ResourceBuilder().directory(directory.getPath()).build();

        assertThat(createResolver(List.of(), List.of(resource)).resolve(SOURCE_DIR).get(0).getDirectory()).isEqualTo(directory.getPath());
    }

    @ParameterizedTest
    @ValueSource(strings = {"src/images", "src\\images"})
    void should_resolve_relative_resource_directory_against_project_directory(String directory) {
        Resource resource = new ResourceBuilder().directory(directory).build();

        assertThat(createResolver(List.of(), List.of(resource)).resolve(SOURCE_DIR).get(0).getDirectory()).isEqualTo(projectPath("src/images"));
    }

    private static ResourcesResolver createResolver(List<File> sourceDocuments, List<Resource> resources) {
        return new ResourcesResolver(new ResourcesConfiguration(PROJECT_DIR, sourceDocuments, resources));
    }

    private static String projectPath(String path) {
        return new File(PROJECT_DIR, path).getAbsolutePath();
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
