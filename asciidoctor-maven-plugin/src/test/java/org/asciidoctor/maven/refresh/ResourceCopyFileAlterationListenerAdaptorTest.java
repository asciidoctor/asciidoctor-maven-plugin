package org.asciidoctor.maven.refresh;


import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import lombok.SneakyThrows;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;
import org.asciidoctor.maven.AsciidoctorRefreshMojo;
import org.asciidoctor.maven.model.Resource;
import org.asciidoctor.maven.process.CopyResourcesProcessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;

import static org.asciidoctor.maven.io.TestFilesHelper.createFileWithContent;
import static org.asciidoctor.maven.io.TestFilesHelper.newOutputTestDirectory;
import static org.assertj.core.api.Assertions.assertThat;
import static org.codehaus.plexus.util.ReflectionUtils.setVariableValueInObject;

class ResourceCopyFileAlterationListenerAdaptorTest {

    private static final String TEST_DIR = "resource-copy-listener";

    private static final Runnable EMPTY_RUNNABLE = () -> {
    };


    @Test
    void should_copy_files_when_match_resource_includes() {
        // given
        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final AsciidoctorRefreshMojo mojo = createRefreshMojo();
        final Log logSpy = Mockito.spy(Log.class);
        final ResourceCopyFileAlterationListenerAdaptor listenerAdaptor
                = new ResourceCopyFileAlterationListenerAdaptor(mojo, EMPTY_RUNNABLE, logSpy);

        mojo.setBackend("html5");
        mojo.setSourceDirectory(srcDir);
        mojo.setOutputDirectory(outputDir);
        mojo.setResources(Arrays.asList(((Supplier<Resource>) () -> {
            Resource resource = new Resource();
            resource.setDirectory(srcDir.getAbsolutePath());
            resource.setIncludes(Arrays.asList("**/*.jpg", "**/*.gif"));
            return resource;
        }).get()));

        // when
        final File resourceFile1 = createFileWithContent(srcDir, "file.jpg");
        final File resourceFile2 = createFileWithContent(srcDir, "file.gif");
        final File resourceFile3 = createFileWithContent(srcDir, "file.txt");

        listenerAdaptor.processFile(resourceFile1, "update");
        listenerAdaptor.processFile(resourceFile2, "update");
        listenerAdaptor.processFile(resourceFile3, "update");

        // then
        assertThat(new File(outputDir, resourceFile1.getName()))
                .exists();
        assertThat(new File(outputDir, resourceFile2.getName()))
                .exists();
        assertThat(new File(outputDir, resourceFile3.getName()))
                .doesNotExist();
    }

    @Test
    void should_not_copy_default_excluded_files_when_match_resource_includes() {
        // given
        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final AsciidoctorRefreshMojo mojo = createRefreshMojo();
        final Log logSpy = Mockito.spy(Log.class);
        final ResourceCopyFileAlterationListenerAdaptor listenerAdaptor
                = new ResourceCopyFileAlterationListenerAdaptor(mojo, EMPTY_RUNNABLE, logSpy);

        final Resource resource = new Resource();
        resource.setDirectory(srcDir.getAbsolutePath());
        resource.setIncludes(List.of("**/*.jpg"));

        mojo.setBackend("html5");
        mojo.setSourceDirectory(srcDir);
        mojo.setOutputDirectory(outputDir);
        mojo.setResources(List.of(resource));

        // when
        final File validFile = createFileWithContent(srcDir, "file.jpg");
        final File internalFile = createFileWithContent(new File(srcDir, "_internal"), "internal.jpg");

        listenerAdaptor.processFile(validFile, "update");
        listenerAdaptor.processFile(internalFile, "update");

        // then
        assertThat(outputDir.list()).containsExactly(validFile.getName());
    }

    @Test
    void should_not_copy_files_when_match_resource_excludes() {
        // given
        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final AsciidoctorRefreshMojo mojo = createRefreshMojo();
        final Log logSpy = Mockito.spy(Log.class);
        final ResourceCopyFileAlterationListenerAdaptor listenerAdaptor
                = new ResourceCopyFileAlterationListenerAdaptor(mojo, EMPTY_RUNNABLE, logSpy);

        mojo.setBackend("html5");
        mojo.setSourceDirectory(srcDir);
        mojo.setOutputDirectory(outputDir);
        mojo.setResources(Arrays.asList(((Supplier<Resource>) () -> {
            Resource resource = new Resource();
            resource.setDirectory(srcDir.getAbsolutePath());
            resource.setExcludes(Arrays.asList("**/*.jpg", "**/*.gif"));
            return resource;
        }).get()));

        // when
        final File resourceFile1 = createFileWithContent(srcDir, "file.jpg");
        final File resourceFile2 = createFileWithContent(srcDir, "file.gif");
        final File resourceFile3 = createFileWithContent(srcDir, "file.txt");

        listenerAdaptor.processFile(resourceFile1, "update");
        listenerAdaptor.processFile(resourceFile2, "update");
        listenerAdaptor.processFile(resourceFile3, "update");

        // then
        assertThat(new File(outputDir, resourceFile1.getName()))
                .doesNotExist();
        assertThat(new File(outputDir, resourceFile2.getName()))
                .doesNotExist();
        assertThat(new File(outputDir, resourceFile3.getName()))
                .exists();
    }

    @Test
    void should_copy_and_ignore_files_when_matching_both_resource_includes_and_excludes() {
        // given
        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final AsciidoctorRefreshMojo mojo = createRefreshMojo();
        final Log logSpy = Mockito.spy(Log.class);
        final ResourceCopyFileAlterationListenerAdaptor listenerAdaptor
                = new ResourceCopyFileAlterationListenerAdaptor(mojo, EMPTY_RUNNABLE, logSpy);

        mojo.setBackend("html5");
        mojo.setSourceDirectory(srcDir);
        mojo.setOutputDirectory(outputDir);
        mojo.setResources(Arrays.asList(((Supplier<Resource>) () -> {
            Resource resource = new Resource();
            resource.setDirectory(srcDir.getAbsolutePath());
            resource.setIncludes(Arrays.asList("**/*.jpg", "**/*.gif"));
            resource.setExcludes(Arrays.asList("**/*.txt"));
            return resource;
        }).get()));

        // when
        final File resourceFile1 = createFileWithContent(srcDir, "file.jpg");
        final File resourceFile2 = createFileWithContent(srcDir, "file.gif");
        final File resourceFile3 = createFileWithContent(srcDir, "file.txt");

        listenerAdaptor.processFile(resourceFile1, "update");
        listenerAdaptor.processFile(resourceFile2, "update");
        listenerAdaptor.processFile(resourceFile3, "update");

        // then
        assertThat(new File(outputDir, resourceFile1.getName()))
                .exists();
        assertThat(new File(outputDir, resourceFile2.getName()))
                .exists();
        assertThat(new File(outputDir, resourceFile3.getName()))
                .doesNotExist();
    }

    @Test
    void should_copy_file_when_resource_directory_is_absolute() {
        final File resourceDir = newOutputTestDirectory(TEST_DIR);

        assertResourceIsCopiedToTargetPath(newOutputTestDirectory(TEST_DIR), resourceDir, resourceDir.getAbsolutePath());
    }

    @Test
    void should_copy_file_when_resource_directory_is_relative_to_project_directory() {
        final File projectDir = newOutputTestDirectory(TEST_DIR);

        assertResourceIsCopiedToTargetPath(projectDir, new File(projectDir, "src/images"), "src/images");
    }

    @ParameterizedTest
    @MethodSource("changedResources")
    void should_copy_same_files_to_same_place_as_the_first_copy(String targetPath, String include, String exclude,
                                                                String changedFile, String expectedCopy) {
        // given
        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final File initialOutputDir = newOutputTestDirectory(TEST_DIR);
        outputDir.mkdirs();
        initialOutputDir.mkdirs();

        final Resource resource = new Resource();
        resource.setDirectory(new File(srcDir, "images").getAbsolutePath());
        resource.setTargetPath(targetPath);
        if (include != null) resource.setIncludes(List.of(include));
        if (exclude != null) resource.setExcludes(List.of(exclude));

        final AsciidoctorRefreshMojo mojo = createRefreshMojo();
        mojo.setBackend("html5");
        mojo.setSourceDirectory(srcDir);
        mojo.setOutputDirectory(outputDir);
        mojo.setResources(List.of(resource));

        final File resourceFile = createFileWithContent(new File(srcDir, changedFile).getParentFile(), new File(changedFile).getName());

        // when
        new CopyResourcesProcessor().process(srcDir, initialOutputDir, mojo);
        new ResourceCopyFileAlterationListenerAdaptor(mojo, EMPTY_RUNNABLE, Mockito.spy(Log.class))
                .processFile(resourceFile, "update");

        // then
        final String[] expected = expectedCopy == null ? new String[0] : new String[]{expectedCopy};
        assertThat(filesIn(outputDir)).containsExactly(expected);
        assertThat(filesIn(initialOutputDir)).containsExactly(expected);
    }

    private static Stream<Arguments> changedResources() {
        return Stream.of(
                Arguments.of(null, null, null, "notes.txt", null),
                Arguments.of(null, null, null, "images-old/a.png", null),
                Arguments.of(null, null, null, "images/icons/a.png", "icons/a.png"),
                Arguments.of(null, null, "**/*.txt", "images/icons/a.txt", null),
                Arguments.of("pics", null, null, "images/icons/a.png", "pics/icons/a.png"),
                Arguments.of("pics", "*.png", null, "images/a.png", "pics/a.png"),
                Arguments.of("pics", "*.png", null, "images/icons/a.png", null),
                Arguments.of("pics", "**/*.png", null, "images/icons/a.png", "pics/icons/a.png")
        );
    }

    @Test
    void should_copy_file_when_target_path_is_absolute() {
        // given
        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final File targetDir = newOutputTestDirectory(TEST_DIR);

        final Resource resource = new Resource();
        resource.setDirectory(srcDir.getAbsolutePath());
        resource.setTargetPath(targetDir.getAbsolutePath());

        final AsciidoctorRefreshMojo mojo = createRefreshMojo();
        mojo.setBackend("html5");
        mojo.setSourceDirectory(srcDir);
        mojo.setOutputDirectory(outputDir);
        mojo.setResources(List.of(resource));

        // when
        final File resourceFile = createFileWithContent(srcDir, "file.jpg");
        new ResourceCopyFileAlterationListenerAdaptor(mojo, EMPTY_RUNNABLE, Mockito.spy(Log.class))
                .processFile(resourceFile, "update");

        // then
        assertThat(new File(targetDir, "file.jpg")).exists();
        assertThat(outputDir).doesNotExist();
    }

    @SneakyThrows
    private static List<String> filesIn(File directory) {
        try (Stream<Path> files = Files.walk(directory.toPath())) {
            return files.filter(Files::isRegularFile)
                    .map(file -> directory.toPath().relativize(file).toString().replace('\\', '/'))
                    .collect(Collectors.toList());
        }
    }

    private static void assertResourceIsCopiedToTargetPath(File projectDir, File resourceDir, String configuredDirectory) {
        // given
        final File srcDir = newOutputTestDirectory(TEST_DIR);
        srcDir.mkdirs();
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final AsciidoctorRefreshMojo mojo = createRefreshMojo();
        final Log logSpy = Mockito.spy(Log.class);
        final ResourceCopyFileAlterationListenerAdaptor listenerAdaptor
                = new ResourceCopyFileAlterationListenerAdaptor(mojo, EMPTY_RUNNABLE, logSpy);

        final Resource resource = new Resource();
        resource.setDirectory(configuredDirectory);
        resource.setTargetPath("images");

        mojo.setBackend("html5");
        mojo.setProjectDirectory(projectDir);
        mojo.setSourceDirectory(srcDir);
        mojo.setOutputDirectory(outputDir);
        mojo.setResources(Arrays.asList(resource));

        // when
        final File resourceFile = createFileWithContent(resourceDir, "file.jpg");
        listenerAdaptor.processFile(resourceFile, "update");

        // then
        assertThat(new File(outputDir, "images/file.jpg"))
                .hasSameTextualContentAs(resourceFile);
    }

    // Removal of special files is done by FileAlterationObserver, not ResourceCopyFileAlterationListenerAdaptor
    @Test
    void should_copy_special_asciidoctor_files() {
        // given
        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final AsciidoctorRefreshMojo mojo = createRefreshMojo();
        final Log logSpy = Mockito.spy(Log.class);
        final ResourceCopyFileAlterationListenerAdaptor listenerAdaptor
                = new ResourceCopyFileAlterationListenerAdaptor(mojo, EMPTY_RUNNABLE, logSpy);

        mojo.setBackend("html5");
        mojo.setSourceDirectory(srcDir);
        mojo.setOutputDirectory(outputDir);

        // when
        final String randomPrefix = UUID.randomUUID().toString();
        final List<File> specialFiles = Stream.of(
                        "docinfo.html",
                        "docinfo-header.html",
                        "docinfo-footer.html",
                        randomPrefix + "-docinfo.html",
                        randomPrefix + "-docinfo-header.html",
                        randomPrefix + "-docinfo-footer.html",
                        "docinfo.xml",
                        "docinfo-header.xml",
                        "docinfo-footer.xml",
                        randomPrefix + "-docinfo.xml",
                        randomPrefix + "-docinfo-header.xml",
                        randomPrefix + "-docinfo-footer.xml")
                .map(filename -> createFileWithContent(srcDir, filename))
                .peek(file -> listenerAdaptor.processFile(file, "create"))
                .collect(Collectors.toList());

        // then
        specialFiles.forEach(specialFile -> {
            File outputCandidate = new File(outputDir, specialFile.getName());
            assertThat(outputCandidate).exists();
        });
    }

    @SneakyThrows
    private static AsciidoctorRefreshMojo createRefreshMojo() {
        final MavenProject project = Mockito.mock(MavenProject.class);
        Mockito.when(project.getBasedir()).thenReturn(new File("."));

        final AsciidoctorRefreshMojo mojo = new AsciidoctorRefreshMojo(null, null, null, null);
        setVariableValueInObject(mojo, "project", project);
        return mojo;
    }
}
