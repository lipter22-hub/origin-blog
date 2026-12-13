package org.example.cmsuser.modules.dept.service.Impl;

import java.util.List;
import java.util.stream.Collectors;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.example.cmsuser.modules.dept.entity.Dept;
import org.example.cmsuser.modules.dept.vo.DeptSimpleVO;
import org.example.cmsuser.modules.dept.mapper.DeptMapper;
import org.example.cmsuser.modules.dept.service.DeptService;
import org.springframework.stereotype.Service;

@Service
public class DeptServiceImpl extends ServiceImpl<DeptMapper, Dept> implements DeptService {
    /**
     * {@inheritDoc}
     *
     * <p>只查 id + name 两列（规则 31：跨层取数必须限定列）。</p>
     */
    @Override
    public List<DeptSimpleVO> listSimple() {
        return baseMapper.selectList(new LambdaQueryWrapper<Dept>()
                        .select(Dept::getId, Dept::getName)
                        .orderByAsc(Dept::getId))
                .stream()
                .map(d -> new DeptSimpleVO(d.getId(), d.getName()))
                .collect(Collectors.toList());
    }
}