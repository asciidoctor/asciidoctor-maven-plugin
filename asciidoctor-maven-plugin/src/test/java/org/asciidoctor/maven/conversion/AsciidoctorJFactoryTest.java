package org.asciidoctor.maven.conversion;

import java.io.File;

import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.jruby.internal.JRubyRuntimeContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class AsciidoctorJFactoryTest {

    private final AsciidoctorJFactory factory = new AsciidoctorJFactory();

    @Test
    void should_create_instance_without_gem_path() {
        try (Asciidoctor asciidoctor = factory.create(null)) {
            assertThat(asciidoctor.convert("*bold*", Options.builder().build())).contains("<strong>bold</strong>");
        }
    }

    @Test
    void should_create_instance_with_gem_path(@TempDir File gemPath) {
        String normalizedGemPath = gemPath.getPath().replace('\\', '/');

        try (Asciidoctor asciidoctor = factory.create(gemPath.getPath())) {
            assertThat(JRubyRuntimeContext.get(asciidoctor).evalScriptlet("ENV['GEM_HOME']").toString())
                .isEqualTo(normalizedGemPath);
        }
    }
}
