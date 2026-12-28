package org.asciidoctor.maven.resources;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.apache.commons.io.FileUtils;
import org.asciidoctor.maven.test.TestUtils.ResourceBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.asciidoctor.maven.io.TestFilesHelper.createFileWithContent;
import static org.asciidoctor.maven.resources.ResourcesResolver.IGNORED_FILE_NAMES;
import static org.assertj.core.api.Assertions.assertThat;

public class CopyResourcesProcessorTest {

    @TempDir
    File sourceDir;
    @TempDir
    File outputDir;

    final CopyResourcesProcessor resourceProcessor = new CopyResourcesProcessor();


    @Test
    void should_not_fail_when_source_does_not_exist() {
        File nonExistentDir = new File(sourceDir, UUID.randomUUID().toString());
        ResourcesConfiguration config = createConfiguration();

        resourceProcessor.process(nonExistentDir, outputDir, config);

        assertThat(sourceDir).exists();
        assertThat(outputDir).exists();
        assertThat(nonExistentDir).doesNotExist();
    }

    @Test
    void should_not_fail_when_output_does_not_exist() {
        File nonExistentDir = new File(sourceDir, UUID.randomUUID().toString());
        ResourcesConfiguration config = createConfiguration();

        resourceProcessor.process(sourceDir, nonExistentDir, config);

        assertThat(sourceDir).exists();
        assertThat(outputDir).exists();
        assertThat(nonExistentDir).doesNotExist();
    }

    @Test
    void should_ignore_asciidoc_source_files() {
        final String[] fileExtensions = {"adoc", "ad", "asc", "asciidoc"};
        for (String fileExtension : fileExtensions)
            createFileWithContent(sourceDir, "source." + fileExtension);

        resourceProcessor.process(sourceDir, outputDir, createConfiguration());

        assertThat(sourceDir.listFiles()).hasSize(fileExtensions.length);
        assertThat(outputDir.listFiles()).hasSize(0);
    }

    @Test
    void should_ignore_docinfo_files() {
        for (String filename : IGNORED_FILE_NAMES) {
            if (filename.contains("*"))
                createFileWithContent(sourceDir, filename.replace("*", "source"));
            else
                createFileWithContent(sourceDir, filename);
        }

        resourceProcessor.process(sourceDir, outputDir, createConfiguration());

        assertThat(sourceDir.listFiles()).hasSize(IGNORED_FILE_NAMES.length);
        assertThat(outputDir.listFiles()).hasSize(0);
    }

    @Test
    void should_ignore_internal_files_and_folders() {
        createFileWithContent(sourceDir, "_internal.jpg");
        createFileWithContent(sourceDir, "_internal");
        createFileWithContent(sourceDir, ".hidden");
        createFileWithContent(new File(sourceDir, "_folder"), "image.jpg");
        createFileWithContent(new File(sourceDir, "_folder/sub"), "image.jpg");
        createFileWithContent(sourceDir, "image.jpg");

        resourceProcessor.process(sourceDir, outputDir, createConfiguration());

        assertThat(outputDir.list()).containsExactly("image.jpg");
    }

    @Test
    void should_ignore_sourceDocumentName() {
        final String sourceDocumentName = "my-file.special";
        ResourcesConfiguration config = createConfiguration(sourceDocumentName, List.of(), null);

        createFileWithContent(sourceDir, sourceDocumentName);

        resourceProcessor.process(sourceDir, outputDir, config);

        assertThat(outputDir.listFiles()).hasSize(0);
    }

    @Test
    void should_ignore_sourceDocumentExtensions() {
        final List<String> fileExtensions = Arrays.asList("ext1", "ext2", "exta", "extb");
        ResourcesConfiguration config = createConfiguration(null, fileExtensions, null);

        for (String fileExtension : fileExtensions)
            createFileWithContent(sourceDir, "source." + fileExtension);

        resourceProcessor.process(sourceDir, outputDir, config);

        assertThat(outputDir.listFiles()).hasSize(0);
    }

    @Test
    void should_copy_resources_in_root_source_directory() {
        createFileWithContent(sourceDir, "image.jpg");
        createFileWithContent(sourceDir, "image.gif");

        resourceProcessor.process(sourceDir, outputDir, createConfiguration());

        assertThat(outputDir.list())
                .containsExactlyInAnyOrder("image.jpg", "image.gif");
    }

    @Test
    void should_not_copy_empty_directories() throws IOException {
        FileUtils.forceMkdir(new File(sourceDir, "sub_1"));
        FileUtils.forceMkdir(new File(sourceDir, "sub_2"));
        FileUtils.forceMkdir(new File(sourceDir, "sub_1/sub_1_2"));

        resourceProcessor.process(sourceDir, outputDir, createConfiguration());

        assertThat(outputDir.list())
                .hasSize(0);
    }

    @Nested
    class WithoutResourcesSet {

        @Test
        void should_copy_resources_in_root_source_directory() {
            createFileWithContent(sourceDir, "image.jpg");
            createFileWithContent(sourceDir, "image.gif");

            resourceProcessor.process(sourceDir, outputDir, createConfiguration());

            assertThat(outputDir.list())
                    .containsExactlyInAnyOrder("image.jpg", "image.gif");
        }

        @Test
        void should_copy_resources_in_sub_directories() {
            createFileWithContent(new File(sourceDir, "sub_1"), "image.jpg");
            createFileWithContent(new File(sourceDir, "sub_2"), "image.gif");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image.bmp");

            resourceProcessor.process(sourceDir, outputDir, createConfiguration());

            assertThat(outputDir.list())
                    .containsExactlyInAnyOrder("sub_1", "sub_2");
            assertThat(new File(outputDir, "sub_1").list())
                    .containsExactlyInAnyOrder("image.jpg", "sub_1_2");
            assertThat(new File(outputDir, "sub_2").list())
                    .containsExactlyInAnyOrder("image.gif");
            assertThat(new File(outputDir, "sub_1/sub_1_2").list())
                    .containsExactlyInAnyOrder("image.bmp");
        }
    }

    @Nested
    class WithResourcesSet {

        @Test
        void should_only_copy_resources_in_single_include() {
            Resource resource = new ResourceBuilder()
                    .directory(sourceDir.getAbsolutePath())
                    .includes("**/*.txt")
                    .build();
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), Arrays.asList(resource));

            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.txt");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.ignore");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.txt");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.txt");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.ignore");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list())
                    .containsExactlyInAnyOrder("sub_1", "sub_2");
            assertThat(new File(outputDir, "sub_1").list())
                    .containsExactlyInAnyOrder("image-1.txt", "sub_1_2");
            assertThat(new File(outputDir, "sub_2").list())
                    .containsExactlyInAnyOrder("image-2.txt");
            assertThat(new File(outputDir, "sub_1/sub_1_2").list())
                    .containsExactlyInAnyOrder("image-3.txt");
        }

        @Test
        void should_only_copy_resources_with_multiple_includes() {
            Resource resource = new ResourceBuilder()
                    .directory(sourceDir.getAbsolutePath())
                    .includes("**/*.txt", "**/*.doc")
                    .build();
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), Arrays.asList(resource));

            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.txt");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.doc");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.img");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.ignore");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.txt");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.doc");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.img");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.txt");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.doc");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.img");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.ignore");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list())
                    .containsExactlyInAnyOrder("sub_1", "sub_2");
            assertThat(new File(outputDir, "sub_1").list())
                    .containsExactlyInAnyOrder("image-1.txt", "image-1.doc", "sub_1_2");
            assertThat(new File(outputDir, "sub_2").list())
                    .containsExactlyInAnyOrder("image-2.txt", "image-2.doc");
            assertThat(new File(outputDir, "sub_1/sub_1_2").list())
                    .containsExactlyInAnyOrder("image-3.txt", "image-3.doc");
        }

        @Test
        void should_only_copy_resources_in_multiple_includes() {
            Resource resource1 = new ResourceBuilder()
                    .directory(sourceDir.getAbsolutePath())
                    .includes("**/*.txt", "**/*.doc")
                    .build();
            Resource resource2 = new ResourceBuilder()
                    .directory(sourceDir.getAbsolutePath())
                    .includes("**/*.img")
                    .build();
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), Arrays.asList(resource1, resource2));

            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.txt");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.doc");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.img");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.ignore");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.txt");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.doc");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.img");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.txt");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.doc");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.img");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.ignore");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list())
                    .containsExactlyInAnyOrder("sub_1", "sub_2");
            assertThat(new File(outputDir, "sub_1").list())
                    .containsExactlyInAnyOrder("image-1.txt", "image-1.doc", "image-1.img", "sub_1_2");
            assertThat(new File(outputDir, "sub_2").list())
                    .containsExactlyInAnyOrder("image-2.txt", "image-2.doc", "image-2.img");
            assertThat(new File(outputDir, "sub_1/sub_1_2").list())
                    .containsExactlyInAnyOrder("image-3.txt", "image-3.doc", "image-3.img");
        }

        @Test
        void should_copy_resources_without_including_excluded_files() {
            Resource resource = new ResourceBuilder()
                    .directory(sourceDir.getAbsolutePath())
                    .excludes("**/*.img")
                    .build();
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), Arrays.asList(resource));

            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.img");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.txt");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.img");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.txt");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.img");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.txt");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list())
                    .containsExactlyInAnyOrder("sub_1", "sub_2");
            assertThat(new File(outputDir, "sub_1").list())
                    .containsExactlyInAnyOrder("image-1.txt", "sub_1_2");
            assertThat(new File(outputDir, "sub_2").list())
                    .containsExactlyInAnyOrder("image-2.txt");
            assertThat(new File(outputDir, "sub_1/sub_1_2").list())
                    .containsExactlyInAnyOrder("image-3.txt");
        }

        @Test
        void should_copy_resources_into_custom_relative_target_path() {
            String targetPath = UUID.randomUUID().toString();
            Resource resource = new ResourceBuilder()
                    .directory(sourceDir.getAbsolutePath())
                    .targetPath(targetPath)
                    .excludes("**/*.img")
                    .build();
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), Arrays.asList(resource));

            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.txt");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.doc");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.img");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.txt");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.doc");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.img");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.txt");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.doc");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.img");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list())
                    .hasSize(1);
            final File targetFile = new File(outputDir + "/" + targetPath);
            assertThat(targetFile.list())
                    .containsExactlyInAnyOrder("sub_1", "sub_2");
            assertThat(new File(targetFile, "sub_1").list())
                    .containsExactlyInAnyOrder("image-1.txt", "image-1.doc", "sub_1_2");
            assertThat(new File(targetFile, "sub_2").list())
                    .containsExactlyInAnyOrder("image-2.txt", "image-2.doc");
            assertThat(new File(targetFile, "sub_1/sub_1_2").list())
                    .containsExactlyInAnyOrder("image-3.txt", "image-3.doc");
        }

        @Test
        void should_copy_resources_into_custom_absolute_target_path() {
            String targetPath = outputDir.getAbsolutePath() + "/" + UUID.randomUUID();
            Resource resource = new ResourceBuilder()
                    .directory(sourceDir.getAbsolutePath())
                    .targetPath(targetPath)
                    .excludes("**/*.img")
                    .build();
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), Arrays.asList(resource));

            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.txt");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.doc");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.img");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.txt");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.doc");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.img");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.txt");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.doc");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.img");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list())
                    .hasSize(1);
            final File targetFile = new File(targetPath);
            assertThat(targetFile.list())
                    .containsExactlyInAnyOrder("sub_1", "sub_2");
            assertThat(new File(targetFile, "sub_1").list())
                    .containsExactlyInAnyOrder("image-1.txt", "image-1.doc", "sub_1_2");
            assertThat(new File(targetFile, "sub_2").list())
                    .containsExactlyInAnyOrder("image-2.txt", "image-2.doc");
            assertThat(new File(targetFile, "sub_1/sub_1_2").list())
                    .containsExactlyInAnyOrder("image-3.txt", "image-3.doc");
        }

        @ParameterizedTest
        @ValueSource(strings = {"src/images", "src\\images"})
        void should_copy_resources_from_directory_relative_to_project_directory(String directory) {
            Resource resource = new ResourceBuilder()
                    .directory(directory)
                    .build();
            ResourcesConfiguration configuration = new ResourcesConfiguration(sourceDir, null, List.of(), List.of(resource));
            createFileWithContent(new File(sourceDir, "src/images"), "image.jpg");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list()).containsExactly("image.jpg");
        }

        @Test
        void should_not_copy_any_resource() {
            List<Resource> resources = ResourceBuilder.excludeAll();
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), resources);

            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.txt");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.doc");
            createFileWithContent(new File(sourceDir, "sub_1"), "image-1.img");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.txt");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.doc");
            createFileWithContent(new File(sourceDir, "sub_2"), "image-2.img");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.txt");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.doc");
            createFileWithContent(new File(sourceDir, "sub_1/sub_1_2"), "image-3.img");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list()).hasSize(0);
        }
    }

    @Nested
    class WhenProcessingMultipleTimes {

        @Test
        void should_not_modify_configured_resources() {
            Resource resource = new ResourceBuilder()
                    .directory(sourceDir.getAbsolutePath())
                    .targetPath("target")
                    .includes("**/*.txt", "**/*.ext1")
                    .excludes("**/*.img")
                    .build();
            List<Resource> resources = new ArrayList<>(List.of(resource));
            ResourcesConfiguration configuration = createConfiguration(null, List.of("ext1"), resources);
            createFileWithContent(sourceDir, "file.txt");
            createFileWithContent(sourceDir, "file.ext1");

            resourceProcessor.process(sourceDir, outputDir, configuration);
            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(configuration.resources()).isSameAs(resources);
            assertThat(resources).containsExactly(resource);
            assertThat(resource.getDirectory()).isEqualTo(sourceDir.getAbsolutePath());
            assertThat(resource.getTargetPath()).isEqualTo("target");
            assertThat(resource.getIncludes()).containsExactly("**/*.txt", "**/*.ext1");
            assertThat(resource.getExcludes()).containsExactly("**/*.img");
            assertThat(new File(outputDir, "target").list()).containsExactly("file.txt");
        }

        @Test
        void should_not_modify_empty_resources() {
            List<Resource> resources = new ArrayList<>();
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), resources);
            createFileWithContent(sourceDir, "image.jpg");

            resourceProcessor.process(sourceDir, outputDir, configuration);
            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(configuration.resources()).isSameAs(resources);
            assertThat(resources).isEmpty();
            assertThat(outputDir.list()).containsExactly("image.jpg");
        }

        @Test
        void should_support_immutable_lists() {
            Resource resource = new Resource();
            resource.setDirectory(sourceDir.getAbsolutePath());
            resource.setIncludes(List.of("**/*.txt"));
            resource.setExcludes(List.of("**/*.img"));
            ResourcesConfiguration configuration = createConfiguration(null, List.of(), List.of(resource));
            createFileWithContent(sourceDir, "file.txt");

            resourceProcessor.process(sourceDir, outputDir, configuration);

            assertThat(outputDir.list()).containsExactly("file.txt");
        }
    }

    private static ResourcesConfiguration createConfiguration() {
        return createConfiguration(null, List.of(), null);
    }

    private static ResourcesConfiguration createConfiguration(String sourceDocumentName, List<String> sourceDocumentExtensions, List<Resource> resources) {
        return new ResourcesConfiguration(new File("."), sourceDocumentName, sourceDocumentExtensions, resources);
    }
}
