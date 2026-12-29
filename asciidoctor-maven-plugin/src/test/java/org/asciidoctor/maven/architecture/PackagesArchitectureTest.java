package org.asciidoctor.maven.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static org.asciidoctor.maven.architecture.PluginClasses.CLASSES;
import static org.asciidoctor.maven.architecture.PluginClasses.ROOT_PACKAGE;
import static org.asciidoctor.maven.architecture.PluginClasses.SITE_PACKAGE;
import static org.asciidoctor.maven.architecture.PluginClasses.SUBPACKAGES;

class PackagesArchitectureTest {

    @Test
    void packages_should_only_depend_on_the_permitted_packages() {
        layeredArchitecture().consideringOnlyDependenciesInLayers()
            .layer("mojos").definedBy(ROOT_PACKAGE)
            .layer("refresh").definedBy(ROOT_PACKAGE + ".refresh..")
            .layer("sources").definedBy(ROOT_PACKAGE + ".sources..")
            .layer("resources").definedBy(ROOT_PACKAGE + ".resources..")
            .layer("extensions").definedBy(ROOT_PACKAGE + ".extensions..")
            .layer("http").definedBy(ROOT_PACKAGE + ".http..")
            .layer("commons").definedBy(ROOT_PACKAGE + ".commons..")
            .layer("log").definedBy(ROOT_PACKAGE + ".log..")
            .whereLayer("refresh").mayOnlyAccessLayers("sources", "resources", "commons")
            .whereLayer("sources").mayOnlyAccessLayers("commons")
            .whereLayer("resources").mayOnlyAccessLayers("commons")
            .whereLayer("extensions").mayOnlyAccessLayers("commons")
            .whereLayer("http").mayOnlyAccessLayers("commons")
            .ensureAllClassesAreContainedInArchitectureIgnoring(SITE_PACKAGE)
            .because("the dependencies go in one direction, as the table in docs/design/packages.md shows")
            .check(CLASSES);
    }

    @Test
    void subpackages_should_not_depend_on_mojos() {
        noClasses()
            .that().resideInAPackage(SUBPACKAGES)
            .should().dependOnClassesThat().areAnnotatedWith(Mojo.class)
            .because("the mojos are the entry point, and the other packages must not know them")
            .check(CLASSES);
    }

    @Test
    void subpackages_should_have_a_package_info() {
        classes()
            .that().resideInAPackage(SUBPACKAGES)
            .should(resideInAPackageWithPackageInfo())
            .because("the package-info.java file describes the responsibility of the package")
            .check(CLASSES);
    }

    @Nested
    class MavenDependencies {

        @Test
        void subpackages_should_not_use_maven_exceptions() {
            noClasses()
                .that().resideInAPackage(SUBPACKAGES)
                .should().dependOnClassesThat(resideInAPackage("org.apache.maven..").and(assignableTo(Throwable.class)))
                .because("the mojos connect Maven with the other classes, and handle the Maven exceptions")
                .check(CLASSES);
        }

        @Test
        void subpackages_should_not_depend_on_the_maven_project() {
            noClasses()
                .that().resideInAPackage(SUBPACKAGES)
                .and().resideOutsideOfPackage(SITE_PACKAGE)
                .should().dependOnClassesThat().areAssignableTo(MavenProject.class)
                .because("a class receives only what it needs, and not the full Maven project")
                .check(CLASSES);
        }
    }

    private static ArchCondition<JavaClass> resideInAPackageWithPackageInfo() {
        return ArchCondition.from(describe("reside in a package with a package-info.java file",
            javaClass -> javaClass.getPackage().tryGetPackageInfo().isPresent()));
    }
}
