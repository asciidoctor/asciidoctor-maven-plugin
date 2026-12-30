package org.asciidoctor.maven.sources;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps the {@code <sources>} element of the plugin configuration: the patterns that select the documents to convert.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public class Sources {

    private List<String> includes = new ArrayList<>();
    private List<String> excludes = new ArrayList<>();

    public void setIncludes(List<String> includes) {
        this.includes = includes;
    }

    public List<String> getIncludes() {
        return includes;
    }

    public void setExcludes(List<String> excludes) {
        this.excludes = excludes;
    }

    public List<String> getExcludes() {
        return excludes;
    }
}
