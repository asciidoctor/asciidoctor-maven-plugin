package org.asciidoctor.maven.architecture;

import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.nameMatching;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.asciidoctor.maven.architecture.PluginClasses.ARCHITECTURE_PACKAGE;
import static org.asciidoctor.maven.architecture.PluginClasses.TEST_CLASSES;

class TestsArchitectureTest {

    @Test
    void tests_should_not_use_other_assertion_libraries() {
        noClasses()
            .should().dependOnClassesThat(
                resideInAnyPackage("org.hamcrest..", "junit.framework..", "com.microsoft.playwright.assertions..")
                    .or(nameMatching("org\\.junit\\.(jupiter\\.api\\.Assertions|Assert)")))
            .because("the tests use AssertJ for all the assertions")
            .check(TEST_CLASSES);
    }

    @Test
    void only_architecture_checks_should_use_archunit() {
        noClasses()
            .that().resideOutsideOfPackage(ARCHITECTURE_PACKAGE)
            .should().dependOnClassesThat().resideInAPackage("com.tngtech.archunit..")
            .because("ArchUnit is only for the architecture checks")
            .check(TEST_CLASSES);
    }

    @Test
    void architecture_checks_should_not_use_assertj() {
        noClasses()
            .that().resideInAPackage(ARCHITECTURE_PACKAGE)
            .should().dependOnClassesThat().resideInAPackage("org.assertj..")
            .because("the architecture checks use the check method of ArchUnit")
            .check(TEST_CLASSES);
    }
}
