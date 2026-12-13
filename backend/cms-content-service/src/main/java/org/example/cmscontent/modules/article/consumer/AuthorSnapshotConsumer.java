package org.example.cmscontent.modules.article.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscontent.config.ContentMqConstants;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontracts.event.UserProfileChangedEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 用户资料变更消费者：刷新文章上的作者昵称/头像快照（Step 2）
 *
 * <h3>为什么存在</h3>
 * <p>
 * 文章列表不再 JOIN {@code cms_user}（内容域不允许跨域 SQL），作者信息以快照形式存在
 * {@code cms_article.author_name / author_avatar}。用户改名/换头像后，需要有人把快照刷新。
 * </p>
 * <p>
 * 用户模块只发 {@link UserProfileChangedEvent}，本消费者负责更新文章数据 ——
 * 这样用户模块不依赖文章模块（否则 ArchUnit 会报模块循环依赖），
 * 将来内容域独立后本消费者随文章代码一起搬到 content-service。
 * </p>
 *
 * <h3>幂等</h3>
 * <p>刷新是覆盖写，重复消费无副作用。</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "cms.content.rabbit.consumers-enabled", havingValue = "true")
@RequiredArgsConstructor
public class AuthorSnapshotConsumer {

    private final ArticleService articleService;

    /**
     * 消费用户资料变更事件，刷新该作者所有文章的快照
     *
     * @param event 用户资料变更事件
     */
    @RabbitListener(queues = ContentMqConstants.USER_PROFILE_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void onUserProfileChanged(UserProfileChangedEvent event) {
        if (event == null || event.getUserId() == null) {
            return;
        }
        String displayName = (event.getNickname() != null && !event.getNickname().isBlank())
                ? event.getNickname()
                : event.getUsername();
        log.info("收到用户资料变更事件，刷新作者快照: userId={}, displayName={}", event.getUserId(), displayName);
        try {
            articleService.refreshAuthorSnapshot(event.getUserId(), displayName, event.getAvatar());
        } catch (Exception e) {
            // 规则 35：消费者必须自己吞异常，避免反复重投形成风暴
            log.error("刷新作者快照失败: userId={}, err={}", event.getUserId(), e.getMessage(), e);
        }
    }
}
