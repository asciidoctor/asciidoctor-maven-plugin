package org.asciidoctor.maven.site.parser.processors;

import java.io.StringWriter;
import java.util.Collections;
import java.util.List;

import org.apache.maven.doxia.sink.Sink;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.maven.site.parser.NodeProcessor;
import org.asciidoctor.maven.site.parser.NodeSinker;
import org.asciidoctor.maven.site.parser.processors.test.NodeProcessorTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.asciidoctor.maven.site.parser.processors.test.Html.p;
import static org.asciidoctor.maven.site.parser.processors.test.StringTestUtils.removeLineBreaks;
import static org.assertj.core.api.Assertions.assertThat;

@NodeProcessorTest(ThematicBreakNodeProcessor.class)
class ThematicBreakNodeProcessorTest {

    private Asciidoctor asciidoctor;
    private NodeProcessor nodeProcessor;
    private Sink sink;
    private StringWriter sinkWriter;

    @ParameterizedTest
    @ValueSource(strings = {"'''", "---", "- - -", "***", "* * *"})
    void should_convert_thematic_break(String thematicBreak) {
        String content = documentWithThematicBreak(thematicBreak);

        String html = process(content);

        assertThat(html)
            .isEqualTo(p("Text before.") + "<hr />" + p("Text after."));
    }

    private String documentWithThematicBreak(String thematicBreak) {
        return "= Document title\n\n"
            + "== Section\n\n"
            + "Text before.\n\n"
            + thematicBreak + "\n\n"
            + "Text after.\n";
    }

    private String process(String content) {
        StructuralNode thematicBreak = asciidoctor.load(content, Options.builder().build())
            .findBy(Collections.singletonMap("context", ":thematic_break"))
            .get(0);
        List<StructuralNode> blocks = ((StructuralNode) thematicBreak.getParent()).getBlocks();
        NodeProcessor paragraphProcessor = new ParagraphNodeProcessor(sink, new NodeSinker(sink));

        paragraphProcessor.process(blocks.get(0));
        nodeProcessor.process(blocks.get(1));
        paragraphProcessor.process(blocks.get(2));

        return removeLineBreaks(sinkWriter.toString());
    }
}
