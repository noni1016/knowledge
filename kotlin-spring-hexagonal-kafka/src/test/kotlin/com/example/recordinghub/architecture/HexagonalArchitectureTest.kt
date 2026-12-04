package com.example.recordinghub.architecture

import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.junit.AnalyzeClasses
import com.tngtech.archunit.junit.ArchTest
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses

/**
 * "의존성은 안쪽으로만" 규칙을 코드로 강제하는 테스트.
 * 누가 실수로 도메인에서 JPA 를 import 하면 이 테스트가 빨갛게 된다.
 *
 *   adapter ──▶ application ──▶ domain
 *   (바깥)                       (가장 안쪽)
 */
@AnalyzeClasses(packages = ["com.example.recordinghub"], importOptions = [ImportOption.DoNotIncludeTests::class])
class HexagonalArchitectureTest {

    @ArchTest
    val domainDependsOnNothingOutside: ArchRule =
        noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "..application..", "..adapter..", "..config..",
                "org.springframework..", "jakarta.persistence..", "org.apache.kafka..", "tools.jackson..",
            )

    @ArchTest
    val applicationDoesNotKnowAdapters: ArchRule =
        noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "..adapter..", "..config..",
                "org.springframework..", "jakarta.persistence..", "org.apache.kafka..", "tools.jackson..",
            )

    @ArchTest
    val webAdapterDoesNotTouchPersistence: ArchRule =
        noClasses().that().resideInAPackage("..adapter.inbound..")
            .should().dependOnClassesThat().resideInAPackage("..adapter.outbound..")
}
