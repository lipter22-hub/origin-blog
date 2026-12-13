<script setup>
/**
 * 用户端通用布局组件 — 掘金风格三栏布局
 * 顶部导航栏 + 主体三栏（左侧分类导航 | 中间内容 | 右侧边栏）+ 底部页脚
 * 登录页不包裹此布局，保持独立
 */
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Search, ArrowDown, View, Bell, Sunny, Moon, Edit, Collection } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { useDarkMode } from '@/composables/useDarkMode'
import { useWebSocket } from '@/composables/useWebSocket'
import AiAssistant from '@/components/AiAssistant.vue'
import { getCategories, getHotArticles, getTopAuthors, getUnreadCount, getHotTags } from '@/api/public'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const { isDark, toggle: toggleDark } = useDarkMode()
/** WebSocket 实时通知 */
const { connect: wsConnect, disconnect: wsDisconnect } = useWebSocket()
/** AI 助手对话框 */
const showAiAssistant = ref(false)

/** 搜索关键词 */
const searchKeyword = ref('')
/** 分类列表（左侧导航 + 顶部下拉用） */
const categoryList = ref([])
/** 热门文章（右侧边栏） */
const hotArticles = ref([])
/** 活跃作者（右侧边栏作者榜） */
const topAuthors = ref([])
/** 热门标签列表（左侧导航用） */
const hotTags = ref([])

/** 加载热门标签（首页全局 / 分类页按分类过滤） */
async function fetchHotTags() {
  try {
    const catId = route.path.startsWith('/category/') ? Number(route.params.id) : null
    const res = await getHotTags(15, catId)
    if (res.data) hotTags.value = res.data
  } catch { /* ignore */ }
}

// 监听路由变化：进入分类页或回到首页时重新加载标签
watch(() => route.path, () => { fetchHotTags() })

/** 当前选中的分类ID（左侧导航高亮用），首页为 null */
const activeCategoryId = computed(() => {
  if (route.path.startsWith('/category/')) {
    return Number(route.params.id)
  }
  return null
})

/**
 * 是否显示左侧分类导航栏
 * 仅在首页和分类页显示，文章详情页和搜索页隐藏
 */
const showLeftNav = computed(() => {
  return route.path === '/' || route.path.startsWith('/category/') || route.path.startsWith('/tag/')
})

/** 右侧栏：文章详情页隐藏，给正文更多空间 */
const showRightSidebar = computed(() => {
  return !route.path.startsWith('/article/')
})

/**
 * 执行搜索：跳转到搜索页并携带 keyword 参数
 */
function handleSearch() {
  const keyword = searchKeyword.value.trim()
  if (!keyword) return
  router.push({ path: '/search', query: { keyword } })
}

/**
 * 跳转到分类页
 * @param {number} categoryId - 分类ID
 */
function goCategory(categoryId) {
  router.push(`/category/${categoryId}`)
}

/**
 * 跳转到文章详情页
 * @param {number} id - 文章ID
 */
function goArticle(id) {
  router.push(`/article/${id}`)
}

function goProfile(userId) {
  router.push(`/profile/${userId}`)
}

function goTag(tagId, tagName) {
  router.push({ path: `/tag/${tagId}`, query: { name: tagName } })
}

/**
 * 退出登录
 */
function handleLogout() {
  userStore.logout()
  router.push('/')
}

/**
 * 格式化大数字（超过 1000 显示 k）
 * @param {number} num - 原始数字
 * @returns {string} 格式化后的文本
 */
function formatCount(num) {
  if (!num) return '0'
  if (num >= 1000) return (num / 1000).toFixed(1) + 'k'
  return String(num)
}

/**
 * 获取排名对应的样式类名
 * @param {number} index - 排名（从 0 开始）
 * @returns {string} CSS 类名
 */
function rankClass(index) {
  if (index === 0) return 'rank-gold'
  if (index === 1) return 'rank-silver'
  if (index === 2) return 'rank-bronze'
  return 'rank-normal'
}

/** 阅读进度百分比 (0-100) */
const scrollProgress = ref(0)
/** 页面是否已滚动（用于导航栏阴影） */
const scrolled = ref(false)
/** 是否显示回到顶部按钮 */
const showBackTop = ref(false)

/** 滚动事件处理：更新进度条、导航阴影、回到顶部按钮 */
function handlePageScroll() {
  const scrollTop = window.scrollY
  const docHeight = document.documentElement.scrollHeight - window.innerHeight
  scrollProgress.value = docHeight > 0 ? Math.min(100, (scrollTop / docHeight) * 100) : 0
  scrolled.value = scrollTop > 0
  showBackTop.value = scrollTop > 400
}

/** 滚动到顶部 */
function scrollToTop() {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

/** 获取未读通知数（每 30 秒轮询） */
async function fetchUnreadCount() {
  if (!userStore.isLoggedIn) return
  try {
    const res = await getUnreadCount()
    if (res.data !== undefined) userStore.setUnreadCount(res.data)
  } catch { /* ignore */ }
}

/** 初始化：并行加载分类、热门文章、活跃作者 */
onMounted(async () => {
  window.addEventListener('scroll', handlePageScroll)
  fetchHotTags()
  fetchUnreadCount()
  // WebSocket 实时推送替代轮询，收到新通知时自动更新未读数 + Toast
  wsConnect()
  // 路由变化时立即刷新未读数（用户在个人中心标记已读后导航回来能及时更新铃铛角标）
  watch(() => route.path, () => fetchUnreadCount())
  try {
    const [catRes, hotRes, authorRes] = await Promise.allSettled([
      getCategories(),
      getHotArticles(),
      getTopAuthors(),
    ])
    if (catRes.status === 'fulfilled' && catRes.value.data) categoryList.value = catRes.value.data
    if (hotRes.status === 'fulfilled' && hotRes.value.data) hotArticles.value = hotRes.value.data
    if (authorRes.status === 'fulfilled' && authorRes.value.data) topAuthors.value = authorRes.value.data
  } catch {
    // 侧栏数据加载失败不阻塞页面
  }
})
</script>

<template>
  <div class="user-layout">
    <!-- ========== 顶部导航栏 ========== -->
    <header class="top-navbar" :class="{ 'navbar-scrolled': scrolled }">
      <div class="navbar-inner">
        <!-- 左侧：Logo + 导航链接 -->
        <div class="navbar-left">
          <router-link to="/" class="logo-link">
            <svg class="logo-svg" width="32" height="32" viewBox="0 0 32 32">
              <circle cx="16" cy="16" r="14" fill="none" stroke="url(#logo-ring1)" stroke-width="1.5" opacity="0.5"/>
              <circle cx="16" cy="16" r="9" fill="none" stroke="url(#logo-ring2)" stroke-width="1.8" opacity="0.7"/>
              <circle cx="16" cy="16" r="4" fill="url(#logo-dot)"/>
              <defs>
                <radialGradient id="logo-dot" cx="30%" cy="30%">
                  <stop offset="0%" stop-color="#a78bfa"/>
                  <stop offset="100%" stop-color="#1e80ff"/>
                </radialGradient>
                <linearGradient id="logo-ring1" x1="0" y1="0" x2="32" y2="32">
                  <stop offset="0%" stop-color="#a78bfa"/>
                  <stop offset="100%" stop-color="#1e80ff"/>
                </linearGradient>
                <linearGradient id="logo-ring2" x1="32" y1="0" x2="0" y2="32">
                  <stop offset="0%" stop-color="#1e80ff"/>
                  <stop offset="100%" stop-color="#6366f1"/>
                </linearGradient>
              </defs>
            </svg>
            <span class="logo-text">源点</span>
          </router-link>
          <nav class="nav-links">
            <router-link to="/" class="nav-item" :class="{ active: route.path === '/' }">
              首页
            </router-link>
            <!-- 分类下拉菜单 -->
            <el-dropdown trigger="hover" @command="goCategory">
              <span class="nav-item dropdown-trigger" :class="{ active: route.path.startsWith('/category') }">
                分类 <el-icon class="dropdown-arrow"><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                    v-for="cat in categoryList"
                    :key="cat.id"
                    :command="cat.id"
                  >
                    {{ cat.name }}
                  </el-dropdown-item>
                  <el-dropdown-item v-if="categoryList.length === 0" disabled>
                    暂无分类
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </nav>
        </div>

        <!-- 右侧：暗色切换 + 搜索框 + 登录/用户 -->
        <div class="navbar-right">
          <span class="dark-toggle" @click="toggleDark" :title="isDark ? '切换亮色' : '切换暗色'">
            <el-icon :size="18"><Moon v-if="isDark" /><Sunny v-else /></el-icon>
          </span>
          <div class="search-box">
            <el-input
              v-model="searchKeyword"
              placeholder="探索CMS社区"
              :prefix-icon="Search"
              clearable
              class="search-input"
              @keyup.enter="handleSearch"
            />
          </div>

          <!-- 已登录：写文章按钮 + 通知铃铛 + 用户头像 -->
          <div v-if="userStore.isLoggedIn" class="user-area">
            <!-- 写文章（掘金风格 hover 下拉） -->
            <el-dropdown trigger="hover" @command="(cmd) => router.push(cmd)">
              <span class="write-btn">
                <el-icon :size="16"><Edit /></el-icon>
                <span>写文章</span>
                <el-icon :size="12" class="write-arrow"><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="/write">
                    <el-icon><Edit /></el-icon>写文章
                  </el-dropdown-item>
                  <el-dropdown-item command="/profile?tab=drafts">
                    <el-icon><Collection /></el-icon>草稿箱
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <!-- 通知铃铛 -->
            <span class="bell-wrap" @click="router.push('/profile')" title="通知">
              <el-badge :value="userStore.unreadCount" :hidden="userStore.unreadCount === 0" :max="99">
                <el-icon :size="20"><Bell /></el-icon>
              </el-badge>
            </span>
            <!-- AI 助手 -->
            <span class="bell-wrap ai-btn" @click="showAiAssistant = true" title="AI 助手">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" style="vertical-align:middle">
                <path d="M12 2L14.5 9.5L22 12L14.5 14.5L12 22L9.5 14.5L2 12L9.5 9.5L12 2Z" fill="url(#ai-star-grad)"/>
                <defs>
                  <linearGradient id="ai-star-grad" x1="2" y1="2" x2="22" y2="22">
                    <stop offset="0%" stop-color="#1e80ff"/>
                    <stop offset="100%" stop-color="#a78bfa"/>
                  </linearGradient>
                </defs>
              </svg>
            </span>
            <el-dropdown trigger="click">
              <span class="user-info">
                <el-avatar :size="32" :src="userStore.user?.avatar" class="user-avatar">
                  {{ userStore.displayName.charAt(0) }}
                </el-avatar>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item disabled>
                    {{ userStore.displayName }}
                  </el-dropdown-item>
                  <el-dropdown-item @click="router.push('/profile')">个人中心</el-dropdown-item>
                  <el-dropdown-item @click="router.push('/settings')">设置</el-dropdown-item>
                  <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>

          <!-- 未登录：登录按钮 -->
          <el-button v-else type="primary" round class="login-btn" @click="router.push('/login')">
            登录
          </el-button>
        </div>
      </div>
    </header>

    <!-- 阅读进度条（掘金风格） -->
    <div class="reading-progress">
      <div class="progress-fill" :style="{ width: scrollProgress + '%' }"></div>
    </div>

    <!-- ========== 三栏主体 ========== -->
    <main class="main-wrapper">
      <div class="main-inner">
        <!-- 左侧热门标签导航栏（仅首页/分类页/标签页显示） -->
        <aside v-if="showLeftNav" class="left-sidebar">
          <div class="left-nav">
            <!-- 综合 -->
            <div class="left-nav-item" :class="{ active: route.path === '/' }" @click="router.push('/')">
              <span class="nav-icon">🏠</span>
              <span class="nav-label">综合</span>
            </div>
            <!-- 热门标签 -->
            <div class="nav-tag-title">热门标签</div>
            <div
              v-for="tag in hotTags"
              :key="tag.id"
              class="left-nav-item"
              :class="{ active: route.params.tagId == tag.id }"
              @click="goTag(tag.id, tag.name)"
            >
              <span class="nav-icon">#</span>
              <span class="nav-label">{{ tag.name }}</span>
              <span class="nav-count">{{ tag.articleCount }}</span>
            </div>
          </div>
        </aside>

        <!-- 中间内容区 -->
        <div class="content-center">
          <router-view />
        </div>

        <!-- 右侧边栏（文章详情页隐藏） -->
        <aside v-if="showRightSidebar" class="right-sidebar">
          <!-- 用户卡片 -->
          <div class="sidebar-card user-card">
            <template v-if="userStore.isLoggedIn">
              <div class="uc-top">
                <el-avatar :size="48" :src="userStore.user?.avatar" class="uc-avatar">
                  {{ userStore.displayName.charAt(0) }}
                </el-avatar>
                <div class="uc-info">
                  <p class="uc-name">{{ userStore.displayName }}</p>
                  <p class="uc-desc">欢迎回到社区</p>
                </div>
              </div>
            </template>
            <template v-else>
              <div class="uc-top uc-guest">
                <div class="uc-avatar-placeholder">👤</div>
                <p class="uc-guest-text">登录后解锁更多内容</p>
                <el-button type="primary" round size="small" @click="router.push('/login')">去登录</el-button>
              </div>
            </template>
          </div>

          <!-- 热门文章榜 -->
          <div class="sidebar-card">
            <div class="sc-header">
              <span class="sc-title">🔥 热门文章</span>
            </div>
            <div v-if="hotArticles.length > 0" class="hot-list">
              <div
                v-for="(article, index) in hotArticles"
                :key="article.id"
                class="hot-item"
                @click="goArticle(article.id)"
              >
                <span class="hot-rank" :class="rankClass(index)">{{ index + 1 }}</span>
                <div class="hot-info">
                  <p class="hot-title">{{ article.title }}</p>
                  <span class="hot-meta">
                    <el-icon><View /></el-icon> {{ formatCount(article.views) }}
                  </span>
                </div>
              </div>
            </div>
            <div v-else class="sc-empty">暂无数据</div>
          </div>

          <!-- 作者榜 -->
          <div class="sidebar-card">
            <div class="sc-header">
              <span class="sc-title">✍️ 活跃作者</span>
            </div>
            <div v-if="topAuthors.length > 0" class="author-list">
              <div
                v-for="author in topAuthors"
                :key="author.id"
                class="author-item"
                style="cursor:pointer"
                @click="goProfile(author.id)"
              >
                <el-avatar :size="36" :src="author.avatar" class="author-avatar">
                  {{ author.nickname?.charAt(0) }}
                </el-avatar>
                <div class="author-info">
                  <p class="author-name">{{ author.nickname }}</p>
                  <p class="author-count">{{ author.articleCount }} 篇文章</p>
                </div>
              </div>
            </div>
            <div v-else class="sc-empty">暂无数据</div>
          </div>
        </aside>
      </div>
    </main>

    <!-- 回到顶部浮动按钮 -->
    <transition name="back-top-fade">
      <button v-if="showBackTop" class="back-top-btn" @click="scrollToTop" title="回到顶部">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <polyline points="18 15 12 9 6 15"></polyline>
        </svg>
      </button>
    </transition>

    <!-- ========== 底部页脚 ========== -->
    <footer class="site-footer">
      <div class="footer-inner">
        <p>&copy; {{ new Date().getFullYear() }} CMS社区 · Powered by CMS</p>
      </div>
    </footer>
  </div>
  <AiAssistant v-model:visible="showAiAssistant" />
</template>

<style scoped>
/* ========== 整体布局 ========== */
.user-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--bg-page);
  color: var(--text-primary);
}

/* ========== 顶部导航栏 ========== */
.top-navbar {
  position: sticky;
  top: 0;
  z-index: 1000;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border-light);
  transition: box-shadow 0.3s;
}

.navbar-scrolled {
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
}

.navbar-inner {
  max-width: 1320px;
  margin: 0 auto;
  padding: 0 24px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.navbar-left {
  display: flex;
  align-items: center;
  gap: 24px;
}

.logo-link {
  display: flex;
  align-items: center;
  gap: 6px;
  text-decoration: none;
}

.logo-svg { flex-shrink: 0; }

.logo-text {
  font-size: 19px;
  font-weight: 800;
  background: linear-gradient(135deg, #1e80ff 30%, #6c5ce7);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}

.nav-links {
  display: flex;
  align-items: center;
  gap: 2px;
}

.nav-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 16px;
  font-size: 14px;
  color: var(--text-regular);
  text-decoration: none;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.2s;
}

.nav-item:hover,
.nav-item.active {
  color: #1e80ff;
  background: rgba(30,128,255,0.1);
}

.dropdown-arrow { font-size: 12px; }

/* ========== 阅读进度条（掘金风格） ========== */
.reading-progress {
  position: sticky;
  top: 56px;
  z-index: 999;
  height: 2px;
  background: #e4e6eb;
}

.progress-fill {
  height: 100%;
  background: #1e80ff;
  transition: width 0.1s linear;
}

/* ========== 回到顶部按钮 ========== */
.back-top-btn {
  position: fixed;
  right: 24px;
  bottom: 80px;
  z-index: 900;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  border: 1px solid var(--border-light);
  background: var(--bg-card);
  color: var(--text-regular);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
  transition: all 0.3s;
}

.back-top-btn:hover {
  color: #1e80ff;
  border-color: #1e80ff;
  transform: translateY(-2px);
  box-shadow: 0 4px 16px rgba(30, 128, 255, 0.2);
}

.back-top-fade-enter-active,
.back-top-fade-leave-active {
  transition: opacity 0.3s, transform 0.3s;
}

.back-top-fade-enter-from,
.back-top-fade-leave-to {
  opacity: 0;
  transform: translateY(10px);
}

/* ---- 搜索框 ---- */
.navbar-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

/* 写文章按钮 */
.write-btn {
  display: inline-flex; align-items: center; gap: 5px;
  padding: 6px 16px; border-radius: 20px;
  background: #1e80ff; color: #fff;
  font-size: 14px; cursor: pointer; transition: opacity 0.2s;
}
.write-btn:hover { opacity: 0.85; }
.write-arrow { margin-left: 2px; }

.dark-toggle {
  display: flex; align-items: center; cursor: pointer;
  color: var(--text-regular); padding: 6px; border-radius: 6px; transition: all 0.2s;
}
.dark-toggle:hover { background: rgba(30,128,255,0.1); color: #1e80ff; }

.search-box { display: flex; align-items: center; }

.search-input { width: 260px; }

.search-input :deep(.el-input__wrapper) {
  border-radius: 20px;
  background: var(--bg-page);
  box-shadow: none;
  border: 1px solid transparent;
  transition: all 0.2s;
}

.search-input :deep(.el-input__wrapper):hover,
.search-input :deep(.el-input__wrapper.is-focus) {
  background: var(--bg-card);
  border-color: #1e80ff;
}

.user-area { display: flex; align-items: center; gap: 16px; }

.bell-wrap {
  display: flex; align-items: center; cursor: pointer;
  color: var(--text-regular); transition: color 0.2s; padding: 4px;
}
.bell-wrap:hover { color: #1e80ff; }

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.user-avatar { flex-shrink: 0; }

.login-btn {
  font-size: 14px;
  padding: 8px 24px;
}

/* ========== 三栏主体 ========== */
.main-wrapper {
  flex: 1;
  padding: 20px 0;
}

.main-inner {
  max-width: 1320px;
  margin: 0 auto;
  padding: 0 24px;
  display: flex;
  gap: 24px;
  align-items: flex-start;
}

/* ========== 左侧分类导航 ========== */
.left-sidebar {
  width: 180px;
  flex-shrink: 0;
  position: sticky;
  top: 76px;
}

.left-nav {
  background: var(--bg-card);
  border-radius: 8px;
  padding: 8px 0;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
}

.left-nav-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 20px;
  font-size: 14px;
  color: var(--text-regular);
  cursor: pointer;
  transition: all 0.15s;
  user-select: none;
}

.left-nav-item:hover {
  background: var(--bg-secondary);
  color: #1e80ff;
}

.left-nav-item.active {
  color: #1e80ff;
  background: rgba(30,128,255,0.1);
  font-weight: 600;
}

.nav-icon { font-size: 15px; }
.nav-tag-title { font-size: 12px; color: #c2c8d1; padding: 8px 20px 4px; text-transform: uppercase; letter-spacing: 1px; }
.nav-count { font-size: 11px; color: #c2c8d1; margin-left: auto; }
.nav-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ========== 中间内容区 ========== */
.content-center {
  flex: 1;
  min-width: 0;
}

/* ========== 右侧边栏 ========== */
.right-sidebar {
  width: 300px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
  position: sticky;
  top: 76px;
}

.sidebar-card {
  background: var(--bg-card);
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
}

.sc-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--border-card);
}

.sc-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--text-primary);
}

.sc-empty {
  text-align: center;
  padding: 24px 0;
  font-size: 13px;
  color: #c2c8d1;
}

/* ---- 用户卡片 ---- */
.user-card { padding: 20px 16px; }

.uc-top {
  display: flex;
  align-items: center;
  gap: 12px;
}

.uc-guest {
  flex-direction: column;
  text-align: center;
}

.uc-avatar-placeholder {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: var(--bg-page);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  margin: 0 auto 8px;
}

.uc-guest-text {
  font-size: 13px;
  color: var(--text-secondary);
  margin: 0 0 12px;
}

.uc-name {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
  margin: 0 0 2px;
}

.uc-desc {
  font-size: 12px;
  color: var(--text-secondary);
  margin: 0;
}

/* ---- 热门文章列表 ---- */
.hot-list {
  display: flex;
  flex-direction: column;
}

.hot-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 8px 4px;
  border-radius: 6px;
  cursor: pointer;
  transition: background 0.15s;
}

.hot-item:hover { background: var(--bg-secondary); }

.hot-rank {
  flex-shrink: 0;
  width: 22px;
  height: 22px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 700;
  background: var(--bg-page);
  color: var(--text-secondary);
}

.rank-gold { background: linear-gradient(135deg, #f56c6c, #e6a23c); color: #fff; }
.rank-silver { background: linear-gradient(135deg, #909399, #b0b4bb); color: #fff; }
.rank-bronze { background: linear-gradient(135deg, #cd9a5b, #d4a76a); color: #fff; }

.hot-info { flex: 1; min-width: 0; }

.hot-title {
  font-size: 13px;
  color: var(--text-primary);
  margin: 0 0 2px;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.hot-meta {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  color: var(--text-secondary);
}

/* ---- 作者榜 ---- */
.author-list {
  display: flex;
  flex-direction: column;
}

.author-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 4px;
  border-radius: 6px;
  transition: background 0.15s;
}

.author-item:hover { background: var(--bg-secondary); }

.author-avatar { flex-shrink: 0; }

.author-info { flex: 1; min-width: 0; }

.author-name {
  font-size: 14px;
  color: var(--text-primary);
  margin: 0 0 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.author-count {
  font-size: 12px;
  color: var(--text-secondary);
  margin: 0;
}

/* ========== 底部页脚 ========== */
.site-footer {
  background: var(--bg-card);
  border-top: 1px solid #e4e6eb;
  padding: 16px 0;
  margin-top: auto;
}

.footer-inner {
  max-width: 1320px;
  margin: 0 auto;
  padding: 0 24px;
  text-align: center;
}

.footer-inner p {
  font-size: 13px;
  color: #999;
  margin: 0;
}

/* ========== 响应式：1024px 以下隐藏左右栏 ========== */
@media (max-width: 1024px) {
  .left-sidebar,
  .right-sidebar {
    display: none;
  }
}
</style>
