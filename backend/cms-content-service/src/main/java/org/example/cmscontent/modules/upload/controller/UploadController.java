package org.example.cmscontent.modules.upload.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.utils.ContentOssUploadUtil;
import org.example.cmscontent.modules.attachment.service.AttachmentService;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/upload")
@RequiredArgsConstructor
public class UploadController {

    private final ContentOssUploadUtil ossUploadUtil;
    private final AttachmentService attachmentService;  // 注入附件Service


    /**
     * 上传附件
     * @param file
     * @return
     */
    @PostMapping("/attachment")
    public Result<Map<String, String>> uploadAttachment(@RequestParam("file") MultipartFile file) {
        // 1. 上传到OSS
        String url = ossUploadUtil.upload(file, "attachments");

        // 2. 获取当前登录用户
        UserPrincipal user = (UserPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        // 3. 记录附件（阶段 1.5：文件类型判定、扩展名解析、字段填充都收口到附件域）
        attachmentService.recordUpload(file.getOriginalFilename(), url, file.getSize(),
                file.getContentType(), user.getId(), user.getUsername());

        Map<String, String> result = new HashMap<>();
        result.put("url", url);
        return Result.success(result);
    }

    /**
     * 上传图片到阿里云OSS
     * @param file
     * @return
     */
    @PostMapping("/avatar")
    public Result<Map<String, String>> uploadImg(@RequestParam("file") MultipartFile file) {
        // 1. 校验文件类型
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            return Result.error("只能上传图片文件");
        }
        // 2. 校验文件大小（2MB）
        if (file.getSize() > 2 * 1024 * 1024) {
            return Result.error("图片大小不能超过2MB");
        }
        // 3. 上传
        String url = ossUploadUtil.upload(file, "avatar");
        Map<String, String> data = new HashMap<>();
        data.put("url", url);
        return Result.success(data);
    }
}
