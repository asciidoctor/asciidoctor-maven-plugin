package org.asciidoctor.maven.refresh;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.apache.maven.plugin.logging.SystemStreamLog;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AdditionalSourceFileAlterationListenerAdaptorTest {

    private final File file = new File("included.adoc");
    private final List<String> calls = new ArrayList<>();
    private final AdditionalSourceFileAlterationListenerAdaptor listener =
        new AdditionalSourceFileAlterationListenerAdaptor(() -> calls.add("convert-all"), () -> calls.add("post-action"), new SystemStreamLog());

    @Test
    void should_convert_all_sources_and_run_post_action_when_file_is_created() {
        listener.onFileCreate(file);

        assertThat(calls).containsExactly("convert-all", "post-action");
    }

    @Test
    void should_convert_all_sources_and_run_post_action_when_file_is_changed() {
        listener.onFileChange(file);

        assertThat(calls).containsExactly("convert-all", "post-action");
    }
}
