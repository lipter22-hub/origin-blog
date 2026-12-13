package org.example.cmscontent.modules.attachment.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmscontent.utils.ContentOssUploadUtil;
import org.example.cmscontent.modules.attachment.dto.AttachmentQueryParam;
import org.example.cmscontent.modules.attachment.entity.Attachment;
import org.example.cmscontent.modules.attachment.mapper.AttachmentMapper;
import org.example.cmscontent.modules.attachment.service.AttachmentService;
import org.example.cmscontent.modules.attachment.vo.AttachmentVO;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class AttachmentServiceImpl extends ServiceImpl<AttachmentMapper, Attachment> implements AttachmentService {

    private final ContentOssUploadUtil ossUploadUtil;

    /**
     * 分页查询附件
     * @param param
     * @return
     */
    private IPage<AttachmentVO> pageAttachmentsRaw(AttachmentQueryParam param) {
        // 1. 构建分页对象
        Page<Attachment> page = new Page<>(param.getPageNum(), param.getPageSize());

        // 2. 构建查询条件
        LambdaQueryWrapper<Attachment> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(param.getName()), Attachment::getName, param.getName())
                .eq(StringUtils.hasText(param.getType()), Attachment::getType, param.getType())
                .orderByDesc(Attachment::getCreateTime);
        // MyBatis-Plus 会自动追加逻辑删除条件 deleted=0，无需手动添加

        // 3. 执行分页查询（返回实体分页对象）
        IPage<Attachment> entityPage = this.page(page, wrapper);

        // 4. 转换为 VO 分页对象
        IPage<AttachmentVO> voPage = entityPage.convert(entity -> {
            AttachmentVO vo = new AttachmentVO();
            // 复制同名属性（注意实体中字段名是 Username，VO 中是 username，需要手动处理）
            BeanUtils.copyProperties(entity, vo);
            // 处理字段名不一致：实体中 Username（首字母大写）映射到 VO 的 username
            vo.setUsername(entity.getUsername());  // 假设实体有 getUsername() 方法
            return vo;
        });

        return voPage;
    }

    /**
     * 删除附件
     * <p>
     * 先删数据库记录，再删 OSS 文件，且 OSS 失败不能回滚数据库操作。
     * </p>
     * <p>
     * 为什么是这个顺序、为什么 OSS 异常要吞掉：
     * {@code @Transactional} 只覆盖数据库事务，<b>管不了 HTTP 调用</b>。
     * 如果把 OSS 删除放在事务里并让异常往外抛，会出现两种坏结果：
     * <ol>
     *   <li>OSS 删成功 → 数据库 deleteById 失败回滚 → <b>文件没了，记录还在</b>
     *       （数据指向一个已不存在的文件，比孤儿文件更糟）</li>
     *   <li>OSS 删失败并抛异常 → 数据库操作一起回滚 → 用户以为删除失败，
     *       但实际什么都没删，重试还是同样的结果</li>
     * </ol>
     * 所以选择"数据库为准、OSS 尽力而为"：删除失败只记日志，
     * 最坏情况是 OSS 上留一个孤儿文件（不产生功能故障，可后续用定时任务清理）。
     * 这与 {@code My_ArticleController} 删除旧封面的处理方式保持一致。
     * </p>
     *
     * @param id 附件 ID
     */
    @Transactional
    @Override
    public void deleteById(Long id) {
        Attachment attachment = getById(id);
        if (attachment == null) {
            throw new BusinessException("附件不存在");
        }

        // 先落库删除（唯一必须成功的步骤）
        removeById(id);

        // 再删 OSS 文件：失败不影响主流程，只记录告警
        String url = attachment.getUrl();
        if (StringUtils.hasText(url)) {
            try {
                ossUploadUtil.deleteFile(url);
            } catch (Exception e) {
                log.warn("删除 OSS 文件失败（数据库记录已删除，将留下孤儿文件）: id={}, url={}", id, url, e);
            }
        }
    }
    /**
     * {@inheritDoc}
     *
     * <p>"MIME 类型 → image/video/file" 和 "文件名 → 扩展名" 这两条规则
     * 从上传接口搬到了附件域内部。</p>
     */
    @Override
    public void recordUpload(String name, String url, long size, String contentType,
                             Long userId, String username) {
        Attachment attachment = new Attachment();
        attachment.setName(name);
        attachment.setUrl(url);
        attachment.setSize(size);
        if (contentType != null && contentType.startsWith("image/")) {
            attachment.setType("image");
        } else if (contentType != null && contentType.startsWith("video/")) {
            attachment.setType("video");
        } else {
            attachment.setType("file");
        }
        if (name != null && name.contains(".")) {
            attachment.setExtension(name.substring(name.lastIndexOf(".") + 1));
        }
        attachment.setUserId(userId);
        attachment.setUsername(username);
        save(attachment);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<AttachmentVO> pageAttachments(AttachmentQueryParam param) {
        IPage<AttachmentVO> __p = pageAttachmentsRaw(param);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }
}
