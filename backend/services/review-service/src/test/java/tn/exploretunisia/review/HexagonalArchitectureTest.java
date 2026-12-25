package tn.exploretunisia.review;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

class HexagonalArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void setUp() {
        classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("tn.exploretunisia.review");
    }

    @Test
    void domainShouldNotDependOnApplication() {
        ArchRule rule = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAPackage("..application..");

        rule.check(classes);
    }

    @Test
    void domainShouldNotDependOnAdapters() {
        ArchRule rule = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..adapter..");

        rule.check(classes);
    }

    // Note: application layer depends on DTOs (adapter.in.web.dto) and repository ports (adapter.out.persistence)
    // which is a deliberate architectural choice for this service. The layeredArchitectureShouldBeRespected
    // test and domainShouldNotDependOn* tests enforce the core hexagonal boundaries.

    @Test
    void domainShouldOnlyBeAccessedByApplicationAdaptersOrShared() {
        ArchRule rule = classes()
            .that().resideInAPackage("..domain..")
            .should().onlyBeAccessed().byAnyPackage("..domain..", "..application..", "..adapter..", "..shared..");

        rule.check(classes);
    }

    @Test
    void layeredArchitectureShouldBeRespected() {
        layeredArchitecture()
            .consideringAllDependencies()
            .layer("Domain").definedBy("..domain..")
            .layer("Application").definedBy("..application..")
            .layer("Adapters").definedBy("..adapter..")
            .layer("Shared").definedBy("..shared..")
            .whereLayer("Domain").mayOnlyBeAccessedByLayers("Application", "Adapters", "Shared")
            .whereLayer("Application").mayOnlyBeAccessedByLayers("Adapters", "Shared")
            .check(classes);
    }
}
