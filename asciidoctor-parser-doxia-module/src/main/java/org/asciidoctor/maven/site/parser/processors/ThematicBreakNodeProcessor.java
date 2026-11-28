package org.asciidoctor.maven.site.parser.processors;

import org.apache.maven.doxia.sink.Sink;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.maven.site.parser.NodeProcessor;
import org.asciidoctor.maven.site.parser.NodeSinker;

public class ThematicBreakNodeProcessor extends AbstractSinkNodeProcessor implements NodeProcessor {

    public ThematicBreakNodeProcessor(Sink sink, NodeSinker nodeSinker) {
        super(sink, nodeSinker);
    }

    @Override
    public boolean applies(StructuralNode node) {
        return "thematic_break".equals(node.getNodeName());
    }

    @Override
    public void process(StructuralNode node) {
        getSink().horizontalRule();
    }
}
