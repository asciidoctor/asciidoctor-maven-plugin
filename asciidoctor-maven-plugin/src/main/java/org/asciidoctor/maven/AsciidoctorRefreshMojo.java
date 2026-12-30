package org.asciidoctor.maven;

import javax.inject.Inject;
import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;
import java.util.StringJoiner;

import org.apache.commons.io.filefilter.FileFilterUtils;
import org.apache.commons.io.filefilter.IOFileFilter;
import org.apache.commons.io.filefilter.NameFileFilter;
import org.apache.commons.io.filefilter.RegexFileFilter;
import org.apache.commons.io.monitor.FileAlterationListener;
import org.apache.commons.io.monitor.FileAlterationMonitor;
import org.apache.commons.io.monitor.FileAlterationObserver;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.asciidoctor.maven.conversion.AsciidoctorJFactory;
import org.asciidoctor.maven.conversion.AsciidoctorOptionsFactory;
import org.asciidoctor.maven.refresh.AdditionalSourceFileAlterationListenerAdaptor;
import org.asciidoctor.maven.refresh.AsciidoctorConverterFileAlterationListenerAdaptor;
import org.asciidoctor.maven.refresh.ResourceCopyFileAlterationListenerAdaptor;
import org.asciidoctor.maven.refresh.ResourcesPatternBuilder;
import org.asciidoctor.maven.refresh.TimeCounter;
import org.asciidoctor.maven.resources.ResourcesProcessor;
import org.asciidoctor.maven.sources.SourceDocumentFinder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.asciidoctor.maven.commons.StringUtils.isNotBlank;
import static org.asciidoctor.maven.sources.SourceDocumentFinder.*;

@Mojo(name = "auto-refresh")
public class AsciidoctorRefreshMojo extends AsciidoctorMojo {

    private static final Logger logger = LoggerFactory.getLogger(AsciidoctorRefreshMojo.class);

    public static final String PREFIX = AsciidoctorMaven.PREFIX + "refresher.";

    private static final ResourcesProcessor EMPTY_RESOURCES_PROCESSOR = (sourcesDir, outputDir, configuration) -> {
    };

    @Parameter(property = PREFIX + "interval", defaultValue = "2000")
    protected int interval;

    @Parameter(property = PREFIX + "refreshOn")
    protected String refreshOn;

    private Collection<FileAlterationMonitor> monitors = null;

    @Inject
    public AsciidoctorRefreshMojo(AsciidoctorJFactory asciidoctorJFactory, AsciidoctorOptionsFactory asciidoctorOptionsFactory, SourceDocumentFinder finder, ResourcesProcessor defaultResourcesProcessor) {
        super(asciidoctorJFactory, asciidoctorOptionsFactory, finder, defaultResourcesProcessor);
    }

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        if (doSkip()) {
            return;
        }

        startPolling();
        doWork();
        doWait();
        stopMonitors();
    }

    protected void doWork() {
        long timeInMillis = TimeCounter.timed(() -> convertAllSources(resourcesProcessor));
        logger.info("Converted document(s) in {}ms", timeInMillis);
    }

    private void convertAllSources(ResourcesProcessor resourcesProcessor) {
        try {
            processAllSources(resourcesProcessor);
        } catch (MojoExecutionException | RuntimeException e) {
            logger.error("Could not convert document(s)", e);
        }
    }

    private void convertSource(File sourceFile) {
        try {
            processSources(List.of(sourceFile), EMPTY_RESOURCES_PROCESSOR);
        } catch (MojoExecutionException | RuntimeException e) {
            logger.error("Could not convert document: {}", sourceFile.getAbsolutePath(), e);
        }
    }

    protected void doWait() {
        showWaitMessage();

        String line;
        final Scanner scanner = new Scanner(System.in);
        while ((line = scanner.nextLine()) != null) {
            line = line.trim();
            if ("exit".equalsIgnoreCase(line) || "quit".equalsIgnoreCase(line)) {
                return;
            }

            if ("refresh".equalsIgnoreCase(line)) {
                doWork();
            } else {
                logger.warn("'{}' not understood, available commands are [quit, exit, refresh].", line);
            }
        }
    }

    private void showWaitMessage() {
        logger.info("Type [exit|quit] to exit and [refresh] to force a manual re-conversion.");
    }

    protected void stopMonitors() throws MojoExecutionException {
        if (monitors != null) {
            for (final FileAlterationMonitor monitor : monitors) {
                try {
                    monitor.stop();
                } catch (Exception e) {
                    throw new MojoExecutionException(e.getMessage(), e);
                }
            }
        }
    }

    protected void startPolling() throws MojoExecutionException {

        // TODO avoid duplication with AsciidoctorMojo
        final Optional<File> sourceDirectoryCandidate = findSourceDirectory();
        if (!sourceDirectoryCandidate.isPresent()) {
            logger.info("No sourceDirectory found. Skipping processing");
            return;
        }
        final File sourceDirectory = sourceDirectoryCandidate.get();

        final FileAlterationMonitor fileAlterationMonitor = new FileAlterationMonitor(interval);

        { // sources monitor
            final FileAlterationObserver observer = createObserver(sourceDirectory, buildSourcesFileFilter());
            final FileAlterationListener listener = new AsciidoctorConverterFileAlterationListenerAdaptor(this::convertSource, () -> showWaitMessage());

            observer.addListener(listener);
            fileAlterationMonitor.addObserver(observer);
        }

        { // included-sources monitor
            if (isNotBlank(refreshOn)) {
                final FileAlterationObserver observer = createObserver(sourceDirectory, new RegexFileFilter(refreshOn));
                final FileAlterationListener listener = new AdditionalSourceFileAlterationListenerAdaptor(() -> convertAllSources(EMPTY_RESOURCES_PROCESSOR), () -> showWaitMessage());

                observer.addListener(listener);
                fileAlterationMonitor.addObserver(observer);
            }
        }

        { // resources monitor
            final FileAlterationObserver observer = createObserver(sourceDirectory, buildResourcesFileFilter());
            final FileAlterationListener listener = new ResourceCopyFileAlterationListenerAdaptor(createResourcesConfiguration(), sourceDirectory, outputDirectory, () -> showWaitMessage());

            observer.addListener(listener);
            fileAlterationMonitor.addObserver(observer);
        }

        monitors = Collections.singletonList(fileAlterationMonitor);

        for (final FileAlterationMonitor monitor : monitors) {
            try {
                monitor.start();
            } catch (final Exception e) {
                throw new MojoExecutionException(e.getMessage(), e);
            }
        }
    }

    private FileAlterationObserver createObserver(File directory, FileFilter fileFilter) throws MojoExecutionException {
        try {
            return FileAlterationObserver.builder()
                    .setFile(directory)
                    .setFileFilter(fileFilter)
                    .get();
        } catch (IOException e) {
            throw new MojoExecutionException(e.getMessage(), e);
        }
    }

    private FileFilter buildResourcesFileFilter() {
        final String resourcesRegexPattern = new ResourcesPatternBuilder(sourceDocumentName, sourceDocumentExtensions).build();
        return FileFilterUtils.or(FileFilterUtils.directoryFileFilter(), new RegexFileFilter(resourcesRegexPattern));
    }

    private IOFileFilter buildSourcesFileFilter() {
        if (isNotBlank(sourceDocumentName))
            return new NameFileFilter(sourceDocumentName);

        if (!sourceDocumentExtensions.isEmpty()) {
            final StringJoiner stringJoiner = new StringJoiner("|", CUSTOM_FILE_EXTENSIONS_PATTERN_PREFIX, CUSTOM_FILE_EXTENSIONS_PATTERN_SUFFIX);
            for (String extension : sourceDocumentExtensions) {
                stringJoiner.add(extension);
            }
            return FileFilterUtils.or(FileFilterUtils.directoryFileFilter(), new RegexFileFilter(stringJoiner.toString()));
        }

        return FileFilterUtils.or(FileFilterUtils.directoryFileFilter(), new RegexFileFilter(STANDARD_FILE_EXTENSIONS_PATTERN));
    }

}
