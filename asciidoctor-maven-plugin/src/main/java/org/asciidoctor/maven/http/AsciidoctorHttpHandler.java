package org.asciidoctor.maven.http;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.apache.commons.io.FileUtils;

class AsciidoctorHttpHandler implements HttpHandler {

    private static final String HTML_MEDIA_TYPE = "text/html";
    private static final String HTML_EXTENSION = ".html";
    private static final String NOT_FOUND_PAGE = "<html><body>File not found: %s</body></html>";

    private static final String METHOD_GET = "GET";
    private static final String METHOD_HEAD = "HEAD";
    private static final String HEADER_CONTENT_TYPE = "Content-Type";
    private static final String HEADER_LAST_MODIFIED = "Last-Modified";

    private static final int NO_BODY = -1;

    private final File directory;
    private final String defaultPage;

    AsciidoctorHttpHandler(final File workDir, final String defaultPage) {
        this.directory = workDir;

        if (defaultPage.contains(".")) {
            this.defaultPage = defaultPage;
        } else {
            this.defaultPage = addDefaultExtension(defaultPage);
        }
    }

    @Override
    public void handle(final HttpExchange exchange) throws IOException {
        try (exchange) {
            final String method = exchange.getRequestMethod();

            if (!METHOD_GET.equals(method) && !METHOD_HEAD.equals(method)) {
                exchange.sendResponseHeaders(HttpURLConnection.HTTP_BAD_METHOD, NO_BODY);
                return;
            }

            final URI uri = exchange.getRequestURI();
            final File file = deduceFile(uri.getPath());

            if (!isInDirectory(file) || !file.isFile()) {
                // The raw path is percent-encoded, so it cannot add HTML tags to the page.
                final String body = String.format(NOT_FOUND_PAGE, uri.getRawPath());
                exchange.getResponseHeaders().set(HEADER_CONTENT_TYPE, HTML_MEDIA_TYPE);
                send(exchange, HttpURLConnection.HTTP_NOT_FOUND, body.getBytes(StandardCharsets.UTF_8));
                return;
            }

            setResponseHeaders(exchange.getResponseHeaders(), file);

            // live.js polls with HEAD requests and compares Last-Modified across polls to detect changes.
            final byte[] body = METHOD_HEAD.equals(method) ? new byte[0] : readContent(file);
            send(exchange, HttpURLConnection.HTTP_OK, body);
        }
    }

    private static byte[] readContent(final File file) throws IOException {
        if (file.getName().endsWith("html")) {
            final String content = FileUtils.readFileToString(file, StandardCharsets.UTF_8);
            return addRefreshing(content).getBytes(StandardCharsets.UTF_8);
        }
        return FileUtils.readFileToByteArray(file);
    }

    private static String addRefreshing(final String html) {
        return html.replace("</body>", "<script src=\"https://livejs.com/live.js#html\"></script></body>");
    }

    private static String httpDate(final long millis) {
        return DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC));
    }

    private static void setResponseHeaders(final Headers headers, final File file) {
        headers.set(HEADER_CONTENT_TYPE, mediaType(file.getName()));
        headers.set(HEADER_LAST_MODIFIED, httpDate(file.lastModified()));
    }

    private void send(final HttpExchange exchange, final int status, final byte[] body) throws IOException {
        // For the JDK server, a length of 0 means "chunked response", not "empty response".
        if (body.length == 0 || METHOD_HEAD.equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(status, NO_BODY);
            return;
        }
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    private File deduceFile(final String path) {
        if (path.isEmpty() || "/".equals(path)) {
            return new File(directory, defaultPage);
        }

        return new File(directory, path.contains(".") ? path : addDefaultExtension(path));
    }

    private boolean isInDirectory(final File file) {
        final Path root = directory.toPath().toAbsolutePath().normalize();
        try {
            return file.toPath().toAbsolutePath().normalize().startsWith(root);
        } catch (final InvalidPathException e) {
            return false;
        }
    }

    private static String addDefaultExtension(String path) {
        return path + HTML_EXTENSION;
    }

    private static String mediaType(final String name) {
        if (name.endsWith(HTML_EXTENSION)) {
            return HTML_MEDIA_TYPE;
        }
        if (name.endsWith(".js")) {
            return "text/javascript";
        }
        if (name.endsWith(".css")) {
            return "text/css";
        }
        if (name.endsWith(".png")) {
            return "image/png";
        }
        if (name.endsWith(".gif")) {
            return "image/gif";
        }
        if (name.endsWith(".jpeg") || name.endsWith(".jpg")) {
            return "image/jpeg";
        }
        return "application/octet-stream";
    }
}
