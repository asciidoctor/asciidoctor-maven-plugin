package org.asciidoctor.maven.refresh;

import java.io.File;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AdditionalSourceFileAlterationListenerAdaptor extends AbstractFileAlterationListenerAdaptor {

    private static final Logger logger = LoggerFactory.getLogger(AdditionalSourceFileAlterationListenerAdaptor.class);

    private final Runnable sourcesConverter;

    public AdditionalSourceFileAlterationListenerAdaptor(Runnable sourcesConverter, Runnable postAction) {
        super(postAction);
        this.sourcesConverter = sourcesConverter;
    }

    @Override
    synchronized void processFile(File file, String actionName) {
        logger.info("Additional source file {} {}", file.getAbsolutePath(), actionName);
        logger.info("Full refresh");
        long timeInMillis = TimeCounter.timed(sourcesConverter);
        logger.info("Converted document(s) in {}ms", timeInMillis);
    }

}
