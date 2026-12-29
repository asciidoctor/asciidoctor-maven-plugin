package org.asciidoctor.maven.refresh;

import java.io.File;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AsciidoctorConverterFileAlterationListenerAdaptor extends AbstractFileAlterationListenerAdaptor {

    private static final Logger logger = LoggerFactory.getLogger(AsciidoctorConverterFileAlterationListenerAdaptor.class);

    private final Consumer<File> sourceConverter;

    public AsciidoctorConverterFileAlterationListenerAdaptor(Consumer<File> sourceConverter, Runnable postAction) {
        super(postAction);
        this.sourceConverter = sourceConverter;
    }

    @Override
    synchronized void processFile(File file, String actionName) {
        logger.info("Source file {} {}", file.getAbsolutePath(), actionName);
        long timeInMillis = TimeCounter.timed(() -> sourceConverter.accept(file));
        logger.info("Converted document in {}ms", timeInMillis);
    }

}
