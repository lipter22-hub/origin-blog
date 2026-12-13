package org.example.cmscontent.modules.attachment.service;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmscontent.modules.attachment.dto.AttachmentQueryParam;
import org.example.cmscontent.modules.attachment.entity.Attachment;
import org.example.cmscontent.modules.attachment.vo.AttachmentVO;

public interface AttachmentService {

    /**
     * 分页查询附件列表
     *
     * @param param
     * @return
     */
    PageResult<AttachmentVO> pageAttachments(AttachmentQueryParam param);

    /**
     * 删除附件
     *
     * @param id
     * @return
     */
    void deleteById(Long id);
    /**
     * 记录一次文件上传（供上传接口调用）
     *
     * <p>
     * 阶段 1.5：取代 {@code UploadController} 自己 {@code new Attachment()} 再 save。
     * 以前 auth 模块需要知道 {@code cms_attachment} 的 8 个字段，还要自己判断
     * contentType 属于 image / video / file —— 这些都是附件域的规则。
     * </p>
     *
     * @param name        原始文件名（用于取扩展名）
     * @param url         OSS 地址
     * @param size        文件大小（字节）
     * @param contentType 文件 MIME 类型（可为 null）
     * @param userId      上传者ID
     * @param username    上传者用户名
     */
    void recordUpload(String name, String url, long size, String contentType,
                      Long userId, String username);
}