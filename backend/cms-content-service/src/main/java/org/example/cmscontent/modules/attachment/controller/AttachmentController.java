package org.example.cmscontent.modules.attachment.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.attachment.dto.AttachmentQueryParam;
import org.example.cmscontent.modules.attachment.entity.Attachment;
import org.example.cmscontent.modules.attachment.service.AttachmentService;
import org.example.cmscontent.modules.attachment.vo.AttachmentVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/attachment")
@RequiredArgsConstructor
public class AttachmentController {


    private final AttachmentService attachmentService;


    /**
     * 分页查询附件
     * @param param
     * @return
     */
    @GetMapping("/page")
    public Result<PageResult<AttachmentVO>> page(AttachmentQueryParam  param){
        PageResult<AttachmentVO> page = attachmentService.pageAttachments(param);
        return Result.success(page);
    }

    /**
     * 删除附件
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id){
        attachmentService.deleteById(id);
        return Result.success();
    }

}
