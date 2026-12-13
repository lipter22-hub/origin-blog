package org.example.cmsadmin.common.utils;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.config.OssProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class OssUploadUtil {

    private final OssProperties ossProperties;

    /**
     * 上传文件到阿里云 OSS
     * @param file 上传的文件
     * @param module 模块名称（如 avatar）
     * @return 文件的公开访问 URL
     */
    public String upload(MultipartFile file, String module) {
        // 1. 校验文件
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("上传文件不能为空");
        }

        // 2. 生成唯一文件名
        String originalFilename = file.getOriginalFilename();
        String suffix = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            suffix = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        // 按日期分目录：avatar/2025/03/29/uuid.jpg
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String fileName = module + "/" + datePath + "/" + UUID.randomUUID() + suffix;

        // 3. 上传到 OSS
        try (InputStream inputStream = file.getInputStream()) {
            OSS ossClient = new OSSClientBuilder().build(
                    ossProperties.getEndpoint(),
                    ossProperties.getAccessKeyId(),
                    ossProperties.getAccessKeySecret()
            );
            ossClient.putObject(ossProperties.getBucketName(), fileName, inputStream);
            ossClient.shutdown();

            // 4. 返回 URL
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
     * 删除文件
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
