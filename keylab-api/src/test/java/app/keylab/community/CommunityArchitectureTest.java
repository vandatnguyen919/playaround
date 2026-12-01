package app.keylab.community;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import org.jmolecules.archunit.JMoleculesArchitectureRules;
import org.junit.jupiter.api.Test;

/**
 * Ports and adapters inside the community module, from US-24 on
 * (docs/keylab/modulith-plan.md, Package structure). Onboarding (US-01) is a
 * thin slice in {@code community.onboarding} and stays outside these rules.
 */
class CommunityArchitectureTest {

    private static final String COMMUNITY = "app.keylab.community";
    private static final String DOMAIN = COMMUNITY + ".domain..";
    private static final String APPLICATION = COMMUNITY + ".application..";
    private static final String ADAPTER = COMMUNITY + ".adapter..";
    private static final String WEB = COMMUNITY + ".adapter.in.web..";
    private static final String ONBOARDING = COMMUNITY + ".onboarding..";
    private static final String QUERY = COMMUNITY + ".query..";
    private static final String[] OTHER_MODULES = { "app.keylab.builds..", "app.keylab.catalog..",
            "app.keylab.sound..", "app.keylab.moderation..", "app.keylab.account.." };

    private static final JavaClasses CLASSES = new ClassFileImporter()
        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
        .importPackages(COMMUNITY);

    @Test
    void followsTheHexagonalAnnotations() {
        JMoleculesArchitectureRules.ensureHexagonal().check(CLASSES);
    }

    @Test
    void domainKnowsNothingOfFrameworksOrAdapters() {
        noClasses().that().resideInAPackage(DOMAIN)
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "tools.jackson..",
                    "com.fasterxml.jackson..", "jakarta..", "app.keylab.shared.problem..",
                    "app.keylab.shared.web..", ADAPTER, APPLICATION)
            .because("the domain knows nothing about HTTP, JSON, SQL or Spring")
            .check(CLASSES);
    }

    @Test
    void useCasesDependOnlyOnDomainTypesAndPorts() {
        noClasses().that().resideInAPackage(APPLICATION)
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.jdbc..",
                    "org.springframework.web..", "org.springframework.http..", "tools.jackson..",
                    "com.fasterxml.jackson..", "jakarta.servlet..", "app.keylab.shared.problem..",
                    "app.keylab.shared.web..", ADAPTER)
            .because("use cases load an aggregate through a port, call it and save it")
            .check(CLASSES);
    }

    @Test
    void onlyTheWebAdapterSpeaksProblemJson() {
        noClasses().that().resideInAPackage(COMMUNITY + "..").and().resideOutsideOfPackages(WEB, ONBOARDING)
            .should().dependOnClassesThat().resideInAPackage("app.keylab.shared.problem..")
            .because("domain errors become RFC 9457 problems in adapter/in/web (CommunityProblems)")
            .check(CLASSES);
    }

    @Test
    void onlyAdaptersAndTheReadSideTalkToOtherModules() {
        noClasses().that().resideInAnyPackage(DOMAIN, APPLICATION)
            .should().dependOnClassesThat().resideInAnyPackage(OTHER_MODULES)
            .because("the domain declares a port (PinnableBuilds) and an adapter implements it with the module's API")
            .check(CLASSES);
    }

    @Test
    void theReadSideIsUsedOnlyByTheWebAdapter() {
        classes().that().resideInAPackage(QUERY)
            .should().onlyHaveDependentClassesThat().resideInAnyPackage(QUERY, WEB)
            .check(CLASSES);
    }
}
