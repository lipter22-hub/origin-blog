package org.example.cmscontent.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 内容域边界守卫（阶段 4.2）
 *
 * <h3>为什么现在就加</h3>
 * <p>
 * 接下来要把 7 个内容模块从主站搬进来。搬迁过程中最容易犯的错误是"顺手 import 主站的一个类"，
 * 搬完看似能编译，但两个进程其实还连在一起（分布式单体的起点）。
 * 这条 ArchUnit 规则让这种 import <b>在编译后的测试阶段就红</b>。
 * </p>
 *
 * <h3>允许依赖什么</h3>
 * <ul>
 *   <li>{@code org.example.cmsadmin.common.*}：公共能力（Result / BusinessException / 签名工具 / 注解），这是允许的</li>
 *   <li>其它第三方库：随意</li>
 * </ul>
 *
 * <h3>禁止依赖什么</h3>
 * <ul>
 *   <li>{@code org.example.cmsadmin.modules.*}：主站的业务模块（文章/用户/评论…）——内容域已经有自己的一份</li>
 *   <li>{@code org.example.cmsadmin.security.*}：主站的 JWT 安全实现——本服务认证在网关完成</li>
 * </ul>
 */
class ContentServiceArchTest {

    private static JavaClasses contentClasses;

    @BeforeAll
    static void importClasses() {
        contentClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.example.cmscontent");
    }

    @Test
    @DisplayName("内容域不得依赖主站业务模块（防止拆完还是连体）")
    void shouldNotDependOnMonolithBusinessModules() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("org.example.cmscontent..")
                .should().dependOnClassesThat().resideInAPackage("org.example.cmsadmin.modules..");
        rule.check(contentClasses);
    }

    @Test
    @DisplayName("内容域不得依赖主站的 JWT 安全实现（认证在网关完成）")
    void shouldNotDependOnMonolithSecurity() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("org.example.cmscontent..")
                .should().dependOnClassesThat().resideInAPackage("org.example.cmsadmin.security..");
        rule.check(contentClasses);
    }
    /**
     * 更严格的主站依赖白名单（3C 审查 #1 收紧）
     *
     * <p>原两条规则只禁 cmsadmin.modules / cmsadmin.security，主站 common/config 等包会漏过。
     * 这里反转：凡依赖 `org.example.cmsadmin..` 的类，只允许来自公共契约包
     * （result / exception / web / utils，均在 cms-common-* 模块），其余一律禁止。</p>
     */
    @Test
    @DisplayName("内容域只允许依赖主站的公共契约包（白名单模式）")
    void shouldOnlyDependOnWhitelistedMonolithCommonPackages() {
        DescribedPredicate<JavaClass> forbiddenAdminClass = new DescribedPredicate<>(
                "主站非公共包（仅允许 cmsadmin.common.result/exception/web/utils）") {
            @Override
            public boolean test(JavaClass clazz) {
                String pkg = clazz.getPackageName();
                if (!pkg.startsWith("org.example.cmsadmin")) {
                    return false;
                }
                return !(pkg.startsWith("org.example.cmsadmin.common.result")
                        || pkg.startsWith("org.example.cmsadmin.common.exception")
                        || pkg.startsWith("org.example.cmsadmin.common.web")
                        || pkg.startsWith("org.example.cmsadmin.common.utils"));
            }
        };
        ArchRule rule = noClasses()
                .that().resideInAPackage("org.example.cmscontent..")
                .should().dependOnClassesThat(forbiddenAdminClass);
        rule.check(contentClasses);
    }}
