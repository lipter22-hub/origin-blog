package org.example.cmscontent.testsupport;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * MyBatis-Plus 纯单测支持（3D-4 测试迁移时发现并抽象）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * 单测用 {@code LambdaQueryWrapper<Article>(...).select(Article::getId)} 这类 lambda 写法时，
 * MyBatis-Plus 需要先通过 {@link TableInfoHelper} 把实体的 TableInfo 注册进 lambda 缓存；
 * 生产环境由 MyBatis 初始化 mapper 时完成，纯 Mockito 单测没有 MyBatis 容器，
 * 于是抛 {@code MybatisPlusException: can not find lambda cache for this entity}。
 * </p>
 *
 * <h3>为什么以前 admin 全量测试能过、单独跑却失败</h3>
 * <p>
 * admin 测试套件里其它测试先触发了 MyBatis 初始化，缓存被"顺带"填上了 —— 这是**测试顺序依赖**，
 * 单独跑该测试类就会红。搬进内容域后测试数量少、没有这种"顺带"，问题就暴露了。
 * 显式初始化后，测试不再依赖执行顺序。
 * </p>
 */
public final class MybatisPlusTestSupport {

    private MybatisPlusTestSupport() {
        // 工具类
    }

    /**
     * 初始化指定实体的 TableInfo（填充 lambda 缓存）
     *
     * @param entityClasses 需要用 LambdaQueryWrapper 的实体类
     */
    public static void init(Class<?>... entityClasses) {
        MapperBuilderAssistant assistant =
                new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entityClass : entityClasses) {
            TableInfoHelper.initTableInfo(assistant, entityClass);
        }
    }
}
