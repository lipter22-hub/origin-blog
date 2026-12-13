package org.example.cmsinteraction.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.cloud.openfeign.FeignClient;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 交互域架构约束。
 *
 * <p>交互域与用户域存在过渡期双向 Feign 调用，但必须收敛在 client 包；
 * 业务代码不得直接依赖用户域实现。彻底拆环留 P1，本测试先固定防腐层边界。</p>
 */
@AnalyzeClasses(packages = "org.example.cmsinteraction", importOptions = ImportOption.DoNotIncludeTests.class)
class InteractionServiceArchTest {

    /**
     * 不得依赖主站业务/安全实现，只允许复用 common 契约。
     */
    @ArchTest
    static final ArchRule noMainApplicationImplementationDependency =
            noClasses().that().resideInAPackage("org.example.cmsinteraction..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("org.example.cmsadmin.modules..", "org.example.cmsadmin.security..")
                    .because("交互域只能依赖 cms-common-* 契约，不能反向依赖主站业务实现");

    /**
     * 不得直接依赖用户域实现；跨域调用必须经过 client 包的 Feign 契约。
     */
    @ArchTest
    static final ArchRule noDirectUserImplementationDependency =
            noClasses().that().resideInAPackage("org.example.cmsinteraction..")
                    .should().dependOnClassesThat().resideInAPackage("org.example.cmsuser..")
                    .because("交互域到用户域只能通过 client 包的 Feign 接口");

    /**
     * 所有 Feign 客户端必须收敛在 client 包。
     */
    @ArchTest
    static final ArchRule feignClientsLiveInClientPackage =
            classes().that().areAnnotatedWith(FeignClient.class)
                    .should().resideInAPackage("org.example.cmsinteraction.client..")
                    .because("跨服务 Feign 契约必须放在 client 包，作为防腐层边界");
}
