package org.example.cmsinteraction.modules.user.service.emailservice;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class EmailService {
    private final JavaMailSender mailSender;
    private final StringRedisTemplate redisTemplate;
    @Value("${spring.mail.username}")
    private String fromEmail;

    private static final String SEND_LIMIT_PREFIX = "email:send_limit:";
    private static final long SEND_LIMIT_SECONDS = 60;

    /**
     * 检查邮箱发送频率限制（同一邮箱 60 秒内只能发一次）
     * @param email 邮箱地址
     * @return 剩余冷却秒数（0=可以发送，>0=还需等待的秒数）
     */
    public long checkSendLimit(String email) {
        String key = SEND_LIMIT_PREFIX + email;
        Long remaining = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        if (remaining != null && remaining > 0) {
            return remaining;
        }
        // 设置 60 秒冷却标记
        redisTemplate.opsForValue().set(key, "1", SEND_LIMIT_SECONDS, TimeUnit.SECONDS);
        return 0;
    }

    /**
     * 发送验证码 修改密码
     * @param toEmail
     */
    public void sendVerificationCode(String toEmail) {
        String code = String.format("%06d", new Random().nextInt(999999));
        redisTemplate.opsForValue().set("email:code:" + toEmail, code, 5, TimeUnit.MINUTES);
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);   // 显式设置
        message.setTo(toEmail);
        message.setSubject("修改密码验证码");
        message.setText("您正在修改密码，验证码是：" + code + "，5分钟内有效。");
        mailSender.send(message);
    }

    /**
     * 发送验证码 注册
     * @param toEmail
     */
    public void sendRegisterCode(String toEmail) {
        String code = String.format("%06d", new Random().nextInt(999999));
        redisTemplate.opsForValue().set("email:code:" + toEmail, code, 5, TimeUnit.MINUTES);
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);   // 显式设置
        message.setTo(toEmail);
        message.setSubject("注册验证码");
        message.setText("您正在注册，验证码是：" + code + "，5分钟内有效。");
        mailSender.send(message);
    }


    /**
     * 验证验证码
     * @param email
     * @param code
     * @return
     */
    public boolean verifyCode(String email, String code) {
        String cached = redisTemplate.opsForValue().get("email:code:" + email);
        if (code.equals(cached)) {
            redisTemplate.delete("email:code:" + email);
            return true;
        }
        return false;
    }
}