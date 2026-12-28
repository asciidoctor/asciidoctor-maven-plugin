package org.asciidoctor.maven.architecture;

import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaFieldAccess.AccessType;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.asciidoctor.maven.architecture.PluginClasses.CLASSES;
import static org.asciidoctor.maven.architecture.PluginClasses.SITE_PACKAGE;
import static org.asciidoctor.maven.architecture.PluginClasses.SUBPACKAGES;

class ClassesArchitectureTest {

    @Test
    void subpackages_should_not_depend_on_the_maven_project() {
        noClasses()
            .that().resideInAPackage(SUBPACKAGES)
            .and().resideOutsideOfPackage(SITE_PACKAGE)
            .should().dependOnClassesThat().areAssignableTo(MavenProject.class)
            .because("a class receives only what it needs, and not the full Maven project")
            .check(CLASSES);
    }

    @Test
    void mojo_parameters_should_only_be_set_by_their_setters() {
        fields()
            .that().areAnnotatedWith(Parameter.class)
            .should(onlyBeSetByConstructorsOrTheirSetter())
            .because("the mojo is only input data, and its values must not be modified")
            .check(CLASSES);
    }

    private static ArchCondition<JavaField> onlyBeSetByConstructorsOrTheirSetter() {
        return new ArchCondition<>("only be set by constructors or their setter") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                field.getAccessesToSelf().stream()
                    .filter(access -> access.getAccessType() == AccessType.SET)
                    .filter(access -> !isConstructorOrSetter(access.getOrigin(), field))
                    .forEach(access -> events.add(SimpleConditionEvent.violated(field, access.getDescription())));
            }
        };
    }

    private static boolean isConstructorOrSetter(JavaCodeUnit origin, JavaField field) {
        String name = field.getName();
        String setter = "set" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
        return origin.getOwner().equals(field.getOwner())
            && (origin.isConstructor() || origin.getName().equals(setter));
    }
}
