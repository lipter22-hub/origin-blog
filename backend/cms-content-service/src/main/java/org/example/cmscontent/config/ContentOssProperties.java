package org.example.cmscontent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 阿里云 OSS 配置（Step 3：随内容域从主站迁移）
 *
 * <p>附件上传/删除属于内容域；密钥从环境变量注入（.env 的
 * ALIYUN_OSS_ACCESS_KEY_ID / ALIYUN_OSS_ACCESS_KEY_SECRET），不写进仓库。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "aliyun.oss")
public class ContentOssProperties {

    /** OSS 地域节点（如 oss-cn-hangzhou.aliyuncs.com） */
    private String endpoint;

    /** AccessKey ID */
    private String accessKeyId;

    /** AccessKey Secret */
    private String accessKeySecret;

    /** Bucket 名称 */
    private String bucketName;
}
