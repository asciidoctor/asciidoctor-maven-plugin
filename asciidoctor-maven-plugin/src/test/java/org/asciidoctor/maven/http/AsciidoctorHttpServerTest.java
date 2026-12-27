package org.asciidoctor.maven.http;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.BindException;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lombok.SneakyThrows;
import lombok.Value;
import org.apache.commons.io.IOUtils;
import org.apache.maven.plugin.logging.Log;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static java.net.HttpURLConnection.HTTP_BAD_METHOD;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_OK;
import static org.asciidoctor.maven.io.TestFilesHelper.createFileWithContent;
import static org.asciidoctor.maven.io.TestFilesHelper.newOutputTestDirectory;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assumptions.assumeThat;

class AsciidoctorHttpServerTest {

    private static final int TIMEOUT_MILLIS = 5_000;

    @Test
    void should_start_and_stop_server() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        final String defaultUrl = "http://localhost:" + port + "/index";

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse responseWhileStarted = doHttpGet(defaultUrl);
        server.stop();
        final HttpResponse responseOnceStopped = doHttpGet(defaultUrl);

        // then
        assertThat(responseWhileStarted)
                .isEqualTo(HttpResponse.notFound());
        assertThat(responseOnceStopped.getError())
                .isInstanceOf(ConnectException.class)
                .hasMessageStartingWith("Connection refuse");
    }

    @Test
    void should_return_404_when_resource_does_not_exist() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        final String resource = "http://localhost:" + port + "/" + UUID.randomUUID();

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpGet(resource);

        // then
        assertThat(response)
                .isEqualTo(HttpResponse.notFound());

        // cleanup
        server.stop();
    }

    @Test
    void should_return_405_when_method_is_not_GET_or_HEAD() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        final String resource = "http://localhost:" + port + "/" + UUID.randomUUID();

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpPost(resource);

        // then
        assertThat(response.getStatus())
                .isEqualTo(HTTP_BAD_METHOD);
        assertThat(response.getMessage())
                .isEqualTo("Method Not Allowed");

        // cleanup
        server.stop();
    }

    @Test
    void should_return_200_when_method_is_HEAD_and_resource_exists() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        final String testContent = "<body>Test HTML</body>";
        createFileWithContent(outputDir, "index.html", testContent);
        final String existingResource = "http://localhost:" + port + "/index";

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpHead(existingResource);
        final HttpResponse getResponse = doHttpGet(existingResource);

        // then
        assertThat(response.getStatus())
                .isEqualTo(HTTP_OK);
        assertThat(response.getMessage())
                .isEqualTo("OK");
        assertThat(response.getLastModified())
                .isEqualTo(getResponse.getLastModified())
                .isNotBlank();
        assertThat(response.getContentType())
                .isEqualTo("text/html");

        // cleanup
        server.stop();
    }

    @Test
    void should_return_404_when_method_is_HEAD_does_not_exists() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        final String existingResource = "http://localhost:" + port + "/" + UUID.randomUUID();

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpHead(existingResource);

        // then
        assertThat(response.getStatus())
                .isEqualTo(HTTP_NOT_FOUND);
        assertThat(response.getMessage())
                .isEqualTo("Not Found");

        // cleanup
        server.stop();
    }

    @Test
    void should_return_modified_html_content_without_modifying_original() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        final String testContent = "<body>Test HTML</body>";
        createFileWithContent(outputDir, "index.html", testContent);
        final String existingResource = "http://localhost:" + port + "/index";

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpGet(existingResource);

        // then
        assertThat(response.getStatus())
                .isEqualTo(HTTP_OK);
        assertThat(response.getMessage())
                .isEqualTo("OK");
        assertThat(response.getContent())
                .isEqualTo("<body>Test HTML<script src=\"https://livejs.com/live.js#html\"></script></body>");

        // cleanup
        server.stop();
    }

    @Test
    void should_return_non_html_content_without_modifications() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        final String testContent = "almost-a-css {}";
        createFileWithContent(outputDir, "styles.css", testContent);
        final String existingResource = "http://localhost:" + port + "/styles.css";

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpGet(existingResource);

        // then
        assertThat(response.getStatus())
                .isEqualTo(HTTP_OK);
        assertThat(response.getMessage())
                .isEqualTo("OK");
        assertThat(response.getContent())
                .isEqualTo(testContent);

        // cleanup
        server.stop();
    }

    @Test
    void should_return_default_resource_when_url_is_root() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        final String defaultResource = "my_default.html";
        createFileWithContent(outputDir, defaultResource);
        final String existingResource = "http://localhost:" + port;

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, defaultResource)
                        .start();

        final HttpResponse response = doHttpGet(existingResource);

        // then
        assertThat(response.getStatus())
                .isEqualTo(HTTP_OK);
        assertThat(response.getMessage())
                .isEqualTo("OK");
        assertThat(response.getContent())
                .isEqualTo("Test content");

        // cleanup
        server.stop();
    }

    @Test
    @SneakyThrows
    void should_fail_when_port_is_in_use() {
        // given
        final File outputDir = newOutputTestDirectory();

        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            final AsciidoctorHttpServer server =
                    new AsciidoctorHttpServer(Mockito.mock(Log.class), socket.getLocalPort(), outputDir, "index");

            // when / then
            assertThatThrownBy(server::start)
                    .isInstanceOf(UncheckedIOException.class)
                    .hasCauseInstanceOf(BindException.class);
        }
    }

    @Test
    void should_return_200_when_resource_is_empty() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        createFileWithContent(outputDir, "empty.css", "");

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpGet("http://localhost:" + port + "/empty.css");

        // then
        assertThat(response.getStatus())
                .isEqualTo(HTTP_OK);
        assertThat(response.getContent())
                .isEmpty();

        // cleanup
        server.stop();
    }

    @Test
    void should_return_resource_when_url_has_encoded_characters_and_query() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        createFileWithContent(outputDir, "my styles.css", "almost-a-css {}");

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpGet("http://localhost:" + port + "/my%20styles.css?v=1.0");

        // then
        assertThat(response.getStatus())
                .isEqualTo(HTTP_OK);
        assertThat(response.getContent())
                .isEqualTo("almost-a-css {}");

        // cleanup
        server.stop();
    }

    @Test
    void should_return_404_when_resource_is_outside_of_the_working_directory() {
        // given
        int port = randomPort();
        final File parentDir = newOutputTestDirectory();
        final File outputDir = new File(parentDir, "output");
        outputDir.mkdirs();
        createFileWithContent(parentDir, "private.css", "almost-a-css {}");

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse response = doHttpGet("http://localhost:" + port + "/../private.css");
        final HttpResponse encodedResponse = doHttpGet("http://localhost:" + port + "/%2e%2e/private.css");

        // then
        assertThat(response)
                .isEqualTo(HttpResponse.notFound());
        assertThat(encodedResponse)
                .isEqualTo(HttpResponse.notFound());

        // cleanup
        server.stop();
    }

    @Test
    @SneakyThrows
    void should_respond_when_other_clients_are_stalled() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        createFileWithContent(outputDir, "styles.css", "almost-a-css {}");
        final int stalledClients = Runtime.getRuntime().availableProcessors() * 2 + 10;
        final List<Socket> sockets = new ArrayList<>();

        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        try {
            for (int i = 0; i < stalledClients; i++) {
                final Socket socket = new Socket("localhost", port);
                sockets.add(socket);
                // The request has no end of headers, thus the server waits for more data.
                socket.getOutputStream().write("GET /styles.css HTTP/1.1\r\n".getBytes(StandardCharsets.US_ASCII));
            }

            // when
            final HttpResponse response = doHttpGet("http://localhost:" + port + "/styles.css");

            // then
            assertThat(response.getError())
                    .isNull();
            assertThat(response.getStatus())
                    .isEqualTo(HTTP_OK);
            assertThat(response.getContent())
                    .isEqualTo("almost-a-css {}");
        } finally {
            // cleanup
            for (Socket socket : sockets) {
                socket.close();
            }
            server.stop();
        }
    }

    @Test
    void should_return_404_when_path_is_invalid() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        // No platform accepts the NUL character in a path.
        final HttpResponse response = doHttpGet("http://localhost:" + port + "/%00.html");

        // then
        assertThat(response)
                .isEqualTo(HttpResponse.notFound());

        // cleanup
        server.stop();
    }

    @Test
    void should_not_respond_on_network_addresses() {
        // given
        final Optional<String> networkAddress = findNetworkAddress();
        assumeThat(networkAddress).isPresent();

        int port = randomPort();
        final File outputDir = newOutputTestDirectory();
        createFileWithContent(outputDir, "styles.css", "almost-a-css {}");

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();

        final HttpResponse localResponse = doHttpGet("http://localhost:" + port + "/styles.css");
        final HttpResponse networkResponse = doHttpGet("http://" + networkAddress.get() + ":" + port + "/styles.css");
        server.stop();

        // then
        assertThat(localResponse.getStatus())
                .isEqualTo(HTTP_OK);
        // A firewall can cause a timeout, not a refused connection.
        assertThat(networkResponse.getError())
                .isInstanceOf(IOException.class);
    }

    @Test
    void should_not_set_the_nodelay_system_property() {
        // given
        int port = randomPort();
        final File outputDir = newOutputTestDirectory();

        // when
        final AsciidoctorHttpServer server =
                new AsciidoctorHttpServer(Mockito.mock(Log.class), port, outputDir, "index")
                        .start();
        server.stop();

        // then
        // System properties have an effect on the full JVM, which other plugins and builds can share.
        assertThat(System.getProperty("sun.net.httpserver.nodelay"))
                .isNull();
    }

    @SneakyThrows
    private Optional<String> findNetworkAddress() {
        return NetworkInterface.networkInterfaces()
                .flatMap(NetworkInterface::inetAddresses)
                .filter(address -> address instanceof Inet4Address && !address.isLoopbackAddress())
                .map(InetAddress::getHostAddress)
                .findFirst();
    }

    @SneakyThrows
    private int randomPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private HttpResponse doHttpGet(String url) {
        return doHttp(url, "GET");
    }

    private HttpResponse doHttpPost(String url) {
        return doHttp(url, "POST");
    }

    private HttpResponse doHttpHead(String url) {
        return doHttp(url, "HEAD");
    }

    @SneakyThrows
    private HttpResponse doHttp(String url, String method) {
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            connection.connect();
            int status = connection.getResponseCode();

            // due to HttpURLConnection returning FileNotFound exception on 404
            if (status == 404)
                return HttpResponse.successful(status, connection.getResponseMessage(), null, null, null);

            InputStream is = (status >= 200 && status < 206)
                    ? connection.getInputStream()
                    : connection.getErrorStream();
            // getErrorStream returns null when the error response has no body
            return HttpResponse.successful(
                    status,
                    connection.getResponseMessage(),
                    connection.getContentType(),
                    connection.getHeaderField("Last-Modified"),
                    is == null ? "" : IOUtils.toString(is, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return HttpResponse.withError(e);
        }
    }

    @Value
    static class HttpResponse {
        Integer status;
        String message;
        String contentType;
        String lastModified;
        String content;

        Exception error;

        static HttpResponse successful(int status, String message, String contentType, String lastModified, String content) {
            return new HttpResponse(status, message, contentType, lastModified, content, null);
        }

        static HttpResponse withError(Exception e) {
            return new HttpResponse(null, null, null, null, null, e);
        }

        static HttpResponse notFound() {
            return successful(HTTP_NOT_FOUND, "Not Found", null, null, null);
        }
    }
}
