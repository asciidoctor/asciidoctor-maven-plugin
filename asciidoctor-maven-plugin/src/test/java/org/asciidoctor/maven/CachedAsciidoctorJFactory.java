package org.asciidoctor.maven;

import org.asciidoctor.Asciidoctor;
import org.asciidoctor.maven.conversion.AsciidoctorJFactory;

import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

class CachedAsciidoctorJFactory extends AsciidoctorJFactory {

    private Asciidoctor asciidoctor;

    @Override
    public synchronized Asciidoctor create(String gemPath) {
        if (asciidoctor == null) {
            asciidoctor = spy(super.create(gemPath));
            doNothing().when(asciidoctor).close();
        }
        return asciidoctor;
    }
}
