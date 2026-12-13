package org.example.cmsuser.modules.dept.service;

import java.util.List;
import org.example.cmsuser.modules.dept.entity.Dept;
import org.example.cmsuser.modules.dept.vo.DeptSimpleVO;

public interface DeptService {
    /**
     * 部门下拉列表（只 id + name）
     *
     * <p>阶段 1.5：取代控制器里的 {@code deptService.list()}（IService 继承来的万能方法）
     * 和随手的实体 → VO 映射。</p>
     *
     * @return 部门简表
     */
    List<DeptSimpleVO> listSimple();
}