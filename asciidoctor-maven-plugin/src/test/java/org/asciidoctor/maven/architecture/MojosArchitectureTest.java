package org.asciidoctor.maven.architecture;

import java.util.stream.Stream;

import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaFieldAccess.AccessType;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.asciidoctor.maven.AsciidoctorMaven;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static org.asciidoctor.maven.architecture.PluginClasses.CLASSES;
import static org.asciidoctor.maven.architecture.PluginClasses.ROOT_PACKAGE;

class MojosArchitectureTest {

    @Test
    void mojos_should_reside_in_the_root_package() {
        classes()
            .that().areAnnotatedWith(Mojo.class)
            .should().resideInAPackage(ROOT_PACKAGE)
            .because("the package identifies the mojos, and the mojos use package-private methods")
            .check(CLASSES);
    }

    @Test
    void root_package_should_only_contain_mojos() {
        classes()
            .that().resideInAPackage(ROOT_PACKAGE)
            .and().areTopLevelClasses()
            .and().doNotBelongToAnyOf(AsciidoctorMaven.class)
            .should().beAnnotatedWith(Mojo.class)
            .because("the root package is only for the mojos, and the other classes have their own packages")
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

    @Test
    void mojo_parameter_setters_should_not_be_called() {
        fields()
            .that().areAnnotatedWith(Parameter.class)
            .should(notHaveTheirSetterCalled())
            .because("only Maven sets the values of the mojo")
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

    private static ArchCondition<JavaField> notHaveTheirSetterCalled() {
        return new ArchCondition<>("not have their setter called") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                field.getOwner().getMethods().stream()
                    .filter(method -> method.getName().equals(setterName(field)))
                    .flatMap(method -> Stream.concat(method.getCallsOfSelf().stream(), method.getReferencesToSelf().stream()))
                    .forEach(access -> events.add(SimpleConditionEvent.violated(field, access.getDescription())));
            }
        };
    }

    private static boolean isConstructorOrSetter(JavaCodeUnit origin, JavaField field) {
        return origin.getOwner().equals(field.getOwner())
            && (origin.isConstructor() || origin.getName().equals(setterName(field)));
    }

    private static String setterName(JavaField field) {
        String name = field.getName();
        return "set" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
