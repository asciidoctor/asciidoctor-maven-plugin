package org.asciidoctor.maven.refresh;

import java.io.File;
import java.util.function.Consumer;

import org.apache.maven.plugin.logging.Log;

public class AsciidoctorConverterFileAlterationListenerAdaptor extends AbstractFileAlterationListenerAdaptor {

    private final Consumer<File> sourceConverter;

    public AsciidoctorConverterFileAlterationListenerAdaptor(Consumer<File> sourceConverter, Runnable postAction, Log log) {
        super(postAction, log);
        this.sourceConverter = sourceConverter;
    }

    @Override
    synchronized void processFile(File file, String actionName) {
        getLog().info(String.format("Source file %s %s", file.getAbsolutePath(), actionName));
        long timeInMillis = TimeCounter.timed(() -> sourceConverter.accept(file));
        getLog().info("Converted document in " + timeInMillis + "ms");
    }

}
