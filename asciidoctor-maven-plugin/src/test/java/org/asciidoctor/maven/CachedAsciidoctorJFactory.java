package org.asciidoctor.maven;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.logging.Log;
import org.asciidoctor.Asciidoctor;

import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

class CachedAsciidoctorJFactory extends AsciidoctorJFactory {

    private Asciidoctor asciidoctor;

    @Override
    synchronized Asciidoctor create(String gemPath, Log log) throws MojoExecutionException {
        if (asciidoctor == null) {
            asciidoctor = spy(super.create(gemPath, log));
            doNothing().when(asciidoctor).close();
        }
        return asciidoctor;
    }
}
