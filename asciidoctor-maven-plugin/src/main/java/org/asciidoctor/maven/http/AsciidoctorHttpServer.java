package org.asciidoctor.maven.http;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * HTTP server to expose AsciiDoc converted sources.
 */
public class AsciidoctorHttpServer {

    private static final Logger logger = LoggerFactory.getLogger(AsciidoctorHttpServer.class);

    private static final String HOST = "localhost";
    private static final String THREAD_PREFIX = "asciidoctor-thread-";

    private final int port;
    private final File workDir;
    private final String defaultPage;

    private HttpServer server;
    private ExecutorService executor;

    /**
     * Constructor.
     *
     * @param port             server port
     * @param workingDirectory sources location
     * @param defaultPage      default page used for root (aka. index)
     */
    public AsciidoctorHttpServer(final int port, final File workingDirectory, final String defaultPage) {
        this.port = port;
        this.workDir = workingDirectory;
        this.defaultPage = defaultPage;
    }

    /**
     * Start server.
     *
     * @return server instance
     */
    public AsciidoctorHttpServer start() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        } catch (final IOException e) {
            logger.error("Can't start HTTP server");
            throw new UncheckedIOException("Can't start HTTP server on port " + port, e);
        }

        final AtomicInteger threadId = new AtomicInteger(1);
        executor = Executors.newCachedThreadPool(
                runnable -> new Thread(runnable, THREAD_PREFIX + threadId.getAndIncrement()));
        server.setExecutor(executor);
        server.createContext("/", new AsciidoctorHttpHandler(workDir, defaultPage));
        server.start();
        logger.info("Server started on http://{}:{}", HOST, port);
        return this;
    }

    /**
     * Stop server.
     */
    public void stop() {
        logger.info("Server stopping...");
        server.stop(0);
        executor.shutdown();
        logger.info("Server stopped");
    }
}
