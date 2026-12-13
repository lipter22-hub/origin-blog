<script setup>
/**
 * 用户端首页 — 掘金风格文章列表（无限滚动版）
 * 布局：Tab 切换（关注/推荐/最新/热门）+ 文章卡片（图右文左）+ 下拉自动加载
 * 调用公开 API 获取数据，orderBy 参数控制排序，IntersectionObserver 自动翻页
 */
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { View, Star, ChatDotSquare } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { getArticles, getReadHistory } from '@/api/public'
import { useInfiniteScroll } from '@/composables/useInfiniteScroll'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

/** 当前激活的 Tab：followed / recommend / latest / hot */
const activeTab = ref('recommend')

/** Tab 配置列表（关注Tab 仅登录后显示） */
const tabs = computed(() => {
  const list = []
  if (userStore.isLoggedIn) {
    list.push({ key: 'followed', label: '关注' })
  }
  list.push(
    { key: 'recommend', label: '推荐' },
    { key: 'latest', label: '最新' },
    { key: 'hot', label: '热门' },
  )
  return list
})

/** 文章列表（追加模式，非替换） */
const articles = ref([])

/** 每页条数 */
const pageSize = 10

/**
 * 加载指定页的文章并追加到列表末尾
 * <p>
 * 第1页替换数组（Tab切换/重置场景），后续页追加到末尾
 * </p>
 * @param {number} page - 页码
 * @returns {Promise<{ pages: number }>} 总页数，供 useInfiniteScroll 判断是否还有更多
 */
async function loadArticles(page) {
  const res = await getArticles({
    pageNum: page,
    pageSize,
    orderBy: activeTab.value,
  })
  if (res.data) {
    const newRecords = res.data.records || []
    if (page === 1) {
      articles.value = newRecords
    } else {
      articles.value.push(...newRecords)
    }
    return { pages: res.data.pages || 0 }
  }
  return { pages: 0 }
}

// 无限滚动 composable（自动监听哨兵元素加载下一页）
const { sentinelRef, loading, noMore, initialized, reset } = useInfiniteScroll(loadArticles)

/** 最近阅读列表（首页侧栏用，最多5条） */
const recentReads = ref([])

/** 加载最近阅读 */
async function loadRecentReads() {
  if (!userStore.isLoggedIn) return
  try {
    const res = await getReadHistory({ limit: 5 })
    if (res.data) recentReads.value = res.data
  } catch { /* */ }
}

// 登录状态变化时刷新最近阅读
watch(() => userStore.isLoggedIn, (val) => { if (val) loadRecentReads() })
onMounted(() => loadRecentReads())
// 从文章详情页返回时刷新（页面可能被 keep-alive 缓存，不会重新 mount）
watch(() => route.path, (to) => {
  if (to === '/') loadRecentReads()
})

/**
 * Tab 切换回调
 * <p>
 * 重置列表并从第1页重新加载，关注Tab检查登录状态
 * </p>
 * @param {string} tabKey - 新 Tab 的 key 值
 */
function handleTabChange(tabKey) {
  if (activeTab.value === tabKey) return
  if (tabKey === 'followed' && !userStore.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: '/' } })
    return
  }
  activeTab.value = tabKey
  reset()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

/** 跳转到文章详情页 */
function goArticle(id) { router.push(`/article/${id}`) }

/** 跳转到用户主页（阻止卡片事件冒泡） */
function goProfile(e, userId) {
  e.stopPropagation()
  if (userId) router.push(`/profile/${userId}`)
}

/** 跳转到分类页 */
function goCategory(categoryId) { router.push(`/category/${categoryId}`) }

/** 阻止冒泡跳转分类页 */
function goCategoryStop(e, categoryId) {
  e.stopPropagation()
  goCategory(categoryId)
}

/** 阻止冒泡跳转标签页 */
function goTagStop(e, tagId) {
  e.stopPropagation()
  router.push(`/tag/${tagId}`)
}

/** 截取摘要文本（超长省略） */
function truncateSummary(text, maxLen = 100) {
  if (!text) return ''
  return text.length > maxLen ? text.substring(0, maxLen) + '...' : text
}

/** 格式化发布时间为友好格式 */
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

/** 格式化大数字（超过 1000 显示 k） */
function formatCount(num) {
  if (!num) return '0'
  if (num >= 1000) return (num / 1000).toFixed(1) + 'k'
  return String(num)
}
</script>

<template>
  <div class="home-page">
    <!-- Tab 切换：推荐 / 最新 / 热门 -->
    <div class="tab-bar">
      <span
        v-for="tab in tabs"
        :key="tab.key"
        class="tab-item"
        :class="{ 'tab-active': activeTab === tab.key }"
        @click="handleTabChange(tab.key)"
      >
        {{ tab.label }}
      </span>
    </div>

    <!-- 最近阅读（已登录时显示） -->
    <div v-if="userStore.isLoggedIn && activeTab !== 'followed'" class="recent-reads-bar">
      <span class="rr-title">最近阅读</span>
      <div v-if="recentReads.length > 0" class="rr-list">
        <span
          v-for="r in recentReads" :key="r.id"
          class="rr-item"
          @click="router.push(`/article/${r.id}`)"
        >{{ r.title }}</span>
      </div>
      <span v-else class="rr-empty">暂无记录</span>
    </div>

    <!-- 加载骨架屏（首次加载时显示） -->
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

    <!-- 掘金风格文章卡片（图右文左，border-bottom 分隔，无限滚动追加） -->
    <div v-else-if="articles.length > 0" class="article-list">
      <div
        v-for="article in articles"
        :key="article.id"
        class="article-card"
        @click="goArticle(article.id)"
      >
        <div class="card-inner">
          <!-- 左侧文字信息 -->
          <div class="card-body">
            <h3 class="card-title">
              <span v-if="article.isTop === 1" class="top-tag">置顶</span>
              {{ article.title }}
            </h3>
            <p class="card-summary">{{ truncateSummary(article.summary, 120) }}</p>

            <!-- 底部统计行：作者 + 时间 + 阅读 + 评论 + 点赞 + 分类标签 -->
            <div class="card-footer">
              <div class="footer-left">
                <el-avatar :size="20" :src="article.authorAvatar" class="footer-avatar"
                  @click="goProfile($event, article.authorId)">
                  {{ article.authorName?.charAt(0) }}
                </el-avatar>
                <span class="footer-author" @click="goProfile($event, article.authorId)">{{ article.authorName }}</span>
                <span class="footer-divider">·</span>
                <span class="footer-time">{{ formatDate(article.publishTime) }}</span>
              </div>
              <div class="footer-right">
                <span class="footer-stat">
                  <el-icon><View /></el-icon> {{ formatCount(article.views) }}
                </span>
                <span class="footer-stat">
                  <el-icon><ChatDotSquare /></el-icon> {{ article.commentCount || 0 }}
                </span>
                <span class="footer-stat">
                  <el-icon><Star /></el-icon> {{ formatCount(article.likes) }}
                </span>
                <!-- 内容标签 -->
                <el-tag
                  v-for="(tn, ti) in article.tags"
                  :key="article.tagIds?.[ti] || ti"
                  size="small"
                  class="card-tag content-tag"
                  @click="article.tagIds?.[ti] && goTagStop($event, article.tagIds[ti])"
                >{{ tn }}</el-tag>
                <el-tag
                  v-if="article.categoryName"
                  class="card-tag"
                  size="small"
                  type="info"
                  @click="goCategoryStop($event, article.categoryId)"
                >
                  {{ article.categoryName }}
                </el-tag>
              </div>
            </div>
          </div>

          <!-- 右侧封面图（仅存在时显示） -->
          <div v-if="article.cover" class="card-cover">
            <img :src="article.cover" :alt="article.title" class="cover-img" loading="lazy" />
          </div>
        </div>
      </div>

      <!-- 底部哨兵 + 加载状态 -->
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
      <el-empty description="暂无文章，敬请期待..." />
    </div>
  </div>
</template>

<style scoped>
/* ========== 页面整体 ========== */
.home-page {
  background: var(--bg-card);
  border-radius: 8px;
  box-shadow: 0 1px 2px rgba(0,0,0,0.04);
  overflow: hidden;
}

/* ---- Tab 切换栏 ---- */
.tab-bar {
  display: flex;
  gap: 0;
  padding: 0 20px;
  border-bottom: 1px solid var(--border-light);
  background: var(--bg-card);
}

.tab-item {
  position: relative;
  padding: 14px 20px;
  font-size: 15px;
  color: var(--text-regular);
  cursor: pointer;
  transition: color 0.2s;
  user-select: none;
}

.tab-item:hover {
  color: #1e80ff;
}

.tab-active {
  color: #1e80ff;
  font-weight: 600;
}

.tab-active::after {
  content: '';
  position: absolute;
  bottom: -1px;
  left: 50%;
  transform: translateX(-50%);
  width: 28px;
  height: 3px;
  background: #1e80ff;
  border-radius: 2px;
}

/* ---- 最近阅读 ---- */
.recent-reads-bar {
  display: flex; align-items: center; gap: 12px;
  padding: 10px 20px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border-light);
}
.rr-title { font-size: 12px; color: var(--text-placeholder); flex-shrink: 0; }
.rr-list { display: flex; gap: 8px; overflow-x: auto; }
.rr-item {
  font-size: 13px; color: var(--text-secondary); cursor: pointer;
  white-space: nowrap; padding: 2px 8px;
  background: var(--bg-secondary); border-radius: 4px;
  transition: color 0.15s;
}
.rr-item:hover { color: #1e80ff; }
.rr-empty { font-size: 12px; color: var(--text-placeholder); }

/* ---- 加载骨架屏 ---- */
.loading-area { padding: 16px 20px; }

.card-skeleton { margin-bottom: 16px; }

.skeleton-card { padding: 12px 0; }

/* ---- 文章卡片列表（border-bottom 分隔，掘金风格） ---- */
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

/* 卡片内部：图右文左 */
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
  margin: 0 0 10px;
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

.footer-avatar { flex-shrink: 0; cursor: pointer; transition: box-shadow 0.2s; }
.footer-avatar:hover { box-shadow: 0 0 0 2px #1e80ff; }

.footer-author {
  font-size: 12px;
  color: var(--text-regular);
  max-width: 80px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
  transition: color 0.2s;
}
.footer-author:hover { color: #1e80ff; }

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

/* 卡片内分类标签 */
.card-tag {
  cursor: pointer;
  font-size: 11px;
  height: 22px;
  line-height: 22px;
  padding: 0 8px;
  border-radius: 4px;
  transition: all 0.2s;
  flex-shrink: 0;
  background: var(--bg-secondary);
  border-color: var(--border-light);
  color: var(--text-regular);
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
