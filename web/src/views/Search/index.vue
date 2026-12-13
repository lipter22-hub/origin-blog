<script setup>
/**
 * 搜索页 — 关键词搜索文章 + 结果高亮（无限滚动版）
 * 布局复用首页掘金风格卡片（图右文左）+ 下拉自动加载
 * 路由参数：/search?keyword=xxx
 */
import { ref, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { View, Star, ChatDotSquare, Search as SearchIcon } from '@element-plus/icons-vue'
import { getArticles } from '@/api/public'
import { useInfiniteScroll } from '@/composables/useInfiniteScroll'

const router = useRouter()
const route = useRoute()

/** 搜索关键词（从 URL query 中获取） */
const keyword = ref('')

/** 文章列表（追加模式） */
const articles = ref([])

/** 搜索结果总数 */
const totalCount = ref(0)

/** 是否已执行过搜索 */
const searched = ref(false)

const pageSize = 10

/**
 * 加载指定页的搜索结果并追加到列表
 * @param {number} page - 页码
 * @returns {Promise<{ pages: number }>}
 */
async function loadArticles(page) {
  const kw = keyword.value.trim()
  if (!kw) return { pages: 0 }
  const res = await getArticles({ pageNum: page, pageSize, keyword: kw })
  if (res.data) {
    const newRecords = res.data.records || []
    if (page === 1) {
      articles.value = newRecords
      totalCount.value = res.data.total || 0
      searched.value = true
    } else {
      articles.value.push(...newRecords)
    }
    return { pages: res.data.pages || 0 }
  }
  return { pages: 0 }
}

// 无限滚动 composable
const { sentinelRef, loading, noMore, initialized, reset } = useInfiniteScroll(loadArticles)

/**
 * 高亮文本中的关键词（不区分大小写）
 * @param {string} text - 原始文本
 * @returns {string} 包含 <mark> 标签的 HTML 字符串
 */
function highlight(text) {
  if (!text || !keyword.value) return text
  const kw = keyword.value.trim()
  if (!kw) return text
  const escaped = kw.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const regex = new RegExp(`(${escaped})`, 'gi')
  return text.replace(regex, '<mark class="highlight-mark">$1</mark>')
}

function goArticle(id) { router.push(`/article/${id}`) }

function goCategoryStop(e, categoryId) {
  e.stopPropagation()
  router.push(`/category/${categoryId}`)
}

function goTagStop(e, tagId) {
  e.stopPropagation()
  router.push(`/tag/${tagId}`)
}

function truncateSummary(text, maxLen = 100) {
  if (!text) return ''
  return text.length > maxLen ? text.substring(0, maxLen) + '...' : text
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  const date = new Date(dateStr)
  const now = new Date()
  const diff = now - date
  const days = Math.floor(diff / (1000 * 60 * 60 * 24))
  if (days === 0) return '今天'
  if (days === 1) return '昨天'
  if (days < 30) return `${days} 天前`
  if (days < 365) return `${Math.floor(days / 30)} 个月前`
  return `${Math.floor(days / 365)} 年前`
}

function formatCount(num) {
  if (!num) return '0'
  if (num >= 1000) return (num / 1000).toFixed(1) + 'k'
  return String(num)
}

// 监听路由 query 变化：导航栏搜索框再次搜索时重置
watch(() => route.query.keyword, (newKw) => {
  if (newKw) {
    keyword.value = newKw
    reset()
  }
})

// 初始化：从 URL 获取 keyword（useInfiniteScroll 会自动触发首次加载）
watch(() => route.query.keyword, (kw) => {
  if (kw) keyword.value = kw
}, { immediate: true })
</script>

<template>
  <div class="search-page">
    <!-- 搜索标题 -->
    <div class="search-header">
      <span class="back-link" @click="router.push('/')">← 返回首页</span>
      <h2 class="search-title" v-if="keyword">
        搜索：<span class="keyword-text">"{{ keyword }}"</span>
      </h2>
      <span class="result-count" v-if="searched && totalCount > 0">
        共找到 {{ totalCount }} 篇文章
      </span>
    </div>

    <!-- 搜索引导（未输入关键词时） -->
    <div v-if="!keyword" class="search-guide">
      <el-icon :size="48" color="#c2c8d1"><SearchIcon /></el-icon>
      <p class="guide-text">在上方搜索框输入关键词，探索感兴趣的内容</p>
    </div>

    <!-- 加载骨架屏（首次加载） -->
    <div v-else-if="!initialized && articles.length === 0" class="loading-area">
      <el-skeleton v-for="i in 3" :key="i" animated class="card-skeleton">
        <template #template>
          <div class="skeleton-card">
            <div style="display: flex; gap: 20px;">
              <div style="flex: 1;">
                <el-skeleton-item variant="text" style="width: 60%; margin-bottom: 12px;" />
                <el-skeleton-item variant="text" style="width: 100%; margin-bottom: 8px;" />
                <el-skeleton-item variant="text" style="width: 80%; margin-bottom: 8px;" />
                <el-skeleton-item variant="text" style="width: 30%;" />
              </div>
              <el-skeleton-item variant="image" style="width: 200px; height: 120px; border-radius: 8px; flex-shrink: 0;" />
            </div>
          </div>
        </template>
      </el-skeleton>
    </div>

    <!-- 搜索结果列表（无限滚动追加） -->
    <div v-else-if="articles.length > 0" class="article-list">
      <div
        v-for="article in articles"
        :key="article.id"
        class="article-card"
        @click="goArticle(article.id)"
      >
        <div class="card-inner">
          <div class="card-body">
            <h3 class="card-title" v-html="highlight(article.title)"></h3>
            <p class="card-summary" v-html="highlight(truncateSummary(article.summary, 100))"></p>
            <div class="card-footer">
              <div class="footer-left">
                <el-avatar :size="22" :src="article.authorAvatar" class="footer-avatar">
                  {{ article.authorName?.charAt(0) }}
                </el-avatar>
                <span class="footer-author">{{ article.authorName }}</span>
                <span class="footer-divider">·</span>
                <span class="footer-time">{{ formatDate(article.publishTime) }}</span>
              </div>
              <div class="footer-right">
                <span class="footer-stat"><el-icon><View /></el-icon> {{ formatCount(article.views) }}</span>
                <span class="footer-stat"><el-icon><ChatDotSquare /></el-icon> {{ article.commentCount || 0 }}</span>
                <span class="footer-stat"><el-icon><Star /></el-icon> {{ formatCount(article.likes) }}</span>
                <!-- 内容标签 -->
                <el-tag
                  v-for="(tn, ti) in article.tags"
                  :key="article.tagIds?.[ti] || ti"
                  size="small" class="card-tag content-tag"
                  @click="article.tagIds?.[ti] && goTagStop($event, article.tagIds[ti])"
                >{{ tn }}</el-tag>
                <el-tag
                  v-if="article.categoryName" class="card-tag" size="small" type="info"
                  @click="goCategoryStop($event, article.categoryId)"
                >{{ article.categoryName }}</el-tag>
              </div>
            </div>
          </div>
          <div v-if="article.cover" class="card-cover">
            <img :src="article.cover" :alt="article.title" class="cover-img" loading="lazy" />
          </div>
        </div>
      </div>

      <!-- 底部哨兵 -->
      <div ref="sentinelRef" class="scroll-sentinel">
        <div v-if="loading" class="sentinel-loading">
          <el-icon class="is-loading"><View /></el-icon>
          <span>加载中...</span>
        </div>
        <div v-else-if="noMore" class="sentinel-end">
          <span>— 没有更多了 —</span>
        </div>
      </div>
    </div>

    <!-- 无结果 -->
    <div v-else-if="searched && initialized && articles.length === 0" class="empty-area">
      <el-empty description="未找到相关文章，换个关键词试试" />
    </div>
  </div>
</template>

<style scoped>
/* ========== 页面整体 ========== */
.search-page {
  background: var(--bg-card);
  border-radius: 8px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
  overflow: hidden;
}

/* ---- 搜索标题 ---- */
.search-guide { text-align:center; padding:80px 20px; }
.guide-text { font-size:14px; color:var(--text-secondary); margin:16px 0 0; }

.search-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--border-light);
  flex-wrap: wrap;
}

.back-link {
  font-size: 13px;
  color: #1e80ff;
  cursor: pointer;
  flex-shrink: 0;
}

.back-link:hover {
  opacity: 0.8;
}

.search-title {
  font-size: 20px;
  font-weight: 600;
  color: var(--text-primary);
  margin: 0;
}

.keyword-text {
  color: #1e80ff;
}

.result-count {
  font-size: 13px;
  color: var(--text-secondary);
  margin-left: auto;
}

/* ---- 关键词高亮样式 ---- */
:deep(.highlight-mark) {
  background: #fff3cd;
  color: #e6a23c;
  padding: 1px 2px;
  border-radius: 2px;
  font-weight: 500;
}

/* ---- 骨架屏 ---- */
.loading-area { padding: 16px 20px; }

.card-skeleton {
  margin-bottom: 16px;
}

.skeleton-card {
  padding: 12px 0;
}

/* ---- 文章卡片（border-bottom 分隔，掘金风格） ---- */
.article-list {
  display: flex;
  flex-direction: column;
}

.article-card {
  padding: 16px 20px;
  cursor: pointer;
  transition: background 0.15s;
  border-bottom: 1px solid var(--border-card);
}

.article-card:last-child {
  border-bottom: none;
}

.article-card:hover {
  background: var(--bg-hover);
}

.card-inner {
  display: flex;
  gap: 20px;
  align-items: stretch;
}

/* ---- 文字信息区（左侧） ---- */
.card-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.card-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
  margin: 0 0 8px;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.article-card:hover .card-title {
  color: #1e80ff;
}

.card-summary {
  font-size: 13px;
  color: var(--text-secondary);
  margin: 0 0 12px;
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* ---- 底部统计行 ---- */
.card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.footer-left {
  display: flex;
  align-items: center;
  gap: 6px;
}

.footer-avatar {
  flex-shrink: 0;
}

.footer-author {
  font-size: 12px;
  color: var(--text-regular);
  max-width: 80px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.footer-divider {
  color: #c2c8d1;
  font-size: 12px;
}

.footer-time {
  font-size: 12px;
  color: var(--text-secondary);
}

.footer-right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.footer-stat {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  color: var(--text-secondary);
  white-space: nowrap;
}

.card-tag {
  cursor: pointer;
  font-size: 11px;
  height: 22px;
  line-height: 22px;
  padding: 0 8px;
  border-radius: 4px;
  transition: all 0.2s;
  flex-shrink: 0;
}

.card-tag:hover {
  background-color: #1e80ff !important;
  border-color: #1e80ff !important;
  color: #fff !important;
}

.content-tag {
  background: rgba(30, 128, 255, 0.06) !important;
  border-color: rgba(30, 128, 255, 0.2) !important;
  color: #1e80ff !important;
}
.content-tag:hover {
  background: rgba(30, 128, 255, 0.15) !important;
}

/* ---- 封面图（右侧） ---- */
.card-cover {
  position: relative;
  width: 200px;
  height: 120px;
  flex-shrink: 0;
  overflow: hidden;
  border-radius: 6px;
  background: var(--bg-page);
}

.cover-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.3s;
}

.article-card:hover .cover-img {
  transform: scale(1.05);
}


/* ---- 空状态 ---- */
.empty-area {
  padding: 80px 0;
  text-align: center;
}

/* ---- 无限滚动哨兵 ---- */
.scroll-sentinel {
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 24px 0;
  min-height: 60px;
}

.sentinel-loading {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--text-secondary);
}

.sentinel-end {
  font-size: 13px;
  color: #c2c8d1;
}
</style>