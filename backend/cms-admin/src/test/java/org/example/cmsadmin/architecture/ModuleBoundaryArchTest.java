package org.example.cmsadmin.architecture;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameter;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * 模块边界架构测试（阶段 1.6）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * 阶段 1 和 1.5 把三类耦合清理到了 0：跨模块 Mapper、跨模块 Entity、
 * 契约里的 IService/IPage。但这些约束此前只靠"我记得"和
 * {@code tools/module-deps.ps1} 脚本 —— <b>脚本不会拦提交</b>。
 * 这个测试把约束变成 CI 会红的断言。
 * </p>
 *
 * <h3>模块的判定方式</h3>
 * <p>
 * 项目是单模块（按 package 分模块），包名形如
 * {@code org.example.cmsadmin.modules.<模块>.<层>}，
 * 所以"模块"= {@code modules.} 之后的第一个包名。
 * </p>
 *
 * <h3>四条规则</h3>
 * <ol>
 *   <li>模块之间不许依赖别的模块的 entity 包</li>
 *   <li>模块之间不许依赖别的模块的 mapper 包</li>
 *   <li>Service 接口签名里不许出现持久层类型（IPage / Wrapper / Page）</li>
 *   <li>模块依赖图无环</li>
 * </ol>
 */
@AnalyzeClasses(packages = "org.example.cmsadmin")
public class ModuleBoundaryArchTest {

    private static final String MODULES_PREFIX = "org.example.cmsadmin.modules.";

    /** 契约里禁止出现的持久层类型（简单类名） */
    private static final Set<String> FORBIDDEN_CONTRACT_TYPES = Set.of(
            "IPage", "Page",
            "Wrapper", "AbstractWrapper", "QueryWrapper", "LambdaQueryWrapper",
            "UpdateWrapper", "LambdaUpdateWrapper"
    );

    // ==================== 规则 1：不许跨模块用 entity ====================

    @ArchTest
    static final ArchRule noCrossModuleEntityDependency =
            classes()
                    .that().resideInAPackage("org.example.cmsadmin.modules..")
                    .should(notDependOnForeignModuleLayer("entity"))
                    .because("跨模块 import 别人的 entity 等于读别人的表结构，拆服务后类型过不去；"
                            + "需要数据就调对方的 Service 拿 DTO");

    // ==================== 规则 2：不许跨模块用 mapper ====================

    @ArchTest
    static final ArchRule noCrossModuleMapperDependency =
            classes()
                    .that().resideInAPackage("org.example.cmsadmin.modules..")
                    .should(notDependOnForeignModuleLayer("mapper"))
                    .because("跨模块注入别人的 Mapper 等于直接读别人的表，这是最难解的一层耦合");

    // ==================== 规则 3：契约不许出现持久层类型 ====================

    @ArchTest
    static final ArchRule serviceContractsMustNotUsePersistenceTypes =
            classes()
                    .that().areInterfaces()
                    .and().haveSimpleNameEndingWith("Service")
                    .and().resideInAPackage("org.example.cmsadmin.modules..")
                    .should(notUsePersistenceTypesInSignatures())
                    .because("Service 接口要能原样写成 HTTP/Feign 契约，"
                            + "IPage/Wrapper/Page 既序列化不了，也会让契约模块依赖 MyBatis-Plus");

    // ==================== 规则 4：模块依赖图无环 ====================

    @ArchTest
    static final ArchRule moduleDependenciesShouldBeFreeOfCycles =
            SlicesRuleDefinition.slices()
                    .matching("org.example.cmsadmin.modules.(*)..")
                    .should().beFreeOfCycles()
                    .because("循环依赖意味着两个模块无法单独拆出去；"
                            + "阶段 1.11 已经用 MQ 解掉了 comment ↔ ai 那个环");

    // ==================== 以下为规则实现 ====================

    /**
     * 造一条"不许依赖别的模块某一层"的规则
     *
     * @param layer 层包名（entity / mapper）
     * @return ArchCondition
     */
    private static ArchCondition<JavaClass> notDependOnForeignModuleLayer(String layer) {
        return new ArchCondition<JavaClass>("not depend on another module's " + layer + " package") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                String ownModule = moduleOf(item.getPackageName());
                if (ownModule == null) {
                    return;
                }
                for (Dependency dependency : item.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    String targetPackage = target.getPackageName();
                    String targetModule = moduleOf(targetPackage);
                    if (targetModule == null || targetModule.equals(ownModule)) {
                        continue;
                    }
                    // 目标包是否正好是 "<对方模块>.<layer>" 或它的子包
                    String layerPackage = MODULES_PREFIX + targetModule + "." + layer;
                    if (targetPackage.equals(layerPackage) || targetPackage.startsWith(layerPackage + ".")) {
                        events.add(SimpleConditionEvent.violated(item,
                                item.getName() + " (" + ownModule + ") 依赖了 "
                                        + target.getName() + " (" + targetModule + "." + layer + ")"));
                    }
                }
            }
        };
    }

    /**
     * 造一条"Service 接口签名不许出现持久层类型"的规则
     *
     * @return ArchCondition
     */
    private static ArchCondition<JavaClass> notUsePersistenceTypesInSignatures() {
        return new ArchCondition<JavaClass>("not use persistence types in method signatures") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (JavaMethod method : item.getMethods()) {
                    List<String> offenders = new ArrayList<>();

                    String returnType = method.getRawReturnType().getSimpleName();
                    if (FORBIDDEN_CONTRACT_TYPES.contains(returnType)) {
                        offenders.add("返回 " + returnType);
                    }
                    for (JavaParameter parameter : method.getParameters()) {
                        String paramType = parameter.getRawType().getSimpleName();
                        if (FORBIDDEN_CONTRACT_TYPES.contains(paramType)) {
                            offenders.add("第 " + (parameter.getIndex() + 1) + " 个参数是 " + paramType);
                        }
                    }
                    if (!offenders.isEmpty()) {
                        events.add(SimpleConditionEvent.violated(item,
                                item.getSimpleName() + "#" + method.getName()
                                        + " 签名里有持久层类型: " + String.join(", ", offenders)));
                    }
                }
            }
        };
    }

    /**
     * 从包名解析出模块名
     *
     * @param packageName 包名
     * @return 模块名；不属于 modules 包时返回 null
     */
    private static String moduleOf(String packageName) {
        if (packageName == null || !packageName.startsWith(MODULES_PREFIX)) {
            return null;
        }
        String rest = packageName.substring(MODULES_PREFIX.length());
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }
}
