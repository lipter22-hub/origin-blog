<script setup>
/**
 * 分类页 — 按分类筛选文章列表（无限滚动版）
 * 布局复用首页掘金风格卡片（图右文左）+ 下拉自动加载，顶部显示当前分类名
 * 路由参数：/category/:id
 */
import { ref, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { View, Star, ChatDotSquare } from '@element-plus/icons-vue'
import { getArticles, getCategories } from '@/api/public'
import { useInfiniteScroll } from '@/composables/useInfiniteScroll'

const router = useRouter()
const route = useRoute()

/** 当前分类名称 */
const categoryName = ref('')

/** 文章列表（追加模式） */
const articles = ref([])

/** 文章总数（来自首次请求的 total，用于标题栏展示） */
const totalCount = ref(0)

const pageSize = 10

/** 当前分类ID */
const currentCategoryId = () => Number(route.params.id)

/**
 * 根据分类ID查找分类名称
 * @param {number} categoryId - 分类ID
 */
async function fetchCategoryName(categoryId) {
  try {
    const res = await getCategories()
    if (res.data) {
      const cat = res.data.find(c => c.id === categoryId)
      categoryName.value = cat ? cat.name : '未知分类'
    }
  } catch {
    categoryName.value = '分类'
  }
}

/**
 * 加载指定页的文章并追加到列表
 * <p>第1页替换数组，后续页追加到末尾</p>
 * @param {number} page - 页码
 * @returns {Promise<{ pages: number }>}
 */
async function loadArticles(page) {
  const categoryId = currentCategoryId()
  if (!categoryId) return { pages: 0 }
  const res = await getArticles({ pageNum: page, pageSize, categoryId })
  if (res.data) {
    const newRecords = res.data.records || []
    if (page === 1) {
      articles.value = newRecords
      totalCount.value = res.data.total || 0
    } else {
      articles.value.push(...newRecords)
    }
    return { pages: res.data.pages || 0 }
  }
  return { pages: 0 }
}

// 无限滚动 composable
const { sentinelRef, loading, noMore, initialized, reset } = useInfiniteScroll(loadArticles)

/** 跳转文章详情 */
function goArticle(id) { router.push(`/article/${id}`) }

/** 跳转分类页（阻止冒泡） */
function goCategoryStop(e, categoryId) {
  e.stopPropagation()
  router.push(`/category/${categoryId}`)
}

/** 跳转标签页（阻止冒泡） */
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

// 监听路由参数变化：切换分类时重置并重新加载
watch(() => route.params.id, async (newId) => {
  if (newId) {
    await fetchCategoryName(Number(newId))
    reset()
  }
}, { immediate: true })
</script>

<template>
  <div class="category-page">
    <!-- 分类标题 -->
    <div class="category-header">
      <span class="back-link" @click="router.push('/')">← 返回首页</span>
      <h2 class="category-title">📂 {{ categoryName }}</h2>
      <span class="article-count" v-if="totalCount > 0">共 {{ totalCount }} 篇文章</span>
    </div>

    <!-- 加载骨架屏（首次加载） -->
    <div v-if="!initialized && articles.length === 0" class="loading-area">
      <el-skeleton v-for="i in 4" :key="i" animated class="card-skeleton">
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

    <!-- 文章卡片列表（无限滚动追加） -->
    <div v-else-if="articles.length > 0" class="article-list">
      <div
        v-for="article in articles"
        :key="article.id"
        class="article-card"
        @click="goArticle(article.id)"
      >
        <div class="card-inner">
          <div class="card-body">
            <h3 class="card-title">
              <span v-if="article.isTop === 1" class="top-tag">置顶</span>
              {{ article.title }}
            </h3>
            <p class="card-summary">{{ truncateSummary(article.summary, 100) }}</p>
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

    <!-- 空状态 -->
    <div v-else-if="initialized && articles.length === 0" class="empty-area">
      <el-empty description="该分类下暂无文章" />
    </div>
  </div>
</template>

<style scoped>
/* ========== 页面整体 ========== */
.category-page {
  background: var(--bg-card);
  border-radius: 8px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
  overflow: hidden;
}

/* ---- 分类标题 ---- */
.category-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--border-light);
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

.category-title {
  font-size: 20px;
  font-weight: 600;
  color: var(--text-primary);
  margin: 0;
}

.article-count {
  font-size: 13px;
  color: var(--text-secondary);
  margin-left: auto;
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

/* 置顶标签 */
.top-tag {
  display: inline-block;
  background: linear-gradient(135deg, #ff6b6b, #ee5a24);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  padding: 1px 6px;
  border-radius: 3px;
  margin-right: 6px;
  vertical-align: middle;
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

/* 内容标签用浅蓝色底 + 蓝色文字，与灰色分类标签区分 */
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