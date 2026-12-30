package org.asciidoctor.maven.resources;

import java.io.File;
import java.util.List;

public record ResourcesConfiguration(
    File projectDirectory,
    List<File> sourceDocuments,
    List<Resource> resources) {
}
