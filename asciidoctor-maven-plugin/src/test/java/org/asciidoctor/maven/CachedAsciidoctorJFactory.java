package org.asciidoctor.maven;

import org.apache.maven.plugin.MojoExecutionException;
import org.asciidoctor.Asciidoctor;

import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

class CachedAsciidoctorJFactory extends AsciidoctorJFactory {

    private Asciidoctor asciidoctor;

    @Override
    synchronized Asciidoctor create(String gemPath) throws MojoExecutionException {
        if (asciidoctor == null) {
            asciidoctor = spy(super.create(gemPath));
            doNothing().when(asciidoctor).close();
        }
        return asciidoctor;
    }
}
