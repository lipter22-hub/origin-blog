import request from './request'
import axios from 'axios'

/**
 * 用户端公开 API 封装
 * 对应后端 PublicArticleController、PublicCategoryController 等
 */

/**
 * 分页获取已发布文章列表
 * @param {Object} params - 查询参数
 * @param {number} params.pageNum - 页码（默认 1）
 * @param {number} params.pageSize - 每页条数（默认 10）
 * @param {string} [params.keyword] - 关键词（模糊搜索标题+摘要）
 * @param {number} [params.categoryId] - 分类ID（筛选指定分类）
 * @returns {Promise} 分页结果 { records, total, current, pages }
 */
export function getArticles(params) {
  return request({ url: '/public/articles', method: 'get', params })
}

/**
 * 获取热门文章 Top10（按阅读量降序）
 * @returns {Promise} 热门文章数组
 */
export function getHotArticles() {
  return request({ url: '/public/articles/hot', method: 'get' })
}

/**
 * 获取活跃作者 Top10（按已发布文章数降序）
 * @returns {Promise} 活跃作者数组 [{ id, nickname, avatar, articleCount }]
 */
export function getTopAuthors() {
  return request({ url: '/public/authors/top', method: 'get' })
}

/**
 * 获取文章详情
 * @param {number} id - 文章ID
 * @returns {Promise} 文章详情对象
 */
export function getArticleDetail(id) {
  return request({ url: `/public/articles/${id}`, method: 'get' })
}

/**
 * 搜索文章
 * @param {Object} params - 搜索参数
 * @param {string} params.keyword - 搜索关键词
 * @param {number} params.pageNum - 页码
 * @param {number} params.pageSize - 每页条数
 * @returns {Promise} 搜索结果分页
 */
export function searchArticles(params) {
  return request({ url: '/public/articles/search', method: 'get', params })
}

/**
 * 点赞文章（需要 JWT 登录）
 * @param {number} id - 文章ID
 * @returns {Promise}
 */
export function likeArticle(id) {
  return request({ url: `/public/articles/${id}/like`, method: 'post' })
}

/**
 * 收藏/取消收藏文章（toggle 模式，需要 JWT 登录）
 * @param {number} id - 文章ID
 * @returns {Promise} { code: 200, data: true（已收藏）/ false（已取消） }
 */
export function favoriteArticle(id) {
  return request({ url: `/public/articles/${id}/favorite`, method: 'post' })
}

/**
 * 获取所有启用的分类列表
 * @returns {Promise} 分类数组 [{ id, name }]
 */
export function getCategories() {
  return request({ url: '/public/categories', method: 'get' })
}

/**
 * 用户端登录
 * @param {Object} loginData - { username, password }
 * @returns {Promise} { code: 200, data: { token, userId, nickname, avatar, role } }
 */
export function login(loginData) {
  return request({ url: '/public/auth/login', method: 'post', data: loginData })
}

/**
 * 用户端发送注册验证码到邮箱
 * @param {string} email - 接收验证码的邮箱地址
 * @returns {Promise} { code: 200, msg: "验证码已发送，请查收邮件" }
 */
export function sendRegisterCode(email) {
  return request({ url: '/public/auth/send-register-code', method: 'post', data: { email } })
}

/**
 * 用户端注册（需先获取邮箱验证码）
 * @param {Object} registerData - { username, password, email, captchaCode, nickname?, phone?, gender?, birthday?, remark?, avatar? }
 * @returns {Promise} { code: 200, data: "注册成功，请登录" }
 */
export function register(registerData) {
  return request({ url: '/public/auth/register', method: 'post', data: registerData })
}

/**
 * 获取文章评论树（嵌套结构，含用户昵称/头像）
 * @param {number} articleId - 文章ID
 * @returns {Promise} 评论树数组 [{ id, content, userNickname, userAvatar, children, ... }]
 */
export function getComments(articleId) {
  return request({ url: `/public/comments/article/${articleId}`, method: 'get' })
}

/**
 * 发表评论/回复（需要 JWT 登录）
 * @param {Object} data - { articleId, content, parentId?, replyToUserId? }
 * @returns {Promise} 保存后的评论对象
 */
export function postComment(data) {
  return request({ url: '/public/comments', method: 'post', data })
}

/**
 * 点赞评论
 * @param {number} commentId - 评论ID
 * @returns {Promise} { data: 点赞后的总点赞数 }
 */
export function likeComment(commentId) {
  return request({ url: `/public/comments/${commentId}/like`, method: 'post' })
}

/**
 * 关注/取关作者（toggle 模式，需要 JWT 登录）
 * @param {number} authorId - 作者ID
 * @returns {Promise} { code: 200, data: true（已关注）/ false（已取关） }
 */
/**
 * 检查当前用户是否已关注指定作者
 * @param {number} authorId - 作者ID
 * @returns {Promise} { code: 200, data: true=已关注 / false=未关注 }
 */
export function checkFollow(authorId) {
  return request({ url: `/public/follow/check/${authorId}`, method: 'get' })
}

/**
 * 关注/取关作者（toggle 模式，需要 JWT 登录）
 * @param {number} authorId - 作者ID
 * @returns {Promise} { code: 200, data: true（已关注）/ false（已取关） }
 */
export function toggleFollow(authorId) {
  return request({ url: `/public/follow/toggle/${authorId}`, method: 'post' })
}

/**
 * 获取登录门槛验证码图片
 * <p>
 * 后端返回 JPEG 图片二进制 + 响应头 captcha-key（Redis 中的验证码唯一标识）。
 * 前端需要在登录请求中把 captchaCode（用户输入）和 captchaKey（本函数返回的 key）一并提交
 * </p>
 * @returns {Promise<{ blobUrl: string, captchaKey: string }>} 验证码图片的 blob URL + 唯一标识 key
 */
export async function getCaptcha() {
  const res = await axios.get('/api/public/auth/captcha', { responseType: 'blob' })
  // 从响应头读取 captcha-key（后端返回的 Redis key）
  const captchaKey = res.headers['captcha-key'] || ''
  // 将 blob 转为浏览器本地 URL 供 <img> 标签使用
  const blobUrl = URL.createObjectURL(res.data)
  return { blobUrl, captchaKey }
}

// ==================== 通知 API ====================

/**
 * 获取通知分页列表
 * @param {Object} params - { pageNum, pageSize }
 * @returns {Promise} 分页结果
 */
export function getNotifications(params) {
  return request({ url: '/public/notifications', method: 'get', params })
}

/**
 * 获取未读通知数（铃铛角标用）
 * @returns {Promise} { data: 未读数量 }
 */
export function getUnreadCount() {
  return request({ url: '/public/notifications/unread', method: 'get' })
}

/**
 * 标记单条通知已读
 * @param {number} id - 通知ID
 */
export function markRead(id) {
  return request({ url: `/public/notifications/${id}/read`, method: 'put' })
}

/**
 * 标记全部通知已读
 */
export function markAllRead() {
  return request({ url: '/public/notifications/read-all', method: 'put' })
}

// ==================== 用户/个人中心 API ====================

/**
 * 获取当前用户个人中心数据（含统计数据）
 * @returns {Promise} 用户信息 + articleCount/followingCount/followerCount
 */
export function getMyProfile() {
  return request({ url: '/public/user/profile', method: 'get' })
}

/**
 * 获取指定用户公开信息
 * @param {number} userId
 */
export function getUserProfile(userId) {
  return request({ url: `/public/user/profile/${userId}`, method: 'get' })
}

/**
 * 获取当前用户的文章列表（分页）
 * @param {Object} params - { pageNum, pageSize }
 */
export function getMyArticles(params) {
  return request({ url: '/public/user/articles', method: 'get', params })
}

/**
 * 获取指定用户的文章列表
 * @param {number} userId
 * @param {Object} params
 */
export function getUserArticles(userId, params) {
  return request({ url: `/public/user/articles/${userId}`, method: 'get', params })
}

/**
 * 获取收藏文章列表
 * @param {Object} params - { pageNum, pageSize }
 */
export function getFavorites(params) {
  return request({ url: '/public/user/favorites', method: 'get', params })
}

/**
 * 获取关注列表
 */
export function getFollowing() {
  return request({ url: '/public/user/following', method: 'get' })
}

/**
 * 获取粉丝列表
 */
export function getFollowers() {
  return request({ url: '/public/user/followers', method: 'get' })
}

/** 修改个人资料 */
export function updateProfile(data) {
  return request({ url: '/public/user/profile', method: 'put', data })
}

/** 修改密码（已登录，需原密码） */
export function changePassword(data) {
  return request({ url: '/public/auth/change-password', method: 'put', data })
}

/** 发送重置密码验证码 */
export function sendResetCode(email) {
  return request({ url: '/public/auth/send-reset-code', method: 'post', data: { email } })
}

/** 通过邮箱验证码重置密码（忘记密码） */
export function resetPassword(data) {
  return request({ url: '/public/auth/reset-password', method: 'post', data })
}

/** 获取草稿列表 */
export function getDrafts(params) {
  return request({ url: '/public/user/drafts', method: 'get', params })
}

/**
 * 创建新草稿
 * @param {Object} data - { title, content, cover?, categoryId?, summary? }
 * @returns {Promise} { data: { id: 草稿ID } }
 */
export function createDraft(data) {
  return request({ url: '/public/user/drafts', method: 'post', data })
}

/**
 * 更新已有草稿（仅作者本人可操作）
 * @param {number} id - 草稿ID
 * @param {Object} data - 要更新的字段 { title?, content?, cover?, categoryId?, summary? }
 */
export function updateDraft(id, data) {
  return request({ url: `/public/user/drafts/${id}`, method: 'put', data })
}

/**
 * 发布草稿（status 0→1）
 * @param {number} id - 草稿ID
 */
export function publishDraft(id, scheduledPublishTime = null) {
  const data = scheduledPublishTime ? { scheduledPublishTime } : {}
  return request({ url: `/public/user/drafts/${id}/publish`, method: 'put', data })
}

/**
 * 用户自行下架自己的文章（status 1→2）
 * @param {number} id - 文章ID
 */
export function offlineArticle(id) {
  return request({ url: `/public/user/articles/${id}/offline`, method: 'put' })
}

/**
 * 用户自行删除自己的文章（逻辑删除）
 * @param {number} id - 文章ID
 */
export function deleteArticle(id) {
  return request({ url: `/public/user/articles/${id}`, method: 'delete' })
}

/**
 * 提交内容举报
 * @param {Object} data - { targetType: 'ARTICLE'|'COMMENT', targetId: number, reason: string }
 */
export function submitReport(data) {
  return request({ url: '/public/report', method: 'post', data })
}

/** 获取阅读历史 */
export function getReadHistory(params) {
  return request({ url: '/public/user/read-history', method: 'get', params })
}

/** 清空阅读历史 */
export function clearReadHistory() {
  return request({ url: '/public/user/read-history', method: 'delete' })
}

// ==================== 系列 API ====================

/**
 * 获取指定作者的系列列表
 * @param {number} authorId - 作者ID
 * @returns {Promise} 系列数组 [{ id, title, articleCount, ... }]
 */
export function getAuthorSeries(authorId) {
  return request({ url: `/public/series/author/${authorId}`, method: 'get' })
}

/**
 * 获取系列详情（含文章列表）
 * @param {number} seriesId - 系列ID
 * @returns {Promise} 系列信息 + articles 列表
 */
export function getSeriesDetail(seriesId) {
  return request({ url: `/public/series/${seriesId}`, method: 'get' })
}

/**
 * 获取系列文章导航（上一篇/下一篇）
 * @param {number} seriesId - 系列ID
 * @param {number} articleId - 当前文章ID
 * @returns {Promise} { seriesId, seriesTitle, totalCount, currentIndex, prev, next }
 */
export function getSeriesNav(seriesId, articleId) {
  return request({ url: `/public/series/${seriesId}/nav`, method: 'get', params: { articleId } })
}

/**
 * 获取文章所属的系列信息
 * @param {number} articleId - 文章ID
 * @returns {Promise} 系列信息 或 null
 */
export function getArticleSeries(articleId) {
  return request({ url: `/public/series/article/${articleId}`, method: 'get' })
}

/**
 * 将文章添加到系列（需 JWT 登录，仅系列作者可操作）
 * @param {number} seriesId - 系列ID
 * @param {number} articleId - 文章ID
 */
export function addArticleToSeries(seriesId, articleId) {
  return request({ url: `/public/series/${seriesId}/articles/${articleId}`, method: 'post' })
}

/**
 * 创建系列（Write 页面快捷创建，需登录）
 * @param {Object} data - { title, description?, cover? }
 * @returns {Promise} { data: { id, title } }
 */
export function createSeries(data) {
  return request({ url: '/public/series', method: 'post', data })
}

// ==================== 标签 API ====================

/** 获取全部标签列表 */
export function getAllTags() {
  return request({ url: '/public/tags/all', method: 'get' })
}

/**
 * 获取热门标签列表
 * @param {number} limit - 数量
 */
export function getHotTags(limit = 20, categoryId = null) {
  const params = { limit }
  if (categoryId) params.categoryId = categoryId
  return request({ url: '/public/tags/hot', method: 'get', params })
}

/**
 * 按标签搜索文章
 * @param {number} tagId
 * @param {Object} params - { pageNum, pageSize }
 */
export function getTagArticles(tagId, params) {
  return request({ url: `/public/tags/${tagId}/articles`, method: 'get', params })
}

// ==================== 版本历史 API ====================

/**
 * 获取文章版本列表
 * @param {number} articleId - 文章ID
 */
export function getVersions(articleId) {
  return request({ url: `/public/user/articles/${articleId}/versions`, method: 'get' })
}

/**
 * 获取版本详情（含正文）
 * @param {number} versionId - 版本ID
 */
export function getVersionDetail(versionId) {
  return request({ url: `/public/user/articles/versions/${versionId}`, method: 'get' })
}

/**
 * 回滚到指定版本
 * @param {number} articleId - 文章ID
 * @param {number} versionId - 版本ID
 */
export function rollbackVersion(articleId, versionId) {
  return request({ url: `/public/user/articles/${articleId}/versions/${versionId}/rollback`, method: 'post' })
}

// ==================== AI API ====================

/**
 * AI 代码解释
 * @param {string} code - 代码文本
 */
export function explainCode(code) {
  return request({ url: '/public/ai/write', method: 'post', data: { action: 'code_explain', content: code } })
}

// ==================== RAG 问答 API ====================

/**
 * RAG 知识库问答
 * @param {string} question - 用户问题
 */
export function askRag(question) {
  return request({ url: '/public/ai/ask', method: 'post', data: { question } })
}