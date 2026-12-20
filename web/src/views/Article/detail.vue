<script setup>
/**
 * 文章详情页 — 三栏文档式布局
 * - 左侧 260px：文章目录（sticky + 滚动高亮）
 * - 中间 max-760px：标题/摘要卡片/正文/评论/推荐
 * - 右侧 280px：热门文章
 * 响应式：<1280px 隐藏右侧 | <1024px 目录折叠 | <768px 移动端
 */
import { ref, computed, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  View, Star, StarFilled, ChatDotRound, Clock
} from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import {
  getArticleDetail, getComments, postComment, likeArticle, favoriteArticle,
  checkFollow, toggleFollow, getArticles, getArticleSeries, getSeriesNav,
  getUserProfile
} from '@/api/public'
import CommentItem from './CommentItem.vue'
import ReportDialog from '@/components/ReportDialog.vue'
import AiReader from '@/components/AiReader.vue'
import { explainCode } from '@/api/public'
import request from '@/api/request'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

// ========== 状态 ==========
const article = ref(null)
const loading = ref(true)
const notFound = ref(false)

const reportVisible = ref(false)
const reportTargetType = ref('ARTICLE')
const reportTargetId = ref(null)

const comments = ref([])
const commentLoading = ref(false)
const commentContent = ref('')
const submitting = ref(false)

const relatedArticles = ref([])
const aiRecommendArticles = ref([])

const likeLoading = ref(false)
const favoriteLoading = ref(false)
const following = ref(false)
const followLoading = ref(false)

const seriesNav = ref(null)

/** 作者主页数据（左侧卡片） */
const authorProfile = ref(null)

/** 目录列表 */
const tocList = ref([])
const activeTocId = ref('')
/** 移动端目录抽屉 */
const tocDrawerVisible = ref(false)

/** AI 代码解释 */
const aiExplainVisible = ref(false)
const aiExplainLoading = ref(false)
const aiExplainText = ref('')
const aiExplainCode = ref('')

// ========== 计算属性 ==========
const readTime = computed(() => {
  if (!article.value?.content) return 1
  const text = article.value.content.replace(/<[^>]*>/g, '')
  return Math.max(1, Math.round(text.length / 400))
})

/** 文章纯文本（AI 阅读助手用） */
const articlePlainText = computed(() => {
  if (!article.value?.content) return ''
  return article.value.content.replace(/<[^>]*>/g, '').replace(/&nbsp;/g, ' ').replace(/\s+/g, ' ').trim()
})

// ========== 目录提取 ==========
function extractToc(html) {
  if (!html) return { headings: [], html: '' }
  const headings = []
  let index = 0
  const result = html.replace(
    /<h([2-3])([^>]*)>([\s\S]*?)<\/h\1>/gi,
    (match, level, attrs, text) => {
      const plainText = text.replace(/<[^>]*>/g, '').trim()
      const id = `toc-${index++}`
      headings.push({ id, level: parseInt(level), text: plainText })
      return `<h${level}${attrs} id="${id}">${text}</h${level}>`
    },
  )
  return { headings, html: result }
}

// ========== 数据加载 ==========
async function loadArticle() {
  loading.value = true
  try {
    const id = route.params.id
    const res = await getArticleDetail(id)
    if (res.data) {
      article.value = res.data
      // 后端对游客返回 null，统一归一化为 false，避免模板和后续逻辑依赖隐式假值
      article.value.liked = res.data.liked === true
      article.value.favorited = res.data.favorited === true
      updatePageMeta(res.data)  // SEO动态设置title/meta/OG
      if (res.data.content) {
        const { headings, html } = extractToc(res.data.content)
        tocList.value = headings
        article.value.content = html
      }
      loadRelatedArticles(res.data.categoryId)
      loadSeriesNav(res.data.id)
      loadAuthorProfile(res.data.authorId)
      if (userStore.isLoggedIn && res.data.authorId) {
        checkFollow(res.data.authorId).then(r => {
          if (r.data !== undefined) following.value = r.data
        }).catch(() => {})
      }
    } else {
      notFound.value = true
    }
  } catch {
    notFound.value = true
  } finally {
    loading.value = false
    nextTick(() => {
      setupCodeCopyButtons()
      setupTocObserver()
    })
  }
}

/**
 * SEO: 动态设置页面 title / meta description / Open Graph 标签
 * 用于社交媒体分享卡片和搜索引擎收录
 */
function updatePageMeta(data) {
  const title = data.title || '文章详情'
  document.title = title + ' - 源点'

  // meta description
  let desc = document.querySelector('meta[name="description"]')
  if (!desc) {
    desc = document.createElement('meta')
    desc.setAttribute('name', 'description')
    document.head.appendChild(desc)
  }
  desc.setAttribute('content', (data.summary || '').substring(0, 200))

  // Open Graph
  setMetaProperty('og:title', title)
  setMetaProperty('og:description', (data.summary || '').substring(0, 200))
  if (data.cover) setMetaProperty('og:image', data.cover)
  setMetaProperty('og:url', window.location.href)
  setMetaProperty('og:type', 'article')
}

function setMetaProperty(property, content) {
  if (!content) return
  let el = document.querySelector(`meta[property="${property}"]`)
  if (!el) {
    el = document.createElement('meta')
    el.setAttribute('property', property)
    document.head.appendChild(el)
  }
  el.setAttribute('content', content)
}

async function loadSeriesNav(articleId) {
  try {
    const res = await getArticleSeries(articleId)
    if (res.data && res.data.id) {
      const navRes = await getSeriesNav(res.data.id, articleId)
      if (navRes.data) seriesNav.value = navRes.data
    }
  } catch { /* */ }
}

function goSeriesArticle(articleId) {
  if (articleId) router.push(`/article/${articleId}`)
}

async function loadAuthorProfile(authorId) {
  if (!authorId) return
  try {
    const res = await getUserProfile(authorId)
    if (res.data) authorProfile.value = res.data
  } catch { /* */ }
}

async function loadRelatedArticles() {
  if (!article.value?.id) return
  try {
    const res = await request({ url: `/public/articles/${article.value.id}/similar`, method: 'get' })
    if (res.data && res.data.length > 0) {
      aiRecommendArticles.value = res.data.slice(0, 3)
    }
  } catch (e) { console.error('AI recommend failed:', e) }
}

async function loadComments() {
  if (!article.value) return
  commentLoading.value = true
  try {
    const res = await getComments(article.value.id)
    if (res.data) comments.value = res.data
  } catch { /* */ } finally {
    commentLoading.value = false
  }
}

// ========== 交互 ==========
async function handleSubmitComment() {
  const content = commentContent.value.trim()
  if (!content) { ElMessage.warning('请输入评论内容'); return }
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录后再发表评论')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  submitting.value = true
  try {
    await postComment({ articleId: article.value.id, content })
    ElMessage.success('评论发表成功')
    commentContent.value = ''
    loadComments()
  } catch { /* */ } finally { submitting.value = false }
}

async function handleLike() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  likeLoading.value = true
  try {
    await likeArticle(article.value.id)
    article.value.liked = !article.value.liked
    article.value.likes = (article.value.likes || 0) + (article.value.liked ? 1 : -1)
    ElMessage.success(article.value.liked ? '点赞成功' : '已取消点赞')
  } catch { /* */ } finally { likeLoading.value = false }
}

async function handleFavorite() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  favoriteLoading.value = true
  try {
    const res = await favoriteArticle(article.value.id)
    const newState = res.data
    article.value.favorited = newState
    article.value.favorites = (article.value.favorites || 0) + (newState ? 1 : -1)
    ElMessage.success(newState ? '收藏成功' : '已取消收藏')
  } catch { /* */ } finally { favoriteLoading.value = false }
}

async function handleFollow() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (!article.value?.authorId) return
  followLoading.value = true
  try {
    const res = await toggleFollow(article.value.authorId)
    following.value = res.data
    ElMessage.success(res.data ? '已关注作者' : '已取消关注')
  } catch { /* */ } finally { followLoading.value = false }
}

function scrollToComments() {
  const el = document.getElementById('comments')
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function scrollToToc(id) {
  activeTocId.value = id
  const el = document.getElementById(id)
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
  tocDrawerVisible.value = false
}

function scrollToTop() {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function goProfile(userId) {
  if (userId) router.push(`/profile/${userId}`)
}

function goArticle(id) { router.push(`/article/${id}`) }

function formatCount(num) {
  if (!num) return '0'
  if (num >= 1000) return (num / 1000).toFixed(1) + 'k'
  return String(num)
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  return dateStr.replace('T', ' ').substring(0, 10)
}

// ========== 目录高亮（IntersectionObserver） ==========
let tocObserver = null
function setupTocObserver() {
  if (tocObserver) tocObserver.disconnect()
  if (tocList.value.length === 0) return
  tocObserver = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (entry.isIntersecting) {
          activeTocId.value = entry.target.id
          break
        }
      }
    },
    { rootMargin: '-80px 0px -60% 0px', threshold: 0 }
  )
  nextTick(() => {
    tocList.value.forEach(h => {
      const el = document.getElementById(h.id)
      if (el) tocObserver.observe(el)
    })
  })
}

// ========== 代码复制按钮 ==========
function setupCodeCopyButtons() {
  nextTick(() => {
    document.querySelectorAll('.article-content pre').forEach(pre => {
      // 已添加过按钮则跳过
      if (pre.querySelector('.code-copy-btn') && pre.querySelector('.code-ai-btn')) return
      const wrapper = document.createElement('div')
      wrapper.className = 'code-block-wrapper'
      pre.parentNode.insertBefore(wrapper, pre)
      wrapper.appendChild(pre)
      const btn = document.createElement('button')
      btn.className = 'code-copy-btn'
      btn.textContent = '复制'
      btn.onclick = async () => {
        const code = pre.textContent || ''
        try {
          await navigator.clipboard.writeText(code)
          btn.textContent = '已复制'
          setTimeout(() => { btn.textContent = '复制' }, 2000)
        } catch {
          ElMessage.error('复制失败')
        }
      }
      wrapper.appendChild(btn)
      // AI 解释按钮
      const aiBtn = document.createElement('button')
      aiBtn.className = 'code-copy-btn code-ai-btn'
      aiBtn.textContent = 'AI 解释'
      aiBtn.style.right = '60px'
      aiBtn.onclick = async () => {
        const code = pre.textContent || ''
        if (!code.trim()) return
        aiExplainCode.value = code
        aiExplainVisible.value = true
        aiExplainLoading.value = true
        aiExplainText.value = ''
        try {
          const res = await explainCode(code.substring(0, 2000))
          if (res.data?.result) {
            aiExplainText.value = res.data.result
          } else if (res.data) {
            aiExplainText.value = res.data
          }
        } catch {
          aiExplainText.value = 'AI 解释失败，请稍后重试'
        } finally {
          aiExplainLoading.value = false
        }
      }
      wrapper.appendChild(aiBtn)
    })
  })
}

// ========== 生命周期 ==========
onMounted(async () => {
  await loadArticle()
  if (article.value) {
    loadComments()
    nextTick(() => {
      if (route.hash === '#comments') {
        const el = document.getElementById('comments')
        if (el) el.scrollIntoView({ behavior: 'smooth' })
      }
    })
  }
})

onBeforeUnmount(() => {
  if (tocObserver) tocObserver.disconnect()
  // SEO: 离开文章页恢复默认标题，清除文章专属 OG 标签
  document.title = '源点 - 知识源头'
  document.querySelectorAll('meta[property^="og:"]').forEach(el => el.remove())
})

watch(() => route.params.id, async () => {
  article.value = null
  notFound.value = false
  comments.value = []
  tocList.value = []
  relatedArticles.value = []
  aiRecommendArticles.value = []
  seriesNav.value = null
  activeTocId.value = ''
  if (tocObserver) tocObserver.disconnect()
  await loadArticle()
  if (article.value) loadComments()
})
</script>

<template>
  <div class="article-detail-page">
    <!-- 加载 / 404 -->
    <div v-if="loading" style="max-width:760px;margin:40px auto;padding:0 20px">
      <el-skeleton :rows="10" animated />
    </div>
    <div v-else-if="notFound" style="text-align:center;padding:80px 0">
      <el-empty description="文章不存在或已被删除">
        <el-button type="primary" @click="router.push('/')">返回首页</el-button>
      </el-empty>
    </div>

    <!-- 正文布局 -->
    <template v-else>
      <!-- 顶部工具栏（汉堡菜单 — 移动端目录） -->
      <div class="top-toolbar">
        <button class="hamburger-btn" @click="tocDrawerVisible = true" title="目录">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="18" x2="21" y2="18"/>
          </svg>
        </button>
        <span class="back-link" @click="router.push('/')">← 首页</span>
      </div>

      <!-- 三栏布局 -->
      <div class="detail-layout">
        <!-- 左栏：作者卡片 + 目录（桌面端 sticky，移动端 drawer） -->
        <aside class="toc-sidebar" v-if="article.authorId && (authorProfile || tocList.length > 1)">
          <!-- 作者卡片 -->
          <div class="author-profile-card" v-if="authorProfile">
            <div class="apc-header" @click="goProfile(article.authorId)">
              <el-avatar :size="52" :src="article.authorAvatar" class="apc-avatar">
                {{ article.authorName?.charAt(0) }}
              </el-avatar>
              <div class="apc-info">
                <p class="apc-name">{{ article.authorName }}</p>
                <p class="apc-bio">{{ authorProfile.remark || '暂无简介' }}</p>
              </div>
            </div>
            <div class="apc-stats">
              <div class="apc-stat-item" @click="goProfile(article.authorId)">
                <span class="apc-stat-num">{{ formatCount(authorProfile.articleCount) }}</span>
                <span class="apc-stat-label">文章</span>
              </div>
              <div class="apc-stat-item">
                <span class="apc-stat-num">{{ formatCount(authorProfile.followerCount) }}</span>
                <span class="apc-stat-label">粉丝</span>
              </div>
              <div class="apc-stat-item">
                <span class="apc-stat-num">{{ formatCount(authorProfile.followingCount) }}</span>
                <span class="apc-stat-label">关注</span>
              </div>
            </div>
            <div class="apc-actions">
              <el-button :type="following ? 'default' : 'primary'" size="small" round
                :loading="followLoading" style="flex:1" @click="handleFollow">
                {{ following ? '已关注' : '+ 关注' }}
              </el-button>
              <el-button size="small" round style="flex:1" @click="goProfile(article.authorId)">主页</el-button>
            </div>
          </div>

          <!-- 目录 -->
          <div class="toc-card" v-if="tocList.length > 1">
            <h4 class="toc-title">目录</h4>
            <ul class="toc-list">
              <li
                v-for="item in tocList"
                :key="item.id"
                class="toc-item"
                :class="{
                  'toc-h2': item.level === 2,
                  'toc-h3': item.level === 3,
                  'toc-active': activeTocId === item.id,
                }"
                @click="scrollToToc(item.id)"
              >{{ item.text }}</li>
            </ul>
          </div>
        </aside>

        <!-- 中栏：正文 -->
        <main class="content-main">
          <!-- 系列导航 -->
          <nav class="series-nav" v-if="seriesNav" aria-label="系列导航">
            <div class="sn-top">
              <div class="sn-info">
                <svg class="sn-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
                  <path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/>
                  <path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/>
                  <line x1="8" y1="7" x2="16" y2="7"/>
                  <line x1="8" y1="11" x2="13" y2="11"/>
                </svg>
                <div>
                  <p class="sn-series-name">{{ seriesNav.seriesTitle }}</p>
                  <p class="sn-position">第 {{ seriesNav.currentIndex }} 篇 / 共 {{ seriesNav.totalCount }} 篇</p>
                </div>
              </div>
              <div class="sn-progress-bar">
                <span class="sn-progress-dot" v-for="i in seriesNav.totalCount" :key="i"
                  :class="{ filled: i <= seriesNav.currentIndex, current: i === seriesNav.currentIndex }"></span>
              </div>
            </div>
            <div class="sn-links">
              <div class="sn-link sn-link-prev" :class="{ disabled: !seriesNav.prev }"
                @click="seriesNav.prev && goSeriesArticle(seriesNav.prev.id)">
                <span class="sn-link-arrow">‹</span>
                <span class="sn-link-text">
                  <small>上一篇</small>
                  {{ seriesNav.prev?.title || '已是第一篇' }}
                </span>
              </div>
              <div class="sn-link sn-link-next" :class="{ disabled: !seriesNav.next }"
                @click="seriesNav.next && goSeriesArticle(seriesNav.next.id)">
                <span class="sn-link-text">
                  <small>下一篇</small>
                  {{ seriesNav.next?.title || '已是最后一篇' }}
                </span>
                <span class="sn-link-arrow">›</span>
              </div>
            </div>
          </nav>

          <!-- 标题 -->
          <h1 class="article-title">{{ article.title }}</h1>

          <!-- 作者名片 -->
          <div class="author-card">
            <el-avatar :size="44" :src="article.authorAvatar" class="ac-avatar"
              style="cursor:pointer" @click="goProfile(article.authorId)">
              {{ article.authorName?.charAt(0) }}
            </el-avatar>
            <div class="ac-info">
              <span class="ac-name" @click="goProfile(article.authorId)">{{ article.authorName }}</span>
              <div class="ac-meta">
                <span>{{ formatDate(article.publishTime) }}</span>
                <span class="meta-dot">·</span>
                <span><el-icon><View /></el-icon> {{ formatCount(article.views) }} 阅读</span>
                <span class="meta-dot">·</span>
                <span><el-icon><Clock /></el-icon> {{ readTime }} 分钟</span>
              </div>
            </div>
            <div class="ac-actions">
              <el-button v-if="userStore.isLoggedIn" :type="following ? 'default' : 'primary'"
                :plain="!following" round size="small" :loading="followLoading" @click="handleFollow">
                {{ following ? '已关注' : '关注' }}
              </el-button>
              <el-tag v-if="article.categoryName" size="small" effect="plain" round
                style="cursor:pointer" @click="router.push(`/category/${article.categoryId}`)">
                {{ article.categoryName }}
              </el-tag>
            </div>
          </div>

          <!-- 封面 -->
          <div class="cover-banner" v-if="article.cover">
            <img :src="article.cover" :alt="article.title" />
          </div>

          <!-- 摘要卡片 -->
          <div class="summary-card" v-if="article.summary">
            <p class="sc-title">📌 摘要</p>
            <p class="sc-text">{{ article.summary }}</p>
          </div>

          <!-- 正文 -->
          <div class="article-content" v-html="article.content"></div>

          <!-- 底部分隔 + 操作 -->
          <div class="article-footer-actions">
            <button class="afa-btn" :class="{ active: article.liked }" :disabled="likeLoading" @click="handleLike">
              <el-icon :size="18"><StarFilled /></el-icon>
              <span>{{ formatCount(article.likes) }} 赞</span>
            </button>
            <button class="afa-btn" @click="scrollToComments">
              <el-icon :size="18"><ChatDotRound /></el-icon>
              <span>{{ comments.length }} 评论</span>
            </button>
            <button class="afa-btn" :class="{ active: article.favorited }" :disabled="favoriteLoading" @click="handleFavorite">
              <el-icon :size="18"><Star /></el-icon>
              <span>{{ article.favorited ? '已收藏' : '收藏' }}</span>
            </button>
            <button class="afa-btn afa-report" @click="reportTargetId = article.id; reportTargetType = 'ARTICLE'; reportVisible = true">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"></path>
                <line x1="4" y1="22" x2="4" y2="15"></line>
              </svg>
              <span>举报</span>
            </button>
            <button class="afa-btn" @click="scrollToTop">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <polyline points="18 15 12 9 6 15"></polyline>
              </svg>
            </button>
          </div>

          <!-- 底部标签 -->
          <div class="article-tags" v-if="(article.tags && article.tags.length) || article.categoryName">
            <el-tag v-for="(tn, ti) in article.tags" :key="article.tagIds?.[ti] || ti"
              effect="plain" round class="tag-chip content-tag"
              @click="article.tagIds?.[ti] && router.push(`/tag/${article.tagIds[ti]}`)">{{ tn }}</el-tag>
            <el-tag v-if="article.categoryName" effect="plain" round class="tag-chip category-tag"
              @click="router.push(`/category/${article.categoryId}`)">{{ article.categoryName }}</el-tag>
          </div>

          <!-- 评论区 -->
          <div id="comments" class="comment-section">
            <h3 class="section-title">评论 <span class="title-count">{{ comments.length }}</span></h3>
            <div class="comment-input-box">
              <el-input v-model="commentContent" type="textarea" :rows="4"
                placeholder="写下你的评论..." maxlength="500" show-word-limit />
              <el-button type="primary" :loading="submitting"
                style="margin-top:10px" @click="handleSubmitComment">发表评论</el-button>
            </div>
            <div v-if="commentLoading" class="comment-loading"><el-skeleton :rows="3" animated /></div>
            <div v-else-if="comments.length === 0" class="comment-empty"><p>暂无评论，快来抢沙发吧 ~</p></div>
            <div v-else class="comment-list">
              <CommentItem v-for="item in comments" :key="item.id" :comment="item" :depth="0" @comment-submitted="loadComments" />
            </div>
          </div>

          <!-- 🤖 AI 为你推荐 -->
          <div class="ai-recommend-section" v-if="aiRecommendArticles.length > 0">
            <h3 class="section-title ai-rec-title">🤖 为你推荐</h3>
            <div class="ai-rec-list">
              <div v-for="item in aiRecommendArticles" :key="item.id" class="ai-rec-card" @click="goArticle(item.id)">
                <div class="ai-rec-body">
                  <p class="ai-rec-title">{{ item.title }}</p>
                  <p class="ai-rec-summary">{{ item.summary }}</p>
                  <div class="ai-rec-meta">
                    <span>{{ item.authorName }}</span>
                    <span class="meta-dot">·</span>
                    <span><el-icon><View /></el-icon> {{ formatCount(item.views) }}</span>
                  </div>
                </div>
                <div class="ai-rec-cover" v-if="item.cover">
                  <img :src="item.cover" :alt="item.title" loading="lazy" />
                </div>
              </div>
            </div>
          </div>

        </main>

      </div>
    </template>
  </div>

  <!-- 移动端目录抽屉 -->
  <el-drawer v-model="tocDrawerVisible" direction="ltr" size="280px" title="目录" :z-index="2000">
    <ul class="drawer-toc-list" v-if="tocList.length > 0">
      <li v-for="item in tocList" :key="item.id" class="toc-item"
        :class="{ 'toc-h2': item.level===2, 'toc-h3': item.level===3, 'toc-active': activeTocId===item.id }"
        @click="scrollToToc(item.id)">{{ item.text }}</li>
    </ul>
    <el-empty v-else description="暂无目录" />
  </el-drawer>

  <!-- 举报弹窗 -->
  <ReportDialog v-model:visible="reportVisible" :target-type="reportTargetType" :target-id="reportTargetId || 0" />

  <!-- AI 阅读助手（浮动面板） -->
  <AiReader :article-text="articlePlainText" />

  <!-- AI 代码解释弹窗 -->
  <el-dialog v-model="aiExplainVisible" title="AI 代码解释" width="600px" :close-on-click-modal="false">
    <div v-if="aiExplainLoading" style="text-align:center;padding:40px">
      <el-icon class="is-loading" :size="28"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="none" stroke="currentColor" stroke-width="3" stroke-dasharray="31.4 31.4"/></svg></el-icon>
      <p style="color:var(--text-secondary);margin-top:12px">AI 正在分析代码...</p>
    </div>
    <div v-else class="ai-explain-result" v-html="aiExplainText.replace(/\n/g, '<br>')"></div>
  </el-dialog>
</template>

<style scoped>
/* ========== 顶部工具栏 ========== */
.top-toolbar {
  display:flex; align-items:center; gap:12px;
  max-width:1200px; margin:0 auto; padding:10px 24px;
}
.hamburger-btn {
  display:none; background:none; border:none; cursor:pointer;
  color:var(--text-secondary); padding:4px; border-radius:6px
}
.hamburger-btn:hover { background:var(--bg-hover); color:var(--text-primary) }
.back-link { font-size:14px; color:var(--text-secondary); cursor:pointer }
.back-link:hover { color:#1e80ff }

/* ========== 双栏布局（左目录 + 中正文，热门文章由 Layout 右侧栏提供） ========== */
.detail-layout {
  display:flex; gap:40px; align-items:flex-start;
  padding:0 0 60px;
}

/* ========== 左栏：作者卡片 + 目录 ========== */
.toc-sidebar { width:240px; flex-shrink:0; position:sticky; top:80px }

/* 作者卡片 */
.author-profile-card {
  background:var(--bg-card); border-radius:12px; padding:20px;
  box-shadow:0 1px 3px rgba(0,0,0,0.04); margin-bottom:16px
}
.apc-header { display:flex; align-items:center; gap:12px; cursor:pointer; margin-bottom:16px }
.apc-avatar { flex-shrink:0 }
.apc-info { flex:1; min-width:0 }
.apc-name { font-size:15px; font-weight:700; color:var(--text-primary); margin:0 0 4px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap }
.apc-bio { font-size:12px; color:var(--text-secondary); margin:0; overflow:hidden; text-overflow:ellipsis; white-space:nowrap }
.apc-stats { display:flex; justify-content:space-around; padding:12px 0; border-top:1px solid var(--border-card); margin-bottom:12px }
.apc-stat-item { text-align:center; cursor:pointer; transition:color 0.2s }
.apc-stat-item:hover .apc-stat-num { color:#1e80ff }
.apc-stat-num { display:block; font-size:18px; font-weight:700; color:var(--text-primary); line-height:1.3 }
.apc-stat-label { font-size:11px; color:var(--text-secondary) }
.apc-actions { display:flex; gap:8px }

.toc-card { padding:12px 0 }
.toc-title { font-size:15px; font-weight:700; color:var(--text-primary); margin:0 0 12px }
.toc-list { list-style:none; padding:0; margin:0 }
.toc-item {
  font-size:13px; line-height:1.6; color:var(--text-secondary); padding:5px 0 5px 12px;
  cursor:pointer; border-left:2px solid transparent; transition:all 0.2s
}
.toc-item:hover { color:var(--text-primary) }
.toc-h2 { font-weight:600; font-size:14px }
.toc-h3 { padding-left:28px }
.toc-active { color:#1e80ff !important; border-left-color:#1e80ff; font-weight:600 }
.toc-active.toc-h3 { color:#1e80ff !important; border-left-color:#1e80ff }

/* ========== 中栏：正文 ========== */
.content-main {
  flex:1; min-width:0;
  background:var(--bg-card); border-radius:12px;
  box-shadow:0 1px 3px rgba(0,0,0,0.04);
  padding:48px 64px;
}

/* 系列导航 */
.series-nav {
  background:linear-gradient(135deg, #f8faff 0%, #f0f5ff 100%);
  border:1px solid rgba(30,128,255,0.12);
  border-radius:14px; padding:20px 22px 14px; margin-bottom:28px
}
[data-theme="dark"] .series-nav {
  background:linear-gradient(135deg, rgba(30,128,255,0.06) 0%, rgba(30,128,255,0.02) 100%);
  border-color:rgba(30,128,255,0.15)
}
.sn-top {
  display:flex; align-items:center; justify-content:space-between;
  gap:16px; margin-bottom:16px; flex-wrap:wrap
}
.sn-info { display:flex; align-items:center; gap:12px }
.sn-icon {
  width:38px; height:38px; flex-shrink:0;
  color:#1e80ff; background:rgba(30,128,255,0.1);
  border-radius:10px; padding:8px
}
.sn-series-name { font-size:15px; font-weight:700; color:var(--text-primary); margin:0 0 2px }
.sn-position { font-size:12px; color:var(--text-secondary); margin:0 }
/* 进度圆点 */
.sn-progress-bar { display:flex; gap:6px; align-items:center }
.sn-progress-dot {
  width:8px; height:8px; border-radius:50%;
  background:rgba(30,128,255,0.15); transition:all 0.3s
}
.sn-progress-dot.filled { background:#1e80ff }
.sn-progress-dot.current {
  background:#1e80ff; box-shadow:0 0 0 4px rgba(30,128,255,0.2);
  width:10px; height:10px
}
/* 上/下篇链接 */
.sn-links { display:flex; gap:12px }
.sn-link {
  flex:1; display:flex; align-items:center; gap:8px;
  padding:12px 16px; border-radius:10px;
  background:var(--bg-card); border:1px solid var(--border-light);
  cursor:pointer; transition:all 0.2s; min-width:0
}
.sn-link:hover { border-color:#1e80ff; box-shadow:0 2px 8px rgba(30,128,255,0.1) }
.sn-link.disabled { opacity:0.4; cursor:not-allowed }
.sn-link.disabled:hover { border-color:var(--border-light); box-shadow:none }
.sn-link-prev { text-align:left }
.sn-link-next { text-align:right; justify-content:flex-end }
.sn-link-arrow { font-size:22px; color:#1e80ff; line-height:1; flex-shrink:0; font-weight:300 }
.sn-link-text { overflow:hidden; min-width:0 }
.sn-link-text small { display:block; font-size:11px; color:var(--text-secondary); margin-bottom:2px }
.sn-link-text { font-size:14px; font-weight:500; color:var(--text-primary); white-space:nowrap; overflow:hidden; text-overflow:ellipsis }
.sn-link-prev .sn-link-arrow { margin-right:4px }
.sn-link-next .sn-link-arrow { margin-left:4px }

/* 标题 */
.article-title {
  font-size:34px; font-weight:800; color:var(--text-primary);
  line-height:1.35; margin:0 0 24px; letter-spacing:-0.5px
}

/* 作者名片 */
.author-card {
  display:flex; align-items:center; gap:14px;
  padding-bottom:20px; margin-bottom:24px;
  border-bottom:1px solid var(--border-card)
}
.ac-info { flex:1 }
.ac-name { font-size:16px; font-weight:600; color:var(--text-primary); cursor:pointer }
.ac-meta { display:flex; align-items:center; gap:6px; font-size:13px; color:var(--text-secondary); margin-top:3px }
.ac-meta .el-icon { vertical-align:middle }
.ac-actions { display:flex; align-items:center; gap:8px; flex-shrink:0 }
.meta-dot { margin:0 2px }

/* 封面 */
.cover-banner { border-radius:12px; overflow:hidden; margin-bottom:24px }
.cover-banner img { width:100%; display:block; max-height:480px; object-fit:cover }

/* 摘要卡片 */
.summary-card {
  background:var(--bg-secondary); border-left:4px solid #1e80ff;
  border-radius:0 10px 10px 0; padding:18px 22px; margin-bottom:28px
}
.sc-title { font-size:14px; font-weight:600; color:var(--text-secondary); margin:0 0 8px }
.sc-text { font-size:15px; color:var(--text-primary); line-height:1.7; margin:0 }

/* ========== 正文排版 ========== */
.article-content {
  font-size:16px; line-height:1.6; color:var(--text-primary);
  margin-bottom:8px; word-break:break-word;
}
.article-content :deep(p) { margin:0 0 0.75em }
.article-content :deep(h2) {
  font-size:28px; font-weight:700; margin:1.5em 0 0.5em;
  padding-bottom:8px; border-bottom:1px solid var(--border-light);
  color:var(--text-primary); scroll-margin-top:80px
}
.article-content :deep(h3) {
  font-size:22px; font-weight:700; margin:1.2em 0 0.4em;
  color:var(--text-primary); scroll-margin-top:80px
}
.article-content :deep(img) { max-width:100%; border-radius:12px; margin:16px 0 }
.article-content :deep(blockquote) {
  border-left:4px solid #1e80ff; background:var(--bg-secondary);
  padding:14px 20px; margin:16px 0; border-radius:0 8px 8px 0; font-size:15px
}
.article-content :deep(code) {
  background:rgba(128,128,128,0.1); padding:2px 6px; border-radius:4px;
  font-size:0.9em; font-family:'JetBrains Mono','Fira Code',Consolas,monospace
}
.article-content :deep(pre) {
  background:var(--bg-secondary); padding:20px; border-radius:10px;
  overflow-x:auto; white-space:pre; font-size:14px; line-height:1.6;
  margin:16px 0
}

/* 代码块暗色模式 */
[data-theme="dark"] .article-content :deep(pre) { background:#1e1e1e; color:#d4d4d4 }
[data-theme="dark"] .article-content :deep(code) { background:rgba(255,255,255,0.08) }

/* 代码复制按钮 */
:deep(.code-block-wrapper) { position:relative }
:deep(.code-copy-btn) {
  position:absolute; top:8px; right:8px;
  background:rgba(128,128,128,0.12); border:none; border-radius:6px;
  color:var(--text-secondary); font-size:12px; padding:4px 10px;
  cursor:pointer; opacity:0; transition:opacity 0.2s
}
:deep(.code-block-wrapper):hover .code-copy-btn { opacity:1 }
:deep(.code-copy-btn):hover { background:rgba(30,128,255,0.2); color:#1e80ff }
/* AI 解释按钮特殊样式 */
:deep(.code-ai-btn) { right:8px; top:38px; }
:deep(.code-ai-btn):hover { background:rgba(139,92,246,0.2); color:#8b5cf6 }

/* AI 解释结果 */
.ai-explain-result { line-height:1.8; font-size:14px; color:var(--text-primary); max-height:400px; overflow-y:auto; white-space:pre-wrap; padding:8px 0 }

/* 底部操作栏 */
.article-footer-actions {
  display:flex; align-items:center; gap:4px; flex-wrap:wrap;
  padding:20px 0; margin:20px 0 12px; border-top:1px solid var(--border-card)
}
.afa-btn {
  display:inline-flex; align-items:center; gap:4px;
  padding:8px 16px; border:none; background:transparent;
  color:var(--text-secondary); font-size:14px; cursor:pointer;
  border-radius:8px; transition:all 0.2s
}
.afa-btn:hover { background:var(--bg-hover); color:var(--text-primary) }
.afa-btn.active { color:#1e80ff }
.afa-btn:disabled { opacity:0.5; cursor:not-allowed }
.afa-report { margin-left:auto }

/* 标签 */
.article-tags { display:flex; flex-wrap:wrap; gap:8px; padding:12px 0; border-top:1px solid var(--border-card) }
.tag-chip { cursor:pointer; transition:all 0.2s; border-radius:16px; padding:4px 14px; font-size:13px }
.tag-chip:hover { opacity:0.8 }
.content-tag { background:rgba(30,128,255,0.08); border-color:rgba(30,128,255,0.2); color:#1e80ff }
.content-tag:hover { background:rgba(30,128,255,0.15) }
.category-tag { background:var(--bg-secondary); border-color:var(--border-light); color:var(--text-secondary) }

/* 评论区 */
.comment-section { margin-top:32px }
.section-title { font-size:18px; font-weight:700; color:var(--text-primary); margin:0 0 20px; display:flex; align-items:center; gap:8px }
.title-count { font-size:14px; font-weight:400; color:var(--text-secondary) }
.comment-input-box { margin-bottom:24px }
.comment-loading { padding:20px }
.comment-empty { text-align:center; padding:40px 0; color:var(--text-placeholder) }

/* AI 为你推荐 */
.ai-recommend-section { margin:40px 0 0 }
.ai-rec-title { font-size:17px; margin-bottom:16px }
.ai-rec-list { display:flex; flex-direction:column; gap:12px }
.ai-rec-card {
  display:flex; gap:16px; padding:14px 16px; border-radius:10px;
  background:var(--bg-card); border:1px solid var(--border-card);
  transition:all 0.2s; cursor:pointer
}
.ai-rec-card:hover { background:var(--bg-hover); border-color:rgba(30,128,255,0.15) }
.ai-rec-body { flex:1; min-width:0 }
.ai-rec-title { font-size:16px; font-weight:700; color:var(--text-primary); line-height:1.4; margin:0 0 6px }
.ai-rec-summary { font-size:14px; color:var(--text-secondary); line-height:1.5; margin:0 0 8px;
  display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical; overflow:hidden }
.ai-rec-meta { font-size:12px; color:var(--text-placeholder); display:flex; align-items:center; gap:4px }
.ai-rec-cover { width:120px; height:80px; border-radius:8px; overflow:hidden; flex-shrink:0; background:var(--bg-secondary) }
.ai-rec-cover img { width:100%; height:100%; object-fit:cover }
@media (max-width:768px) { .ai-rec-cover { width:80px; height:56px } }

/* 相关推荐 */
.related-section { margin-top:40px }
.related-list { display:flex; flex-direction:column; gap:12px }
.related-item {
  display:flex; gap:14px; padding:12px; border-radius:10px;
  cursor:pointer; transition:background 0.2s
}
.related-item:hover { background:var(--bg-hover) }
.related-cover { width:100px; height:64px; border-radius:8px; overflow:hidden; flex-shrink:0; background:var(--bg-secondary) }
.related-cover img { width:100%; height:100%; object-fit:cover }
.related-info { flex:1; min-width:0 }
.related-title { font-size:14px; font-weight:600; color:var(--text-primary); margin:0 0 6px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap }
.related-meta { font-size:12px; color:var(--text-secondary); display:flex; align-items:center; gap:4px }
.related-meta .el-icon { font-size:13px }

/* 移动端目录抽屉 */
:deep(.el-drawer__body) { padding:16px }
.drawer-toc-list { list-style:none; padding:0; margin:0 }
.drawer-toc-list .toc-item { padding:10px 12px; font-size:14px }

/* ========== 响应式 ========== */
@media (max-width:1024px) {
  .toc-sidebar { display:none }
  .hamburger-btn { display:block }
  .content-main { max-width:100%; padding:32px 32px }
}
@media (max-width:768px) {
  .detail-layout { padding:0 0 32px }
  .content-main { padding:24px 16px; border-radius:0 }
  .article-title { font-size:24px }
  .article-content { font-size:16px; max-width:100% }
  .article-content :deep(h2) { font-size:22px }
  .article-content :deep(h3) { font-size:18px }
  .author-card { flex-wrap:wrap }
  .ac-actions { width:100%; margin-top:8px }
  .toc-sidebar { display:none }
  .top-toolbar { padding:8px 16px }
  .hamburger-btn { display:block }
  .sn-top { flex-direction:column; align-items:flex-start; gap:10px }
  .sn-links { flex-direction:column }
  .series-nav { padding:16px 14px 12px }
}
</style>
