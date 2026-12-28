package org.asciidoctor.maven.resources;

import java.io.File;
import java.util.List;

public record ResourcesConfiguration(
    File projectDirectory,
    String sourceDocumentName,
    List<String> sourceDocumentExtensions,
    List<Resource> resources) {
}
