package org.example.cmsuser.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.cloud.openfeign.FeignClient;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 用户域架构约束。
 *
 * <p>4.4 拆出 user-service 后，用户域不得重新依赖主站业务实现，
 * 也不得直接 import 交互域实现；双向调用的唯一入口是
 * {@code integration.interaction} 包中的 Feign 契约（防腐层）。</p>
 */
@AnalyzeClasses(packages = "org.example.cmsuser", importOptions = ImportOption.DoNotIncludeTests.class)
class UserServiceArchTest {

    /**
     * 不得依赖主站业务/安全实现，只允许复用 common 契约。
     */
    @ArchTest
    static final ArchRule noMainApplicationImplementationDependency =
            noClasses().that().resideInAPackage("org.example.cmsuser..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("org.example.cmsadmin.modules..", "org.example.cmsadmin.security..")
                    .because("用户域只能依赖 cms-common-* 契约，不能反向依赖主站业务实现");

    /**
     * 不得直接依赖交互域实现；跨域调用必须经过 integration 包的 Feign 契约。
     */
    @ArchTest
    static final ArchRule noDirectInteractionImplementationDependency =
            noClasses().that().resideInAPackage("org.example.cmsuser..")
                    .should().dependOnClassesThat().resideInAPackage("org.example.cmsinteraction..")
                    .because("用户域到交互域只能通过 integration.interaction 的 Feign 接口");

    /**
     * 所有 Feign 客户端必须收敛在 integration 包，避免业务代码随意发跨域请求。
     */
    @ArchTest
    static final ArchRule feignClientsLiveInIntegrationPackage =
            classes().that().areAnnotatedWith(FeignClient.class)
                    .should().resideInAPackage("org.example.cmsuser.integration..")
                    .because("跨服务 Feign 契约必须放在 integration 包，作为防腐层边界");
}
