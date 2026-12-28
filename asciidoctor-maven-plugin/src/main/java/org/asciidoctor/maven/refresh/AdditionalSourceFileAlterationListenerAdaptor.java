package org.asciidoctor.maven.refresh;

import java.io.File;

import org.apache.maven.plugin.logging.Log;

public class AdditionalSourceFileAlterationListenerAdaptor extends AbstractFileAlterationListenerAdaptor {

    private final Runnable sourcesConverter;

    public AdditionalSourceFileAlterationListenerAdaptor(Runnable sourcesConverter, Runnable postAction, Log log) {
        super(postAction, log);
        this.sourcesConverter = sourcesConverter;
    }

    @Override
    synchronized void processFile(File file, String actionName) {
        getLog().info(String.format("Additional source file %s %s", file.getAbsolutePath(), actionName));
        getLog().info("Full refresh");
        long timeInMillis = TimeCounter.timed(sourcesConverter);
        getLog().info("Converted document(s) in " + timeInMillis + "ms");
    }

}
