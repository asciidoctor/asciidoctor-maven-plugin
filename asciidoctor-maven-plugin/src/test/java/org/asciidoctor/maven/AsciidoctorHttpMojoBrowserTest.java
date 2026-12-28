package org.asciidoctor.maven;

import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.WaitForSelectorState;
import lombok.SneakyThrows;
import org.apache.commons.io.FileUtils;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.asciidoctor.maven.io.ConsoleHolder;
import org.junit.jupiter.api.Test;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.asciidoctor.maven.io.TestFilesHelper.newOutputTestDirectory;
import static org.asciidoctor.maven.test.TestUtils.mockAsciidoctorHttpMojo;
import static org.assertj.core.api.Assertions.assertThat;

class AsciidoctorHttpMojoBrowserTest {

    private static final String TEST_DIR = "http-mojo-browser";
    private static final int UPDATES = 3;
    private static final int REFRESH_INTERVAL = 200;

    @Test
    void should_reload_page_in_browser_when_source_is_updated() throws IOException {
        // given
        final ConsoleHolder consoleHolder = ConsoleHolder.start();

        final File srcDir = newOutputTestDirectory(TEST_DIR);
        final File outputDir = newOutputTestDirectory(TEST_DIR);
        final File sourceFile = new File(srcDir, "index.adoc");
        FileUtils.write(sourceFile, "= Document Title\n\nInitial content.", UTF_8);

        final int httpPort = getAvailablePort();
        final Thread mojoThread = runMojoAsynchronously(srcDir, outputDir, httpPort);
        consoleHolder.awaitProcessingAllSources();

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch()) {
            final Page page = browser.newPage();
            page.navigate("http://localhost:" + httpPort + "/index");
            assertThat(page.textContent("body"))
                .contains("Initial content.");

            final List<String> expectedContents = new ArrayList<>();
            expectedContents.add("Initial content.");
            for (int i = 0; i < UPDATES; i++) {
                // when
                final String newContent = "Updated content " + UUID.randomUUID();
                awaitLiveReloadReady(page);
                FileUtils.write(sourceFile, "\n\n" + newContent, UTF_8, true);
                consoleHolder.awaitProcessingSource();

                // then
                page.waitForSelector("text=" + newContent,
                    new Page.WaitForSelectorOptions()
                        .setState(WaitForSelectorState.VISIBLE)
                        .setTimeout(5_000));
                expectedContents.add(newContent);
                assertThat(page.textContent("body"))
                    .contains(expectedContents);
            }
        } finally {
            consoleHolder.input("exit");
            consoleHolder.release();
            awaitTermination(mojoThread);
        }
    }

    // live.js detects changes against the headers from its first HEAD request on each page load.
    // It sends a second one only after it stores those headers. A change before that is not detected.
    private void awaitLiveReloadReady(Page page) {
        for (int i = 0; i < 2; i++) {
            page.waitForResponse(
                response -> "HEAD".equals(response.request().method()),
                () -> {
                });
        }
    }

    private Thread runMojoAsynchronously(File srcDir, File outputDir, int httpPort) {
        final AsciidoctorHttpMojo mojo = mockAsciidoctorHttpMojo();
        mojo.backend = "html5";
        mojo.sourceDirectory = srcDir;
        mojo.outputDirectory = outputDir;
        mojo.port = httpPort;
        mojo.interval = REFRESH_INTERVAL;
        mojo.home = "index";
        final Thread mojoThread = new Thread(() -> {
            try {
                mojo.execute();
            } catch (MojoExecutionException | MojoFailureException e) {
                throw new RuntimeException(e);
            }
        });
        mojoThread.start();
        return mojoThread;
    }

    private int getAvailablePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @SneakyThrows
    private void awaitTermination(Thread thread) {
        thread.join(30_000);
        if (thread.isAlive()) {
            throw new InterruptedException("Max wait time reached");
        }
    }
}
