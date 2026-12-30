package org.asciidoctor.maven;

import javax.inject.Inject;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.asciidoctor.maven.sources.SourceDirectoryFinder.DEFAULT_SOURCE_DIR;

import org.apache.commons.io.FilenameUtils;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.OptionsBuilder;
import org.asciidoctor.maven.conversion.AsciidoctorJFactory;
import org.asciidoctor.maven.conversion.AsciidoctorOptionsFactory;
import org.asciidoctor.maven.conversion.AttributesConfiguration;
import org.asciidoctor.maven.conversion.OptionsConfiguration;
import org.asciidoctor.maven.extensions.AsciidoctorJExtensionRegistry;
import org.asciidoctor.maven.extensions.ExtensionConfiguration;
import org.asciidoctor.maven.extensions.ExtensionRegistry;
import org.asciidoctor.maven.log.LogHandler;
import org.asciidoctor.maven.log.LogRecordFormatter;
import org.asciidoctor.maven.log.LogRecordsProcessors;
import org.asciidoctor.maven.log.MemoryLogHandler;
import org.asciidoctor.maven.resources.Resource;
import org.asciidoctor.maven.resources.ResourcesConfiguration;
import org.asciidoctor.maven.resources.ResourcesProcessor;
import org.asciidoctor.maven.sources.SourceDirectoryFinder;
import org.asciidoctor.maven.sources.SourceDocumentFinder;
import org.asciidoctor.maven.sources.SourceDocumentSelector;
import org.asciidoctor.maven.sources.Sources;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


/**
 * Basic maven plugin goal to convert AsciiDoc files using AsciidoctorJ.
 */
@Mojo(name = "process-asciidoc", threadSafe = true)
public class AsciidoctorMojo extends AbstractMojo {

    private static final Logger logger = LoggerFactory.getLogger(AsciidoctorMojo.class);

    @Parameter(property = AsciidoctorMaven.PREFIX + "sourceDirectory", defaultValue = "${basedir}/" + DEFAULT_SOURCE_DIR)
    protected File sourceDirectory;

    @Parameter(property = AsciidoctorMaven.PREFIX + "outputDirectory", defaultValue = "${project.build.directory}/generated-docs")
    protected File outputDirectory;

    @Parameter(property = AsciidoctorMaven.PREFIX + "outputFile")
    protected File outputFile;

    @Parameter(property = AsciidoctorMaven.PREFIX + "preserveDirectories", defaultValue = "false")
    protected boolean preserveDirectories;

    @Parameter(property = AsciidoctorMaven.PREFIX + "relativeBaseDir", defaultValue = "false")
    protected boolean relativeBaseDir;

    @Parameter(property = AsciidoctorMaven.PREFIX + "projectDirectory", defaultValue = "${basedir}")
    protected File projectDirectory;

    @Parameter(property = AsciidoctorMaven.PREFIX + "rootDir", defaultValue = "${basedir}")
    protected File rootDir;

    @Parameter(property = AsciidoctorMaven.PREFIX + "baseDir")
    protected File baseDir;

    @Parameter(property = AsciidoctorMaven.PREFIX + "skip", defaultValue = "false")
    protected boolean skip;

    @Parameter(property = AsciidoctorMaven.PREFIX + "gemPath")
    protected String gemPath;

    @Parameter(property = AsciidoctorMaven.PREFIX + "requires")
    protected List<String> requires = new ArrayList<>();

    @Parameter
    protected Map<String, Object> attributes = new HashMap<>();

    @Parameter(property = AsciidoctorMaven.PREFIX + Options.ATTRIBUTES)
    protected String attributesChain;

    @Parameter(property = AsciidoctorMaven.PREFIX + Options.BACKEND, defaultValue = "html5")
    protected String backend;

    @Parameter(property = AsciidoctorMaven.PREFIX + Options.DOCTYPE)
    protected String doctype;

    @Parameter(property = AsciidoctorMaven.PREFIX + Options.ERUBY)
    protected String eruby;

    @Parameter(property = AsciidoctorMaven.PREFIX + "standalone", defaultValue = "true")
    protected boolean standalone;

    @Parameter(property = AsciidoctorMaven.PREFIX + "templateDirs")
    protected List<File> templateDirs = new ArrayList<>();

    @Parameter(property = AsciidoctorMaven.PREFIX + "templateEngine")
    protected String templateEngine;

    @Parameter(property = AsciidoctorMaven.PREFIX + "templateCache", defaultValue = "true")
    protected boolean templateCache;

    @Parameter
    protected Sources sources = new Sources();

    // Only for the command line, in the POM use 'sources'
    @Parameter(property = AsciidoctorMaven.PREFIX + "sources.includes")
    protected List<String> sourcesIncludes = new ArrayList<>();

    // Only for the command line, in the POM use 'sources'
    @Parameter(property = AsciidoctorMaven.PREFIX + "sources.excludes")
    protected List<String> sourcesExcludes = new ArrayList<>();

    @Parameter(property = AsciidoctorMaven.PREFIX + "sourcemap", defaultValue = "false")
    protected boolean sourcemap;

    @Parameter(property = AsciidoctorMaven.PREFIX + "catalogAssets", defaultValue = "false")
    protected boolean catalogAssets;

    @Parameter
    protected List<ExtensionConfiguration> extensions = new ArrayList<>();

    @Parameter(property = AsciidoctorMaven.PREFIX + "embedAssets", defaultValue = "false")
    protected boolean embedAssets;

    // List of resources to copy to the output directory (e.g., images, css). By default, everything is copied
    @Parameter
    protected List<Resource> resources;

    @Parameter(property = AsciidoctorMaven.PREFIX + "verbose", defaultValue = "false")
    protected boolean enableVerbose;

    @Parameter
    private LogHandler logHandler = new LogHandler();

    @Inject
    protected MavenProject project;

    private final AsciidoctorJFactory asciidoctorJFactory;
    private final AsciidoctorOptionsFactory asciidoctorOptionsFactory;
    private final SourceDocumentFinder finder;
    protected final ResourcesProcessor resourcesProcessor;

    @Inject
    public AsciidoctorMojo(AsciidoctorJFactory asciidoctorJFactory,
                           AsciidoctorOptionsFactory asciidoctorOptionsFactory,
                           SourceDocumentFinder finder,
                           ResourcesProcessor resourcesProcessor) {
        this.asciidoctorJFactory = asciidoctorJFactory;
        this.asciidoctorOptionsFactory = asciidoctorOptionsFactory;
        this.finder = finder;
        this.resourcesProcessor = resourcesProcessor;
    }

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        processAllSources(resourcesProcessor);
    }

    protected boolean doSkip() {
        if (skip) {
            logger.info("AsciiDoc processing is skipped.");
        }
        return skip;
    }

    /**
     * Converts all found AsciiDoc sources according to mojo rules.
     *
     * @param resourcesProcessor Behavior to apply for resources.
     * @throws MojoExecutionException If requirements are not met
     */
    protected void processAllSources(ResourcesProcessor resourcesProcessor) throws MojoExecutionException {
        processSources(null, resourcesProcessor);
    }

    /**
     * Converts a collection of AsciiDoc sources.
     *
     * @param sourceFiles        Collection of source files to convert.
     * @param resourcesProcessor Behavior to apply for resources.
     * @throws MojoExecutionException If requirements are not met
     */
    protected void processSources(List<File> sourceFiles, ResourcesProcessor resourcesProcessor) throws MojoExecutionException {
        if (doSkip()) {
            return;
        }

        if (sourceDirectory == null) {
            throw new MojoExecutionException("Required parameter 'asciidoctor.sourceDirectory' not set.");
        }

        Optional<File> sourceDirectoryCandidate = findSourceDirectory();
        if (!sourceDirectoryCandidate.isPresent()) {
            logger.info("No sourceDirectory found. Skipping processing");
            return;
        }

        if (sourceFiles == null) {
            sourceFiles = findSourceFiles(sourceDirectoryCandidate.get());
        }
        if (sourceFiles.isEmpty()) {
            logger.info("No sources found. Skipping processing");
            return;
        }

        if (!ensureOutputExists()) {
            logger.error("Can't create {}", outputDirectory.getPath());
            return;
        }

        // Validate resources to avoid errors later on
        if (resources != null) {
            for (Resource resource : resources) {
                if (resource.getDirectory() == null || resource.getDirectory().isEmpty()) {
                    throw new MojoExecutionException("Found empty resource directory");
                }
            }
        }

        // Close the instance after the conversion to release the JRuby runtime.
        // Otherwise, it (and through the LogHandler this mojo, the MavenProject and the MavenSession)
        // stays reachable in long-lived JVMs such as the Maven Daemon (mvnd).
        try (Asciidoctor asciidoctor = asciidoctorJFactory.create(gemPath)) {
            if (enableVerbose) {
                asciidoctor.requireLibrary("enable_verbose.rb");
            }
            asciidoctor.requireLibraries(requires);

            ExtensionRegistry extensionRegistry = new AsciidoctorJExtensionRegistry(asciidoctor);
            for (ExtensionConfiguration extension : extensions) {
                try {
                    extensionRegistry.register(extension.getClassName(), extension.getBlockName());
                } catch (Exception e) {
                    throw new MojoExecutionException(e.getMessage(), e);
                }
            }

            OptionsBuilder optionsBuilder = asciidoctorOptionsFactory.create(createOptionsConfiguration(), createAttributesConfiguration());

            // Copy output resources
            final File sourceDir = sourceDirectoryCandidate.get();
            resourcesProcessor.process(sourceDir, outputDirectory, createResourcesConfiguration(sourceFiles));

            // register LogHandler to capture asciidoctor messages
            final MemoryLogHandler memoryLogHandler = new MemoryLogHandler(logHandler.getOutputToConsole(),
                logRecord -> logger.info(LogRecordFormatter.format(logRecord, sourceDir)));
            asciidoctor.registerLogHandler(memoryLogHandler);
            // disable default console output of AsciidoctorJ
            java.util.logging.Logger.getLogger("asciidoctor").setUseParentHandlers(false);

            try {
                final Set<File> uniquePaths = new HashSet<>();
                for (int i = 0; i < sourceFiles.size(); i++) {
                    final File source = sourceFiles.get(i);
                    final Destination destination = setDestinationPaths(source, optionsBuilder, sourceDir, this);
                    final File destinationPath = destination.path;
                    if (!uniquePaths.add(destinationPath)) {
                        String destinationFile = destinationPath.getAbsolutePath();
                        if (!destination.isOutput) {
                            String baseName = FilenameUtils.getBaseName(destinationPath.getName());
                            destinationFile = destinationPath.getParentFile().getAbsolutePath() + File.separator + baseName + ".*";
                        }
                        logger.warn("Duplicated destination found: overwriting file: {}", destinationFile);
                    }

                    boolean processLogRecords = logHandler.getFailFast() || (i == (sourceFiles.size() - 1));
                    convertFile(asciidoctor, optionsBuilder.build(), source, sourceDir, memoryLogHandler, processLogRecords);
                }
            } finally {
                asciidoctor.unregisterLogHandler(memoryLogHandler);
            }
        }
    }

    OptionsConfiguration createOptionsConfiguration() {
        return new OptionsConfiguration(
            backend,
            doctype,
            eruby,
            standalone,
            sourcemap,
            catalogAssets,
            templateDirs,
            templateEngine,
            templateCache);
    }

    AttributesConfiguration createAttributesConfiguration() {
        return new AttributesConfiguration(
            embedAssets,
            attributes,
            attributesChain,
            project.getProperties());
    }

    ResourcesConfiguration createResourcesConfiguration(List<File> sourceDocuments) {
        return new ResourcesConfiguration(projectDirectory, sourceDocuments, resources);
    }

    SourceDocumentSelector createSourceDocumentSelector() {
        // same as other options, the command line does not replace the values in the POM
        return new SourceDocumentSelector(
            sources.getIncludes().isEmpty() ? sourcesIncludes : sources.getIncludes(),
            sources.getExcludes().isEmpty() ? sourcesExcludes : sources.getExcludes());
    }

    private void processLogRecords(File sourceDir, MemoryLogHandler memoryLogHandler) throws MojoExecutionException {
        try {
            // process log messages according to mojo configuration
            new LogRecordsProcessors(logHandler, sourceDir, logger::error)
                .processLogRecords(memoryLogHandler);
        } catch (Exception exception) {
            throw new MojoExecutionException(exception.getMessage());
        }
    }

    protected Optional<File> findSourceDirectory() {
        Optional<File> sourceDirCandidate = new SourceDirectoryFinder(sourceDirectory, project.getBasedir(),
            candidate -> {
                String candidateName = candidate.toString();
                if (isRelativePath(candidateName)) candidateName = candidateName.substring(2);
                logger.info("sourceDirectory {} does not exist", candidateName);
            })
            .find();

        return sourceDirCandidate;
    }

    private boolean isRelativePath(String candidateName) {
        return candidateName.startsWith("./") || candidateName.startsWith(".\\");
    }

    /**
     * Updates optionsBuilder's baseDir and toDir accordingly to the conversion configuration.
     *
     * @param sourceFile      AsciiDoc source file to process.
     * @param optionsBuilder  Asciidoctor options to be updated.
     * @param sourceDirectory Source directory configured (`sourceFile` may include relative path).
     * @param configuration   AsciidoctorMojo containing conversion configuration.
     * @return the final destination file path.
     * @throws MojoExecutionException If output is not valid
     */
    public Destination setDestinationPaths(final File sourceFile, final OptionsBuilder optionsBuilder, final File sourceDirectory,
                                           final AsciidoctorMojo configuration) throws MojoExecutionException {
        try {
            if (configuration.baseDir != null) {
                optionsBuilder.baseDir(configuration.baseDir);
            } else {
                // when preserveDirectories == false, parent and sourceDirectory are the same
                if (configuration.relativeBaseDir) {
                    optionsBuilder.baseDir(sourceFile.getParentFile());
                } else {
                    optionsBuilder.baseDir(sourceDirectory);
                }
            }
            final File outputDir = configuration.outputDirectory;
            if (configuration.preserveDirectories) {
                final String candidatePath = sourceFile.getParentFile().getCanonicalPath().substring(sourceDirectory.getCanonicalPath().length());
                final File relativePath = new File(outputDir.getCanonicalPath() + candidatePath);
                optionsBuilder.toDir(relativePath);
            } else {
                optionsBuilder.toDir(outputDir);
            }
            final File outputFile = configuration.outputFile;
            final String toDir = (String) optionsBuilder.build().map().get(Options.TO_DIR);
            if (outputFile != null) {
                // allow overriding the output file name
                optionsBuilder.toFile(outputFile);
                return outputFile.isAbsolute()
                    ? new Destination(outputFile, true)
                    : new Destination(new File(toDir, outputFile.getPath()), true);
            } else {
                return new Destination(new File(toDir, sourceFile.getName()), false);
            }
        } catch (IOException e) {
            throw new MojoExecutionException("Unable to locate output directory", e);
        }
    }

    class Destination {
        final File path;
        // Whether path is the actual output file or an approximation
        final boolean isOutput;

        Destination(File destination, boolean isSource) {
            this.path = destination;
            this.isOutput = isSource;
        }
    }

    protected List<File> findSourceFiles(File sourceDirectory) {
        return finder.find(sourceDirectory.toPath(), createSourceDocumentSelector());
    }

    private void convertFile(Asciidoctor asciidoctor, Options options, File f, File sourceDir, MemoryLogHandler memoryLogHandler, boolean processLogRecords) throws MojoExecutionException {
        memoryLogHandler.setCurrentFile(f);
        asciidoctor.convertFile(f, options);
        logConvertedFile(f);
        if (processLogRecords) {
            processLogRecords(sourceDir, memoryLogHandler);
        }
    }

    protected void logConvertedFile(File f) {
        logger.info("Converted {}", f.getAbsolutePath());
    }

    protected boolean ensureOutputExists() {
        if (!outputDirectory.exists()) {
            return outputDirectory.mkdirs();
        }
        return true;
    }

    /**
     * Maven sets it as an absolute path relative to project root.
     * Using a string circumvents it.
     * Maven properties (e.g. ${project.build.directory}) are resolved as string into absolute paths.
     *
     * @param outputFile output file path
     */
    public void setOutputFile(String outputFile) {
        this.outputFile = new File(outputFile);
    }
}
