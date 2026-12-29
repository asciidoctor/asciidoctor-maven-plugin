package org.asciidoctor.maven.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

final class PluginClasses {

    static final String ROOT_PACKAGE = "org.asciidoctor.maven";
    static final String SUBPACKAGES = ROOT_PACKAGE + ".*..";
    // In asciidoctor-maven-commons, and only for the site modules
    static final String SITE_PACKAGE = ROOT_PACKAGE + ".site..";
    static final String ARCHITECTURE_PACKAGE = ROOT_PACKAGE + ".architecture..";

    static final JavaClasses CLASSES = new ClassFileImporter()
        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
        .importPackages(ROOT_PACKAGE);

    static final JavaClasses TEST_CLASSES = new ClassFileImporter()
        .withImportOption(ImportOption.Predefined.ONLY_INCLUDE_TESTS)
        .importPackages(ROOT_PACKAGE);

    private PluginClasses() {
    }
}
