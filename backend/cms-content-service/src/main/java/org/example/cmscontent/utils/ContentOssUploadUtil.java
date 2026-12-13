package org.example.cmscontent.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscontent.config.ContentOssProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 阿里云 OSS 上传工具（Step 3：随上传/附件从主站迁移）
 *
 * <h3>为什么在内容域</h3>
 * <p>
 * 附件表（cms_attachment）与 /upload/** 都归内容域，OSS 凭证也只应出现在内容域；
 * 主站在切换完成后不再持有 OSS 配置。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContentOssUploadUtil {

    private final ContentOssProperties ossProperties;

    /**
     * 上传文件到阿里云 OSS
     *
     * @param file   上传的文件
     * @param module 模块名（如 avatar / cover）
     * @return 文件的公开访问 URL
     */
    public String upload(MultipartFile file, String module) {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("上传文件不能为空");
        }

        String originalFilename = file.getOriginalFilename();
        String suffix = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            suffix = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        // 按日期分目录：avatar/2026/11/16/uuid.jpg
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String fileName = module + "/" + datePath + "/" + UUID.randomUUID() + suffix;

        try (InputStream inputStream = file.getInputStream()) {
            OSS ossClient = new OSSClientBuilder().build(
                    ossProperties.getEndpoint(),
                    ossProperties.getAccessKeyId(),
                    ossProperties.getAccessKeySecret()
            );
            ossClient.putObject(ossProperties.getBucketName(), fileName, inputStream);
            ossClient.shutdown();

            String url = "https://" + ossProperties.getBucketName() + "." +
                    ossProperties.getEndpoint() + "/" + fileName;
            log.info("文件上传成功: {}", url);
            return url;
        } catch (IOException e) {
            log.error("文件上传失败", e);
            throw new RuntimeException("文件上传失败: " + e.getMessage(), e);
        }
    }

    /**
     * 删除 OSS 文件
     *
     * @param fileUrl 文件的 URL
     */
    public void deleteFile(String fileUrl) {
        try {
            URI uri = new URI(fileUrl);
            String key = uri.getPath();
            if (key != null && key.startsWith("/")) {
                key = key.substring(1);
            }
            OSS ossClient = new OSSClientBuilder().build(
                    ossProperties.getEndpoint(),
                    ossProperties.getAccessKeyId(),
                    ossProperties.getAccessKeySecret()
            );
            try {
                ossClient.deleteObject(ossProperties.getBucketName(), key);
            } finally {
                ossClient.shutdown();
            }
        } catch (Exception e) {
            log.error("删除 OSS 文件失败: {}", fileUrl, e);
            throw new RuntimeException("删除文件失败", e);
        }
    }
}
