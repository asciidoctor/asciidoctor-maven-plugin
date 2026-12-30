package org.asciidoctor.maven;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import lombok.SneakyThrows;
import org.apache.commons.io.FileUtils;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.asciidoctor.jruby.internal.AsciidoctorCoreException;
import org.asciidoctor.log.Severity;
import org.asciidoctor.maven.conversion.AsciidoctorJFactory;
import org.asciidoctor.maven.extensions.ExtensionConfiguration;
import org.asciidoctor.maven.io.ConsoleHolder;
import org.asciidoctor.maven.log.FailIf;
import org.asciidoctor.maven.log.LogHandler;
import org.asciidoctor.maven.resources.Resource;
import org.asciidoctor.maven.test.TestUtils.ResourceBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.asciidoctor.maven.io.TestFilesHelper.createFileWithContent;
import static org.asciidoctor.maven.io.TestFilesHelper.newOutputTestDirectory;
import static org.asciidoctor.maven.sources.SourceDirectoryFinder.DEFAULT_SOURCE_DIR;
import static org.asciidoctor.maven.test.TestUtils.newFakeRefreshMojo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.codehaus.plexus.util.ReflectionUtils.setVariableValueInObject;
import static org.mockito.Mockito.when;

class AsciidoctorRefreshMojoTest {

    private static final String TEST_DIR = "refresh-mojo";
    private static final int REFRESH_INTERVAL = 200;
    private static final AsciidoctorJFactory CACHED_ASCIIDOCTORJ_FACTORY = new CachedAsciidoctorJFactory();


    @Test
    void should_stop_with_exit_command() {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // when
        consoleHolder.input("exit");

        // then
        consoleHolder.awaitProcessingAllSources();
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_stop_with_quit_command() {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // when
        consoleHolder.input("quit");

        // then
        consoleHolder.awaitProcessingAllSources();
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_not_wait_for_commands_when_skip_is_set() throws MojoExecutionException, MojoFailureException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();
        // without input, the goal fails instead of blocking if it waits for a command
        System.setIn(new ByteArrayInputStream(new byte[0]));

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        createFileWithContent(srcDir, "sourceFile.adoc", "= Document Title\n\nThis is test, only a test.");

        final AsciidoctorRefreshMojo mojo = newFakeRefreshMojo();
        mojo.backend = "html5";
        mojo.sourceDirectory = srcDir;
        mojo.outputDirectory = outputDir;
        mojo.skip = true;

        // when
        try {
            mojo.execute();
        } finally {
            consoleHolder.release();
        }

        // then
        assertThat(consoleHolder.getOutput())
            .containsOnlyOnce("AsciiDoc processing is skipped.")
            .doesNotContain("Type [exit|quit] to exit");
        assertThat(outputDir).doesNotExist();
    }

    @Test
    void should_show_tip_when_command_is_not_valid() {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);
        consoleHolder.awaitProcessingAllSources();
        // when
        consoleHolder.input("not_a_command");
        // then
        consoleHolder.awaitForMessage("'not_a_command' not understood, available commands are [quit, exit, refresh]");
        // then
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_only_auto_convert_file_with_custom_sourceDocumentName_when_source_is_updated() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        final String fileExtension = "adoc";
        final File sourceFile = new File(srcDir, "my-sourceFile-" + UUID.randomUUID() + "." + fileExtension);
        final File ignoredFile = new File(srcDir, "extra-sourceFile." + fileExtension);

        // when
        FileUtils.write(sourceFile, "= Document Title\n\nThis is test, only a test.", UTF_8);
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.sourceDocumentName = sourceFile.getName();
        });

        // then
        final File target = new File(outputDir, sourceFile.getName().replace(fileExtension, "html"));
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("This is test, only a test");
        final File ignoredTarget = new File(outputDir, ignoredFile.getName().replace(fileExtension, "html"));
        assertThat(ignoredTarget)
            .doesNotExist();

        // and when
        FileUtils.write(sourceFile, "= Document Title\n\nWow, this will be auto refreshed !", UTF_8);

        // then
        consoleHolder.awaitProcessingSource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("Wow, this will be auto refreshed");
        assertThat(ignoredTarget)
            .doesNotExist();
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_auto_convert_file_with_custom_file_extension_when_source_is_updated() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        final String customFileExtension = "myadoc";
        final File sourceFile = new File(srcDir, "sourceFile." + customFileExtension);

        // when
        FileUtils.write(sourceFile, "= Document Title\n\nThis is test, only a test.", UTF_8);
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.sourceDocumentExtensions = Arrays.asList(customFileExtension);
        });

        // then
        final File target = new File(outputDir, sourceFile.getName().replace(customFileExtension, "html"));
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("This is test, only a test");

        // and when
        FileUtils.write(sourceFile, "= Document Title\n\nWow, this will be auto refreshed !", UTF_8);

        // then
        consoleHolder.awaitProcessingSource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("Wow, this will be auto refreshed");
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_auto_convert_file_in_root_when_source_is_updated() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        final File sourceFile = new File(srcDir, "sourceFile.asciidoc");

        // when
        FileUtils.write(sourceFile, "= Document Title\n\nThis is test, only a test.", UTF_8);
        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // then
        final File target = new File(outputDir, sourceFile.getName().replace(".asciidoc", ".html"));
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("This is test, only a test");

        // and when
        FileUtils.write(sourceFile, "= Document Title\n\nWow, this will be auto refreshed !", UTF_8);

        // then
        consoleHolder.awaitProcessingSource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("Wow, this will be auto refreshed");
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_log_error_with_cause_when_conversion_fails() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final File sourceFile = createFileWithContent(srcDir, "sourceFile.adoc", "= Document Title\n\nThis is test, only a test.");
        final String expectedCause = "Caused by: java.lang.RuntimeException: 'not.a.real.Extension' not found in classpath";

        final ExtensionConfiguration extension = new ExtensionConfiguration();
        extension.setClassName("not.a.real.Extension");

        // when
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.extensions = List.of(extension);
        });

        // then
        consoleHolder.awaitForMessage("Could not convert document(s)");
        consoleHolder.awaitForMessage(expectedCause);
        consoleHolder.awaitProcessingAllSources();

        // and when
        FileUtils.write(sourceFile, "= Document Title\n\nWow, this will be auto refreshed !", UTF_8);

        // then
        consoleHolder.awaitForMessage("Could not convert document: " + sourceFile.getAbsolutePath());
        consoleHolder.awaitForMessage(expectedCause);
        consoleHolder.awaitProcessingSource();

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @ParameterizedTest
    @MethodSource("conversionErrors")
    void should_convert_source_again_when_conversion_error_is_corrected(String invalidContent, Class<? extends Exception> expectedException) throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final File sourceFile = createFileWithContent(srcDir, "sourceFile.adoc", "= Document Title\n\nThis is test, only a test.");

        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            failOnErrors(mojo);
        });
        consoleHolder.awaitProcessingAllSources();

        // when
        FileUtils.write(sourceFile, invalidContent, UTF_8);

        // then
        consoleHolder.awaitForMessage("Could not convert document: " + sourceFile.getAbsolutePath());
        consoleHolder.awaitForMessage(expectedException.getName());
        consoleHolder.awaitProcessingSource();

        // and when
        FileUtils.write(sourceFile, "= Document Title\n\nThis is corrected.", UTF_8);

        // then
        consoleHolder.awaitProcessingSource();
        assertThat(new File(outputDir, "sourceFile.html"))
            .content().contains("This is corrected.");

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @ParameterizedTest
    @MethodSource("conversionErrors")
    void should_convert_all_sources_again_when_conversion_error_in_refreshOn_file_is_corrected(String invalidContent, Class<? extends Exception> expectedException) throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        // sources are converted in alphabetical order, and the first error stops the conversion
        final File validFile = createFileWithContent(srcDir, "a-validFile.adoc", "= Valid Document\n\nThis is always valid.");
        final File sourceFile = createFileWithContent(srcDir, "sourceFile.adoc", "include::included.txt[]");
        final File includedFile = createFileWithContent(srcDir, "included.txt", "= Document Title\n\nThis is test, only a test.");

        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.refreshOn = ".*\\.txt";
            failOnErrors(mojo);
        });
        consoleHolder.awaitProcessingAllSources();

        // when
        FileUtils.write(includedFile, invalidContent, UTF_8);

        // then: only the document with the error fails
        consoleHolder.awaitForMessage("Converted " + validFile.getAbsolutePath());
        consoleHolder.awaitForMessage("Could not convert document(s)");
        consoleHolder.awaitForMessage(expectedException.getName());
        consoleHolder.awaitProcessingAllSources();

        // and when
        FileUtils.write(includedFile, "= Document Title\n\nThis is corrected.", UTF_8);

        // then: the two documents are converted
        consoleHolder.awaitForMessage("Converted " + validFile.getAbsolutePath());
        consoleHolder.awaitForMessage("Converted " + sourceFile.getAbsolutePath());
        consoleHolder.awaitProcessingAllSources();
        assertThat(new File(outputDir, "sourceFile.html"))
            .content().contains("This is corrected.");

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @ParameterizedTest
    @MethodSource("conversionErrors")
    void should_convert_source_when_error_in_first_conversion_is_corrected(String invalidContent, Class<? extends Exception> expectedException) throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final File sourceFile = createFileWithContent(srcDir, "sourceFile.adoc", invalidContent);

        // when
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            failOnErrors(mojo);
        });

        // then
        consoleHolder.awaitForMessage("Could not convert document(s)");
        consoleHolder.awaitForMessage(expectedException.getName());
        consoleHolder.awaitProcessingAllSources();

        // and when
        FileUtils.write(sourceFile, "= Document Title\n\nThis is corrected.", UTF_8);

        // then
        consoleHolder.awaitProcessingSource();
        assertThat(new File(outputDir, "sourceFile.html"))
            .content().contains("This is corrected.");

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    private static Stream<Arguments> conversionErrors() {
        return Stream.of(
            // failIf condition: checked exception
            Arguments.of("= Document Title\n\ninclude::missing.adoc[]", MojoExecutionException.class),
            // the output directory does not exist: unchecked exception
            Arguments.of("= Document Title\n:outfilesuffix: /missing.html\n\nText.", AsciidoctorCoreException.class)
        );
    }

    @SneakyThrows
    private static void failOnErrors(AsciidoctorRefreshMojo mojo) {
        final FailIf failIf = new FailIf();
        failIf.setSeverity(Severity.ERROR);
        final LogHandler logHandler = new LogHandler();
        logHandler.setFailIf(failIf);
        setVariableValueInObject(mojo, "logHandler", logHandler);
    }

    @Test
    void should_auto_convert_file_in_subDir_when_source_is_updated() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        final File sourceFile = new File(new File(srcDir, "sub-dir1/sub_dir2"), "sourceFile.asciidoc");

        // when
        FileUtils.write(sourceFile, "= Document Title\n\nThis is test, only a test.", UTF_8);
        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // then
        File target = new File(outputDir, sourceFile.getName().replace(".asciidoc", ".html"));
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("This is test, only a test");

        // and when
        FileUtils.write(sourceFile, "= Document Title\n\nWow, this will be auto refreshed !", UTF_8);

        // then
        consoleHolder.awaitProcessingSource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("Wow, this will be auto refreshed");
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_auto_convert_file_when_new_source_is_created() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        final File sourceFile = new File(new File(srcDir, "sub-dir1/sub_dir2"), "sourceFile.asciidoc");

        // when
        FileUtils.write(sourceFile, "= Document Title\n\nThis is test, only a test.", UTF_8);
        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // then
        File target = new File(outputDir, sourceFile.getName().replace(".asciidoc", ".html"));
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("This is test, only a test");

        // and when
        final File newSourceFile = new File(new File(srcDir, "sub-dir1/sub_dir2"), "sourceFile-2.asciidoc");
        FileUtils.write(newSourceFile, "= Document Title\n\nWow, this is NEW!!", UTF_8);

        // then
        File newTarget = new File(outputDir, newSourceFile.getName().replace(".asciidoc", ".html"));
        consoleHolder.awaitProcessingSource();
        assertThat(FileUtils.readFileToString(newTarget, UTF_8))
            .contains("Wow, this is NEW!!");
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("This is test, only a test");
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_copy_resources_when_updated_but_not_on_start_when_there_are_no_sources() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        final File resourceFile = new File(srcDir, "fakeImage.jpg");

        // when
        FileUtils.write(resourceFile, "Supposedly image content", UTF_8);
        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // then
        final File target = new File(outputDir, resourceFile.getName());
        consoleHolder.awaitProcessingAllSources();
        assertThat(target)
            .doesNotExist();

        // and when
        FileUtils.write(resourceFile, "Supposedly image content UPDATED!", UTF_8);

        // then
        consoleHolder.awaitProcessingResource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content UPDATED!");
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_convert_additional_sources_when_set_in_refreshOn() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        // when
        final File sourceFile = new File(srcDir, "sourceFile.adoc");
        String sourceContent = new StringBuilder()
            .append("= Document Title\n\n")
            .append("This is test, only a test.\n\n")
            .append("== Included\n\n")
            .append("include::included.txt[]")
            .toString();
        FileUtils.write(sourceFile, sourceContent, UTF_8);

        final File includedFile = new File(srcDir, "included.txt");
        String includedContent = new StringBuilder()
            .append("Original included content")
            .toString();
        FileUtils.write(includedFile, includedContent, UTF_8);

        // when
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.standalone = false;
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.refreshOn = ".*\\.txt";
            // THIS DOES NOT AFFECT
            mojo.resources = ResourceBuilder.excludeAll();
        });

        // then: source is converted and included is copies (treated as resource)
        final File target = new File(outputDir, "sourceFile.html");
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("Original included content");
        assertThat(includedContent)
            .isNotEmpty();

        // and when
        FileUtils.write(includedFile, "Included content UPDATED!", UTF_8);

        // then
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .contains("Included content UPDATED!");
        assertThat(includedContent)
            .isNotEmpty();

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_copy_resource_in_root_when_resource_is_updated() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        FileUtils.write(new File(srcDir, "sourceFile.asciidoc"),
            "= Document Title\n\nThis is test, only a test.", UTF_8);
        final String resourceFileExtension = "jpg";
        final File resourceFile = new File(srcDir, "fakeImage." + resourceFileExtension);

        // when
        FileUtils.write(resourceFile, "Supposedly image content", UTF_8);
        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // then
        final File target = new File(outputDir, resourceFile.getName());
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content");

        // and when
        FileUtils.write(resourceFile, "Supposedly image content UPDATED!", UTF_8);

        // then
        consoleHolder.awaitProcessingResource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content UPDATED!");
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_copy_resource_in_subDir_when_resource_is_updated() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        FileUtils.write(new File(srcDir, "sourceFile.asciidoc"),
            "= Document Title\n\nThis is test, only a test.", UTF_8);
        final File subDirectory = new File(srcDir, "sub-dir1/sub_dir2");
        final String resourceFileExtension = "jpg";
        final File resourceFile = new File(subDirectory, "fakeImage." + resourceFileExtension);

        // when
        FileUtils.write(resourceFile, "Supposedly image content", UTF_8);
        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // then
        final File target = new File(subDirectory, resourceFile.getName());
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content");

        // and when
        FileUtils.write(resourceFile, "Supposedly image content UPDATED!", UTF_8);

        // then
        consoleHolder.awaitProcessingResource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content UPDATED!");
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_copy_resource_to_targetPath_in_resource_when_resources_configuration_is_set() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        FileUtils.write(new File(srcDir, "sourceFile.asciidoc"),
            "= Document Title\n\nThis is test, only a test.", UTF_8);
        final String subDirPath = "sub-dir1/sub_dir2";
        final File subDirectory = new File(srcDir, subDirPath);
        final String resourceFileExtension = "jpg";
        final File resourceFile = new File(subDirectory, "fakeImage." + resourceFileExtension);

        // when
        FileUtils.write(resourceFile, "Supposedly image content", UTF_8);
        String customOutput = "custom-output";
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.resources = Arrays.asList(new ResourceBuilder()
                .directory(subDirectory.getAbsolutePath())
                .includes("**/*.jpg", "**/*.gif")
                .targetPath(String.join(File.separator, subDirPath, customOutput))
                .build());
        });

        // then
        final File target = new File(outputDir, String.join(File.separator, subDirPath, customOutput, resourceFile.getName()));
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content");

        // and when
        FileUtils.write(resourceFile, "Supposedly image content UPDATED!", UTF_8);

        // then
        consoleHolder.awaitProcessingResource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content UPDATED!");
        assertThat(new File(outputDir, resourceFile.getName()))
            .doesNotExist();
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_copy_resource_to_outputDirectory_in_resource_when_resources_configuration_does_not_set_targePath() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        FileUtils.write(new File(srcDir, "sourceFile.asciidoc"),
            "= Document Title\n\nThis is test, only a test.", UTF_8);
        final String subDirPath = "sub-dir1/sub_dir2";
        final File subDirectory = new File(srcDir, subDirPath);
        final String resourceFileExtension = "jpg";
        final File resourceFile = new File(subDirectory, "fakeImage." + resourceFileExtension);

        // when
        FileUtils.write(resourceFile, "Supposedly image content", UTF_8);
        String customOutput = "custom-output";
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.resources = Arrays.asList(((Supplier<Resource>) () -> {
                Resource resource = new Resource();
                resource.setDirectory(subDirectory.getAbsolutePath());
                resource.setIncludes(Arrays.asList("**/*.jpg", "**/*.gif"));
                return resource;
            }).get());
        });

        // then
        final File target = new File(outputDir, resourceFile.getName());
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content");

        // and when
        FileUtils.write(resourceFile, "Supposedly image content UPDATED!", UTF_8);

        // then
        consoleHolder.awaitProcessingResource();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content UPDATED!");
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_ignore_resource_file_when_matches_custom_source_file_extensions() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final List<File> docInfoFiles = createDocInfoFiles(srcDir);

        final File sourceFile = createFileWithContent(srcDir, "sourceFile.adoc", "= Document Title\n\nThis is test, only a test.");
        final File resourceFile1 = createFileWithContent(srcDir, "fakeImage.jpg", "= Not an image\n\nThis is reality a Adoc source with jpg extension");
        final File resourceFile2 = createFileWithContent(srcDir, "fakeImage.gif", "Supposedly image content");

        // when:
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.sourceDocumentExtensions = Arrays.asList("jpg");
        });

        // then: default source extensions and custom extensions are not copied as resources
        consoleHolder.awaitProcessingAllSources();
        final File targetSource = new File(outputDir, sourceFile.getName().replace("adoc", "html"));
        assertThat(targetSource)
            .doesNotExist();
        final File targetResource1 = new File(outputDir, resourceFile1.getName().replace("jpg", "html"));
        assertThat(FileUtils.readFileToString(targetResource1, UTF_8))
            .contains("This is reality a Adoc source with jpg extension");
        assertThat(new File(outputDir, resourceFile1.getName()))
            .doesNotExist();
        final File targetResource2 = new File(outputDir, resourceFile2.getName());
        assertThat(targetResource2)
            .exists();

        // and when
        FileUtils.write(resourceFile1, "= Not an image\n\nWow, this will be auto refreshed !", UTF_8);

        // then: custom file extensions is processed as source
        consoleHolder.awaitProcessingSource();
        assertThat(FileUtils.readFileToString(targetResource1, UTF_8))
            .contains("Wow, this will be auto refreshed");
        assertThat(new File(outputDir, resourceFile1.getName()))
            .doesNotExist();
        assertThat(targetResource2)
            .exists();
        assertThat(targetSource)
            .doesNotExist();
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_ignore_resource_file_when_matches_custom_source_sourceDocumentName() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final List<File> docInfoFiles = createDocInfoFiles(srcDir);
        final File sourceFile = new File(srcDir, "sourceFile.adoc");
        final File resourceFile1 = new File(srcDir, "fakeImage.jpg");
        final File resourceFile2 = new File(srcDir, "fakeImage.gif");

        // when:
        FileUtils.write(sourceFile, "= Document Title\n\nThis is test, only a test.", UTF_8);
        FileUtils.write(resourceFile1, "= Not an image\n\nThis is reality a Adoc source with jpg extension", UTF_8);
        FileUtils.write(resourceFile2, "Supposedly image content", UTF_8);

        Thread mojoThread = runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
            mojo.sourceDocumentName = "fakeImage.jpg";
        });

        // then: default source extensions and custom extensions are not copied as resources
        consoleHolder.awaitProcessingAllSources();
        final File targetSource = new File(outputDir, sourceFile.getName().replace("adoc", "html"));
        assertThat(targetSource)
            .doesNotExist();
        final File targetResource1 = new File(outputDir, resourceFile1.getName().replace("jpg", "html"));
        assertThat(FileUtils.readFileToString(targetResource1, UTF_8))
            .contains("This is reality a Adoc source with jpg extension");
        assertThat(new File(outputDir, resourceFile1.getName()))
            .doesNotExist();
        final File targetResource2 = new File(outputDir, resourceFile2.getName());
        assertThat(targetResource2)
            .exists();

        // and when
        FileUtils.write(resourceFile1, "= Not an image\n\nWow, this will be auto refreshed !", UTF_8);

        // then: custom file extensions is processed as source
        consoleHolder.awaitProcessingSource();
        assertThat(FileUtils.readFileToString(targetResource1, UTF_8))
            .contains("Wow, this will be auto refreshed");
        assertThat(new File(outputDir, resourceFile1.getName()))
            .doesNotExist();
        assertThat(targetResource2)
            .exists();
        assertThat(targetSource)
            .doesNotExist();
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_copy_resource_when_new_resource_is_created() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final List<File> docInfoFiles = createDocInfoFiles(srcDir);
        FileUtils.write(new File(srcDir, "sourceFile.asciidoc"),
            "= Document Title\n\nThis is test, only a test.", UTF_8);
        final File subDirectory = new File(srcDir, "sub-dir1/sub_dir2");
        final File resourceFile = new File(subDirectory, "fakeImage.jpg");

        // when
        FileUtils.write(resourceFile, "Supposedly image content", UTF_8);
        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // then
        final File target = new File(subDirectory, resourceFile.getName());
        consoleHolder.awaitProcessingAllSources();
        assertThat(FileUtils.readFileToString(target, UTF_8))
            .isEqualTo("Supposedly image content");

        // and when
        final File newResourceFile = new File(subDirectory, "fakeImage-2.jpg");
        FileUtils.write(newResourceFile, "Supposedly NEW image content!!", UTF_8);

        // then
        consoleHolder.awaitProcessingResource();
        assertThat(FileUtils.readFileToString(newResourceFile, UTF_8))
            .isEqualTo("Supposedly NEW image content!!");
        assertThat(resourceFile)
            .exists();
        assertFilesNotPresentInOutput(docInfoFiles, outputDir);

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_run_full_convert_with_refresh_command() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);

        final File sourceFile = new File(srcDir, "sourceFile.asciidoc");

        // when
        FileUtils.write(sourceFile, "= Document Title\n\nThis is test, only a test.", UTF_8);
        Thread mojoThread = runMojoAsynchronously(srcDir, outputDir);

        // then
        consoleHolder.awaitProcessingAllSources();

        // and when
        consoleHolder.input("refresh");

        // then
        consoleHolder.awaitProcessingAllSources();

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @Test
    void should_copy_resource_when_sources_are_in_src_asciidoc() throws IOException {
        assertResourceIsCopiedFromFallbackDirectory("src/asciidoc", null);
    }

    @Test
    void should_copy_resource_when_sources_are_in_src_main_asciidoc() throws IOException {
        assertResourceIsCopiedFromFallbackDirectory("src/main/asciidoc", null);
    }

    @Test
    void should_copy_resource_from_fallback_directory_when_baseDir_is_a_different_directory() throws IOException {
        final File baseDir = newOutputTestDirectory(TEST_DIR);
        baseDir.mkdirs();
        assertResourceIsCopiedFromFallbackDirectory("src/asciidoc", baseDir);
    }

    private void assertResourceIsCopiedFromFallbackDirectory(String fallbackDirectory, File baseDir) throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File projectDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final File srcDir = new File(projectDir, fallbackDirectory);

        FileUtils.write(new File(srcDir, "sourceFile.asciidoc"),
            "= Document Title\n\nThis is test, only a test.", UTF_8);
        final File resourceFile = new File(srcDir, "sub-dir/fakeImage.jpg");
        FileUtils.write(resourceFile, "Supposedly image content", UTF_8);

        // when
        Thread mojoThread = runMojoAsynchronously(mojo -> {
            when(mojo.project.getBasedir()).thenReturn(projectDir);
            mojo.backend = "html5";
            mojo.sourceDirectory = new File(projectDir, DEFAULT_SOURCE_DIR);
            mojo.outputDirectory = outputDir;
            mojo.baseDir = baseDir;
        });

        // then
        final File target = new File(outputDir, "sub-dir/fakeImage.jpg");
        consoleHolder.awaitProcessingAllSources();
        assertThat(target).hasContent("Supposedly image content");

        // and when
        FileUtils.write(resourceFile, "Supposedly image content UPDATED!", UTF_8);

        // then
        consoleHolder.awaitProcessingResource();
        assertThat(target).hasContent("Supposedly image content UPDATED!");

        // cleanup
        consoleHolder.input("exit");
        consoleHolder.release();
        awaitTermination(mojoThread);
    }

    @SneakyThrows
    private Thread runMojoAsynchronously(Consumer<AsciidoctorRefreshMojo> mojoConfigurator) {
        final AsciidoctorRefreshMojo mojo = newFakeRefreshMojo();
        mojo.interval = REFRESH_INTERVAL;
        setVariableValueInObject(mojo, "asciidoctorJFactory", CACHED_ASCIIDOCTORJ_FACTORY);
        mojoConfigurator.accept(mojo);
        Thread mojoThread = new Thread(() -> {
            try {
                mojo.execute();
            } catch (MojoExecutionException | MojoFailureException e) {
            }
        });
        mojoThread.start();
        return mojoThread;
    }

    private Thread runMojoAsynchronously(File srcDir, File outputDir) {
        return runMojoAsynchronously(mojo -> {
            mojo.backend = "html5";
            mojo.sourceDirectory = srcDir;
            mojo.outputDirectory = outputDir;
        });
    }

    @SneakyThrows
    private void awaitTermination(Thread thread) {
        int pollTime = 250;
        int ticks = (30 * 1000 / pollTime);
        while (thread.isAlive()) {
            ticks--;
            if (ticks == 0)
                throw new InterruptedException("Max wait time reached");
            else
                Thread.sleep(pollTime);
        }
    }

    private List<File> createDocInfoFiles(final File srcDir) {
        return Arrays.asList("docinfo.html", "docinfo-header.html", "my-docinfo-header.xml")
            .stream()
            .map(filename -> createFileWithContent(srcDir, filename))
            .collect(Collectors.toList());
    }

    private void assertFilesNotPresentInOutput(final List<File> files, final File outputDir) {
        assertThat(files
            .stream()
            .map(file -> new File(outputDir, file.getName()))
            .collect(Collectors.toList()))
            .allMatch(file -> !file.exists());
    }

}
