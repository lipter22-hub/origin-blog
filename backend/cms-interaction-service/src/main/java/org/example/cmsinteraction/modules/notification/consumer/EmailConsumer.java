package org.example.cmsinteraction.modules.notification.consumer;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.modules.notification.dto.EmailMessage;
import org.example.cmsinteraction.modules.user.dto.UserEmailProfileDTO;
import org.example.cmsinteraction.modules.user.service.UserService;
import org.example.cmsinteraction.modules.user.service.emailservice.EmailService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 邮件通知消费者 — HTML 格式邮件
 * <p>
 * 监听 email.queue，收到消息后发送格式化的 HTML 邮件。
 * 校验用户通知开关（email_notify=1 才发送）+ 频率限制（60秒/邮箱）。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.interaction.consumers-enabled", havingValue = "true")
public class EmailConsumer {

    private final JavaMailSender mailSender;

    /**
     * 用户模块的服务接口（替代原来直接注入的 UserMapper）。
     * <p>
     * 发邮件确实需要 email、emailNotify —— 但这是<b>用户模块的字段</b>，
     * 而且 email 是敏感信息。所以不直接用 User 实体，而是走
     * {@code getEmailProfile(userId)} 拿一个只含发信必要字段的 DTO。
     * </p>
     */
    private final UserService userService;

    private final EmailService emailService;

    @Value("${spring.mail.username}")
    private String fromEmail;

    /** 发送者显示名称 */
    private static final String SENDER_NAME = "源点 CMS";

    /**
     * 消费邮件通知消息
     */
    @RabbitListener(queues = RabbitMQConfig.EMAIL_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void handleEmailMessage(EmailMessage message) {
        try {
            // 1. 校验用户是否存在且开启邮件通知
            //    走用户模块的窄接口，只拿到发信必要的字段（不含密码等）
            UserEmailProfileDTO user = userService.getEmailProfile(message.getToUserId());
            if (user == null || user.getEmail() == null) {
                log.debug("用户不存在或无邮箱: userId={}", message.getToUserId());
                return;
            }
            // 邮箱格式校验
            if (!user.getEmail().contains("@")) {
                log.debug("用户邮箱格式无效，跳过: userId={}, email={}", message.getToUserId(), user.getEmail());
                return;
            }
            if (user.getEmailNotify() != null && user.getEmailNotify() == 0) {
                log.debug("用户关闭了邮件通知: userId={}", message.getToUserId());
                return;
            }

            // 2. 检查发送频率限制
            long remaining = emailService.checkSendLimit(user.getEmail());
            if (remaining > 0) {
                log.debug("邮件发送限流: email={}, 剩余{}秒", user.getEmail(), remaining);
                return;
            }

            // 3. 构建 HTML 邮件
            String subject = message.getSubject() != null ? message.getSubject() : "源点 CMS 通知";
            String html = buildHtmlEmail(subject, message.getContent(),
                    user.getNickname() != null ? user.getNickname() : user.getUsername());

            // 4. 发送
            MimeMessage mimeMsg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMsg, true, "UTF-8");
            helper.setFrom(new InternetAddress(fromEmail, SENDER_NAME));
            helper.setTo(user.getEmail());
            helper.setSubject("【源点 CMS】" + subject);
            helper.setText(html, true);  // true = HTML
            mailSender.send(mimeMsg);
            log.info("邮件通知已发送: to={}, subject={}", user.getEmail(), subject);
        } catch (Exception e) {
            log.error("邮件通知发送失败: toUserId={}", message.getToUserId(), e);
        }
    }

    /**
     * 构建 HTML 邮件模板
     * <p>
     * 简洁专业的通知邮件，包含品牌标识、正文、底部链接
     * </p>
     */
    private String buildHtmlEmail(String title, String content, String nickname) {
        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"></head>
            <body style="margin:0;padding:0;background:#f5f6f7;">
              <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f5f6f7;padding:40px 0;">
                <tr>
                  <td align="center">
                    <table width="560" cellpadding="0" cellspacing="0"
                           style="background:#fff;border-radius:12px;overflow:hidden;
                                  box-shadow:0 2px 12px rgba(0,0,0,0.06);">
                      <!-- 头部 -->
                      <tr>
                        <td style="background:linear-gradient(135deg,#1e80ff,#0d3b7a);
                                   padding:32px 40px;text-align:center;">
                          <span style="color:#fff;font-size:22px;font-weight:700;
                                       letter-spacing:2px;">源点 CMS</span>
                          <p style="color:rgba(255,255,255,0.85);font-size:13px;margin:8px 0 0;">
                            创作 · 分享 · 连接
                          </p>
                        </td>
                      </tr>
                      <!-- 正文 -->
                      <tr>
                        <td style="padding:36px 40px;">
                          <p style="color:#8a919f;font-size:13px;margin:0 0 8px;">Hi，%s</p>
                          <h2 style="color:#252933;font-size:18px;font-weight:600;margin:0 0 20px;">%s</h2>
                          <p style="color:#515767;font-size:15px;line-height:1.8;margin:0 0 28px;">%s</p>
                          <div style="text-align:center;">
                            <a href="http://localhost:5174" target="_blank"
                               style="display:inline-block;padding:10px 32px;
                                      background:#1e80ff;color:#fff;text-decoration:none;
                                      border-radius:6px;font-size:14px;font-weight:500;">
                              前往源点 CMS
                            </a>
                          </div>
                        </td>
                      </tr>
                      <!-- 底部 -->
                      <tr>
                        <td style="padding:20px 40px;background:#fafafa;
                                   border-top:1px solid #f0f0f0;text-align:center;">
                          <p style="color:#c2c8d1;font-size:12px;margin:0;">
                            此邮件由源点 CMS 系统自动发送，请勿回复。
                          </p>
                          <p style="color:#c2c8d1;font-size:12px;margin:4px 0 0;">
                            如需关闭通知，请前往 <a href="http://localhost:5174/settings"
                            style="color:#1e80ff;">设置 → 消息设置</a>
                          </p>
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """.formatted(nickname, title, content);
    }
}