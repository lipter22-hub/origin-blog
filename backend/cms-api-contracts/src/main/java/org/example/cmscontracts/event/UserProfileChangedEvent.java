package org.example.cmscontracts.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 用户资料变更事件（Step 2）
 *
 * <h3>为什么用事件而不是直接调用</h3>
 * <p>
 * 作者昵称/头像改成"文章上的冗余快照"后，用户改名/换头像需要刷新文章快照。
 * 如果用户模块直接调用文章模块，就形成 <b>user → article 的模块依赖</b>；
 * 而将来内容域要独立成 content-service、用户域独立成 user-service，
 * 这种同步依赖会变成跨进程调用，且会让两个域无法单独拆分（ArchUnit 会报循环依赖）。
 * </p>
 * <p>
 * 标准做法：用户域只发事件，内容域自己消费并更新自己的数据。
 * 消息体放在 {@code cms-api-contracts}（跨服务共享），实现 {@link Serializable} 并带 fixed serialVersionUID。
 * </p>
 *
 * <h3>投递路径</h3>
 * <pre>
 *   user-service（当前在单体里）--user.profile.changed--> article 模块的 AuthorSnapshotConsumer
 *   → ArticleService.refreshAuthorSnapshot(...)
 *   将来 content-service 独立后，消费方换成 content-service 的消费者，事件格式不变。
 * </pre>
 *
 * <h3>消费端幂等</h3>
 * <p>
 * 刷新快照是"覆盖写"，天然幂等，重复消费无副作用。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileChangedEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户 ID（= 文章 author_id） */
    private Long userId;

    /** 登录名（昵称缺失时的回退显示名） */
    private String username;

    /** 昵称（优先作为作者显示名） */
    private String nickname;

    /** 头像 URL */
    private String avatar;
}
