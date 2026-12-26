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
import org.apache.maven.plugin.logging.Log;

/**
 * HTTP server to expose AsciiDoc converted sources.
 */
public class AsciidoctorHttpServer {

    private static final String HOST = "localhost";
    private static final String THREAD_PREFIX = "asciidoctor-thread-";
    private static final String NO_DELAY_PROPERTY = "sun.net.httpserver.nodelay";

    static {
        if (System.getProperty(NO_DELAY_PROPERTY) == null) {
            System.setProperty(NO_DELAY_PROPERTY, "true");
        }
    }

    private final Log logger;
    private final int port;
    private final File workDir;
    private final String defaultPage;

    private HttpServer server;
    private ExecutorService executor;

    /**
     * Constructor.
     *
     * @param logger           server logger
     * @param port             server port
     * @param workingDirectory sources location
     * @param defaultPage      default page used for root (aka. index)
     */
    public AsciidoctorHttpServer(final Log logger, final int port, final File workingDirectory, final String defaultPage) {
        this.logger = logger;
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
        logger.info(String.format("Server started on http://%s:%s", HOST, port));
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
