package org.asciidoctor.maven.refresh;

import java.io.File;

import org.apache.commons.io.monitor.FileAlterationListenerAdaptor;

public abstract class AbstractFileAlterationListenerAdaptor extends FileAlterationListenerAdaptor {

    private final Runnable postAction;

    public AbstractFileAlterationListenerAdaptor(Runnable postAction) {
        this.postAction = postAction;
    }

    @Override
    public void onFileCreate(final File file) {
        processFile(file, "created");
        postAction.run();
    }

    @Override
    public void onFileChange(final File file) {
        processFile(file, "updated");
        postAction.run();
    }

    abstract void processFile(File file, String actionName);
}
