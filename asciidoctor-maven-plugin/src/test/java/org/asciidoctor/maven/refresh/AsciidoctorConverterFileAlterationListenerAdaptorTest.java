package org.asciidoctor.maven.refresh;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.apache.maven.plugin.logging.SystemStreamLog;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AsciidoctorConverterFileAlterationListenerAdaptorTest {

    private final File file = new File("document.adoc");
    private final List<Object> calls = new ArrayList<>();
    private final AsciidoctorConverterFileAlterationListenerAdaptor listener =
        new AsciidoctorConverterFileAlterationListenerAdaptor(calls::add, () -> calls.add("post-action"), new SystemStreamLog());

    @Test
    void should_convert_only_the_file_and_run_post_action_when_file_is_created() {
        listener.onFileCreate(file);

        assertThat(calls).containsExactly(file, "post-action");
    }

    @Test
    void should_convert_only_the_file_and_run_post_action_when_file_is_changed() {
        listener.onFileChange(file);

        assertThat(calls).containsExactly(file, "post-action");
    }
}
