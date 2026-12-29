package org.asciidoctor.maven.test.processors;

import org.asciidoctor.ast.Document;
import org.asciidoctor.extension.Treeprocessor;
import org.asciidoctor.jruby.internal.JRubyRuntimeContext;

import static org.assertj.core.api.Assertions.assertThat;

public class RequireCheckerTreeprocessor extends Treeprocessor {

    @Override
    public Document process(Document document) {
        assertThat(JRubyRuntimeContext.get(document).evalScriptlet("defined? ::DateTime").toString()).isEqualTo("constant");
        // Leave a trace in the converted document so that the test can check that I was called
        document.getBlocks()
                .add(createBlock(document, "paragraph", RequireCheckerTreeprocessor.class.getSimpleName() + " was here"));
        return document;
    }
}
