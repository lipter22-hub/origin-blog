<template>
  <div class="article-detail-page">
    <!-- 顶部返回栏 -->
    <div class="back-bar">
      <el-button text @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        返回文章列表
      </el-button>
    </div>

    <!-- 加载状态 -->
    <div v-if="loading" class="loading-wrap">
      <el-skeleton :rows="8" animated />
    </div>

    <!-- 不存在 -->
    <div v-else-if="!article" class="empty-wrap">
      <el-icon :size="64"><Document /></el-icon>
      <p>文章不存在或已被删除</p>
      <el-button type="primary" @click="goBack">返回列表</el-button>
    </div>

    <!-- 文章详情 -->
    <template v-else>
      <!-- 封面大图 -->
      <div class="cover-banner" v-if="article.cover">
        <img :src="article.cover" alt="封面" />
      </div>

      <!-- 标题区 -->
      <div class="article-header">
        <h1 class="article-title">{{ article.title }}</h1>
        <div class="article-meta">
          <div class="meta-left">
            <span class="meta-item">
              <el-icon :size="14"><User /></el-icon>
              {{ article.authorName || '未知作者' }}
            </span>
            <span class="meta-divider">·</span>
            <span class="meta-item" v-if="article.categoryName">
              <el-icon :size="14"><Folder /></el-icon>
              {{ article.categoryName }}
            </span>
            <span class="meta-divider">·</span>
            <span class="meta-item">
              <el-icon :size="14"><Clock /></el-icon>
              {{ formatDate(article.publishTime || article.createTime) }}
            </span>
          </div>
          <div class="meta-right">
            <el-tag
              :type="article.status === 1 ? 'success' : article.status === 0 ? 'info' : 'danger'"
              effect="light"
              round
              size="small"
            >
              {{ article.status === 1 ? '已发布' : article.status === 0 ? '草稿' : '下架' }}
            </el-tag>
          </div>
        </div>
      </div>

      <!-- 统计卡片 -->
      <el-row :gutter="16" class="stats-row">
        <el-col :span="8">
          <div class="mini-stat" style="border-left-color: #409eff">
            <span class="mini-stat-val">{{ article.views || 0 }}</span>
            <span class="mini-stat-label">阅读量</span>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="mini-stat" style="border-left-color: #e6a23c">
            <span class="mini-stat-val">{{ article.likes || 0 }}</span>
            <span class="mini-stat-label">点赞数</span>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="mini-stat" style="border-left-color: #f56c6c">
            <span class="mini-stat-val">{{ article.favorites || 0 }}</span>
            <span class="mini-stat-label">收藏量</span>
          </div>
        </el-col>
      </el-row>

      <!-- 摘要 -->
      <div class="summary-box" v-if="article.summary">
        <div class="summary-label">摘要</div>
        <p class="summary-text">{{ article.summary }}</p>
      </div>

      <!-- 正文 -->
      <el-card class="content-card">
        <div class="article-content" v-html="article.content"></div>
      </el-card>

      <!-- 评论区 -->
      <el-card id="comments" class="comment-section">
        <template #header>
          <div class="comment-header">
            <span class="comment-title">
              <el-icon><ChatDotRound /></el-icon>
              评论（{{ comments.length }}）
            </span>
          </div>
        </template>

        <!-- 发表评论 -->
        <div class="comment-editor">
          <el-input
            v-model="commentContent"
            type="textarea"
            :rows="3"
            placeholder="写下你的评论..."
            maxlength="500"
            show-word-limit
          />
          <div class="comment-editor-actions">
            <el-button type="primary" :loading="submitting" @click="handleSubmitComment">
              发表评论
            </el-button>
          </div>
        </div>

        <el-divider />

        <!-- 评论列表 -->
        <div v-if="commentLoading" class="comment-loading">
          <el-skeleton :rows="3" animated />
        </div>
        <div v-else-if="comments.length === 0" class="comment-empty">
          暂无评论，快来抢沙发吧 ~
        </div>
        <div v-else class="comment-list">
          <CommentItem
            v-for="item in comments"
            :key="item.id"
            :comment="item"
            :depth="0"
            @comment-submitted="loadComments"
          />
        </div>
      </el-card>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, User, Folder, Clock, Document, ChatDotRound } from '@element-plus/icons-vue'
import { getArticleDetail } from '@/api/article'
import { getCommentTree, createComment } from '@/api/comment'
import CommentItem from './CommentItem.vue'

const route = useRoute()
const router = useRouter()

const article = ref(null)
const loading = ref(true)

// 评论相关状态
const comments = ref([])
const commentLoading = ref(false)
const commentContent = ref('')
const submitting = ref(false)

// 格式化日期
const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.replace('T', ' ').substring(0, 10)
}

// 返回上一页
const goBack = () => {
  router.back()
}

// 加载评论
const loadComments = async () => {
  commentLoading.value = true
  try {
    const res = await getCommentTree(article.value.id)
    if (res.code === 200) {
      comments.value = res.data || []
    }
  } catch {
    // 忽略加载失败
  } finally {
    commentLoading.value = false
  }
}

// 发表一级评论
const handleSubmitComment = async () => {
  const content = commentContent.value.trim()
  if (!content) {
    ElMessage.warning('请输入评论内容')
    return
  }
  submitting.value = true
  try {
    const res = await createComment({
      articleId: article.value.id,
      content
    })
    if (res.code === 200) {
      ElMessage.success('评论发表成功')
      commentContent.value = ''
      loadComments()
    } else {
      ElMessage.error(res.msg || '评论失败')
    }
  } catch {
    ElMessage.error('请求失败')
  } finally {
    submitting.value = false
  }
}

// 加载文章详情
const loadArticle = async () => {
  loading.value = true
  try {
    const id = route.params.id
    const res = await getArticleDetail(id)
    if (res.code === 200) {
      article.value = res.data
    } else {
      article.value = null
    }
  } catch {
    article.value = null
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await loadArticle()
  if (article.value) {
    loadComments()
  }
  // 如果 URL 带 #comments 锚点，滚动到评论区
  if (route.hash === '#comments') {
    setTimeout(() => {
      const el = document.getElementById('comments')
      if (el) {
        el.scrollIntoView({ behavior: 'smooth', block: 'start' })
      }
    }, 300)
  }
})
</script>

<style scoped>
.article-detail-page {
  max-width: 900px;
  margin: 0 auto;
  padding: 0 0 40px;
}

/* 返回栏 */
.back-bar {
  margin-bottom: 16px;
}

/* 加载 */
.loading-wrap,
.empty-wrap {
  text-align: center;
  padding: 80px 20px;
}
.empty-wrap p {
  font-size: 15px;
  color: #909399;
  margin: 16px 0 20px;
}

/* 封面 */
.cover-banner {
  width: 100%;
  border-radius: 12px;
  overflow: hidden;
  margin-bottom: 24px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
}
.cover-banner img {
  width: 100%;
  display: block;
  max-height: 400px;
  object-fit: cover;
}

/* 标题区 */
.article-header {
  margin-bottom: 20px;
}
.article-title {
  font-size: 28px;
  font-weight: 700;
  color: #303133;
  line-height: 1.4;
  margin: 0 0 14px;
}
.article-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}
.meta-left {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: #909399;
  flex-wrap: wrap;
}
.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.meta-divider {
  margin: 0 4px;
}

/* 统计卡片 */
.stats-row {
  margin-bottom: 20px;
}
.mini-stat {
  background: #fff;
  border-radius: 10px;
  border-left: 3px solid #409eff;
  padding: 14px 20px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  box-shadow: 0 1px 8px rgba(0, 0, 0, 0.03);
}
.mini-stat-val {
  font-size: 22px;
  font-weight: 700;
  color: #303133;
}
.mini-stat-label {
  font-size: 12px;
  color: #909399;
}

/* 摘要 */
.summary-box {
  background: #f5f7fa;
  border-radius: 10px;
  padding: 16px 20px;
  margin-bottom: 20px;
}
.summary-label {
  font-size: 12px;
  font-weight: 600;
  color: #909399;
  margin-bottom: 6px;
  text-transform: uppercase;
  letter-spacing: 1px;
}
.summary-text {
  font-size: 14px;
  color: #606266;
  line-height: 1.7;
  margin: 0;
}

/* 正文卡片 */
.content-card {
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  margin-bottom: 24px;
}
.content-card :deep(.el-card__body) {
  padding: 28px 32px;
}

/* 富文本内容 */
.article-content {
  font-size: 15px;
  line-height: 1.9;
  color: #303133;
}
.article-content :deep(p) {
  margin: 0 0 16px;
}
.article-content :deep(img) {
  max-width: 100%;
  border-radius: 8px;
  margin: 12px 0;
}
.article-content :deep(h1),
.article-content :deep(h2),
.article-content :deep(h3) {
  margin: 24px 0 12px;
  color: #303133;
}
.article-content :deep(blockquote) {
  border-left: 3px solid #409eff;
  padding: 8px 16px;
  margin: 16px 0;
  background: #f5f7fa;
  border-radius: 0 8px 8px 0;
  color: #606266;
}
.article-content :deep(pre) {
  background: #f5f7fa;
  border-radius: 8px;
  padding: 16px;
  overflow-x: auto;
}

/* 操作栏 */
.action-bar {
  display: flex;
  justify-content: center;
  padding: 16px 0;
}

/* 评论区 */
.comment-section {
  margin-top: 24px;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}
.comment-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.comment-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
  display: flex;
  align-items: center;
  gap: 6px;
}
.comment-editor {
  margin-bottom: 8px;
}
.comment-editor-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}
.comment-loading {
  padding: 20px 0;
}
.comment-empty {
  text-align: center;
  padding: 40px 0;
  color: #909399;
  font-size: 14px;
}

/* 评论列表 */
.comment-list {
  padding: 0;
}
.comment-item {
  padding: 12px 0;
}
.comment-item:not(.child) {
  border-bottom: 1px solid #f0f0f0;
}
.comment-item:last-child:not(.child) {
  border-bottom: none;
}
.comment-main {
  display: flex;
  gap: 12px;
}
.comment-avatar {
  flex-shrink: 0;
}
.comment-body {
  flex: 1;
  min-width: 0;
}
.comment-user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}
.comment-nickname {
  font-size: 13px;
  font-weight: 600;
  color: #409eff;
}
.comment-time {
  font-size: 12px;
  color: #c0c4cc;
}
.reply-to {
  font-size: 12px;
  color: #909399;
  display: inline-flex;
  align-items: center;
  gap: 2px;
}
.comment-content {
  font-size: 14px;
  color: #303133;
  line-height: 1.6;
  word-break: break-word;
}
.comment-actions {
  margin-top: 4px;
}

/* 子评论区域 */
.comment-children {
  margin-left: 44px;
  margin-top: 4px;
  padding: 8px 12px;
  background: #f9fafb;
  border-radius: 8px;
}
.comment-children .comment-item {
  padding: 8px 0;
}
.comment-children .comment-item:not(:last-child) {
  border-bottom: 1px solid #f0f0f0;
}

/* 回复编辑器 */
.reply-editor {
  margin-left: 44px;
  margin-top: 8px;
  margin-bottom: 8px;
}
.reply-editor-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 8px;
}
</style>