<script setup>
/**
 * 个人中心页 — 支持自己的主页（含通知/收藏）和别人的主页（只读文章列表）
 * 路由：/profile（自己） 或 /profile/:userId（别人）
 */
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { View, Star, ChatDotSquare, Bell } from '@element-plus/icons-vue'
import { ElMessageBox, ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import {
  getMyProfile, getUserProfile, getMyArticles, getUserArticles,
  getNotifications, getUnreadCount, markRead, markAllRead,
  getFavorites, getFollowing, getFollowers, getDrafts,
  offlineArticle, deleteArticle, getReadHistory, clearReadHistory,
} from '@/api/public'
import { useInfiniteScroll } from '@/composables/useInfiniteScroll'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

/** 是否是自己的主页 */
const isMine = computed(() => !route.params.userId || Number(route.params.userId) === userStore.user?.id)

/** 目标用户ID */
const targetUserId = computed(() => route.params.userId ? Number(route.params.userId) : userStore.user?.id)

/** 当前激活的 Tab */
const activeTab = ref('articles')

/** 用户信息 */
const profile = ref(null)

/** 文章列表 */
const articles = ref([])
/** 通知列表 */
const notifications = ref([])
/** 收藏列表 */
const favorites = ref([])
/** 草稿列表 */
const drafts = ref([])
/** 阅读历史 */
const readHistory = ref([])
/** 关注列表 */
const followingList = ref([])
/** 粉丝列表 */
const followersList = ref([])

/** 加载用户信息 */
async function loadProfile() {
  try {
    const res = isMine.value ? await getMyProfile() : await getUserProfile(targetUserId.value)
    if (res.data) profile.value = res.data
  } catch { /* ignore */ }
}

// 无限滚动 — 默认 Tab 文章
const { sentinelRef, loading, noMore, initialized, reset } = useInfiniteScroll(
  async (page) => {
    const res = isMine.value
      ? await getMyArticles({ pageNum: page, pageSize: 10 })
      : await getUserArticles(targetUserId.value, { pageNum: page, pageSize: 10 })
    if (res.data) {
      const recs = res.data.records || []
      if (page === 1) articles.value = recs
      else articles.value.push(...recs)
      return { pages: res.data.pages || 0 }
    }
    return { pages: 0 }
  }
)

/** 加载通知列表 */
async function loadNotifications(page = 1) {
  try {
    const res = await getNotifications({ pageNum: page, pageSize: 10 })
    if (res.data) {
      if (page === 1) notifications.value = res.data.records || []
      else notifications.value.push(...(res.data.records || []))
    }
  } catch { /* ignore */ }
}

/** 加载草稿列表 */
async function loadDrafts(page = 1) {
  try {
    const res = await getDrafts({ pageNum: page, pageSize: 10 })
    if (res.data) {
      if (page === 1) drafts.value = res.data.records || []
      else drafts.value.push(...(res.data.records || []))
    }
  } catch { /* */ }
}

/** 加载阅读历史 */
async function loadReadHistory(page = 1) {
  try {
    const res = await getReadHistory({ limit: 30 })
    if (res.data) readHistory.value = res.data
  } catch { /* */ }
}

/** 清空阅读历史 */
async function handleClearReadHistory() {
  try {
    await ElMessageBox.confirm('确定清空全部阅读历史？', '清空确认', { type: 'warning' })
    await clearReadHistory()
    readHistory.value = []
    ElMessage.success('已清空')
  } catch { /* */ }
}

/** 加载收藏列表 */
async function loadFavorites(page = 1) {
  try {
    const res = await getFavorites({ pageNum: page, pageSize: 10 })
    if (res.data) {
      if (page === 1) favorites.value = res.data.records || []
      else favorites.value.push(...(res.data.records || []))
    }
  } catch { /* ignore */ }
}

/** 加载关注列表 */
async function loadFollowing() {
  try {
    const res = await getFollowing()
    if (res.data) followingList.value = res.data
  } catch { /* ignore */ }
}

/** 加载粉丝列表 */
async function loadFollowers() {
  try {
    const res = await getFollowers()
    if (res.data) followersList.value = res.data
  } catch { /* ignore */ }
}

/** 标记已读 */
async function handleMarkRead(id) {
  await markRead(id)
  // 更新本地状态
  const n = notifications.value.find(n => n.id === id)
  if (n) n.isRead = 1
  // 同步 Layout 铃铛角标
  userStore.decUnreadCount()
}

/** 全部已读 */
async function handleMarkAllRead() {
  await markAllRead()
  notifications.value.forEach(n => n.isRead = 1)
  // 同步 Layout 铃铛角标
  userStore.setUnreadCount(0)
}

/** Tab 切换时加载对应数据 */
watch(activeTab, (tab) => {
  if (tab === 'articles') reset()
  else if (tab === 'notifications') loadNotifications(1)
  else if (tab === 'favorites') loadFavorites(1)
  else if (tab === 'drafts') loadDrafts(1)
  else if (tab === 'history') loadReadHistory(1)
  else if (tab === 'following') loadFollowing()
  else if (tab === 'followers') loadFollowers()
})

/** 点击通知：标记已读 + 有文章ID则跳转文章详情 */
function handleNotifClick(n) {
  if (n.isRead === 0) handleMarkRead(n.id)
  if (n.articleId) router.push(`/article/${n.articleId}`)
}

/** 跳转文章详情 */
function goArticle(id) { router.push(`/article/${id}`) }

/** 下架文章（二次确认） */
async function handleOffline(article) {
  try {
    await ElMessageBox.confirm(
      `确定要下架《${article.title}》吗？下架后文章将不再公开展示。`,
      '下架确认',
      { confirmButtonText: '确定下架', cancelButtonText: '取消', type: 'warning' }
    )
    await offlineArticle(article.id)
    ElMessage.success('已下架')
    // 从列表中移除
    articles.value = articles.value.filter(a => a.id !== article.id)
  } catch { /* 取消或失败 */ }
}

/** 删除文章（二次确认） */
async function handleDelete(article) {
  try {
    await ElMessageBox.confirm(
      `确定要删除《${article.title}》吗？删除后不可恢复。`,
      '删除确认',
      { confirmButtonText: '确定删除', cancelButtonText: '取消', type: 'error' }
    )
    await deleteArticle(article.id)
    ElMessage.success('已删除')
    // 从列表中移除
    articles.value = articles.value.filter(a => a.id !== article.id)
  } catch { /* 取消或失败 */ }
}

/** 跳转用户主页 */
function goProfile(userId) { router.push(`/profile/${userId}`) }

/** 格式化数字 */
function formatDate(dateStr) {
  if (!dateStr) return ''
  const date = new Date(dateStr)
  const now = new Date()
  const diff = now - date
  const days = Math.floor(diff / 86400000)
  if (days === 0) {
    const hours = Math.floor(diff / 3600000)
    if (hours === 0) { const mins = Math.floor(diff / 60000); return mins <= 1 ? '刚刚' : `${mins} 分钟前` }
    return `${hours} 小时前`
  }
  if (days < 30) return `${days} 天前`
  return dateStr.substring(0, 10)
}

function formatCount(num) {
  if (!num) return '0'
  if (num >= 1000) return (num / 1000).toFixed(1) + 'k'
  return String(num)
}

function getTypeIcon(type) {
  if (type === 2) return '💬'
  if (type === 3) return '❤️'
  if (type === 7) return '👤'
  if (type >= 4 && type <= 6) return '⚠️'
  return '📢'
}

onMounted(() => {
  loadProfile(); loadNotifications(1)
  if (route.query.tab === 'drafts') activeTab.value = 'drafts'
})
watch(() => route.params.userId, () => { loadProfile(); reset() })
</script>

<template>
  <div class="profile-page">
    <!-- 加载态 -->
    <div v-if="!profile" class="loading-wrap">
      <el-skeleton :rows="6" animated />
    </div>

    <template v-else>
      <!-- 左侧信息卡 -->
      <aside class="profile-sidebar">
        <div class="sidebar-card">
          <el-avatar :size="72" :src="profile.avatar" class="profile-avatar">
            {{ profile.nickname?.charAt(0) }}
          </el-avatar>
          <h2 class="profile-name">{{ profile.nickname }}</h2>
          <p class="profile-bio">{{ profile.remark || '这个人很懒，什么都没写...' }}</p>
          <p class="profile-date">加入于 {{ formatDate(profile.createTime) }}</p>

          <div class="profile-stats">
            <div class="stat-item" @click="activeTab='articles'">
              <span class="stat-num">{{ profile.articleCount || 0 }}</span>
              <span class="stat-label">文章</span>
            </div>
            <div class="stat-item" @click="activeTab='following'">
              <span class="stat-num">{{ profile.followingCount || 0 }}</span>
              <span class="stat-label">关注</span>
            </div>
            <div class="stat-item" @click="activeTab='followers'">
              <span class="stat-num">{{ profile.followerCount || 0 }}</span>
              <span class="stat-label">粉丝</span>
            </div>
          </div>
        </div>
      </aside>

      <!-- 右侧内容区 -->
      <main class="profile-content">
        <!-- Tab 切换 -->
        <div class="tab-bar">
          <span class="tab-item" :class="{ active: activeTab === 'articles' }" @click="activeTab='articles'">📝 文章</span>
          <template v-if="isMine">
            <span class="tab-item" :class="{ active: activeTab === 'notifications' }" @click="activeTab='notifications'">
              📬 通知
            </span>
            <span class="tab-item" :class="{ active: activeTab === 'drafts' }" @click="activeTab='drafts'">📄 草稿</span>
            <span class="tab-item" :class="{ active: activeTab === 'history' }" @click="activeTab='history'">📖 历史</span>
            <span class="tab-item" :class="{ active: activeTab === 'favorites' }" @click="activeTab='favorites'">⭐ 收藏</span>
          </template>
          <span class="tab-item" :class="{ active: activeTab === 'following' }" @click="activeTab='following'">👥 关注</span>
          <span class="tab-item" :class="{ active: activeTab === 'followers' }" @click="activeTab='followers'">👥 粉丝</span>
        </div>

        <!-- 文章列表 -->
        <div v-if="activeTab === 'articles'" class="article-list">
          <div v-if="articles.length > 0">
            <div v-for="a in articles" :key="a.id" class="article-card" @click="goArticle(a.id)">
              <div class="card-body">
                <h3 class="card-title">{{ a.title }}</h3>
                <p class="card-summary">{{ (a.summary || '').substring(0, 100) }}</p>
                <div class="card-footer">
                  <span class="footer-stat"><el-icon><View /></el-icon> {{ formatCount(a.views) }}</span>
                  <span class="footer-stat"><el-icon><ChatDotSquare /></el-icon> {{ a.commentCount || 0 }}</span>
                  <span class="footer-stat"><el-icon><Star /></el-icon> {{ formatCount(a.likes) }}</span>
                  <!-- 操作按钮：仅自己的主页 + 文章 Tab 显示 -->
                  <span v-if="isMine" class="card-actions">
                    <el-button v-if="a.status === 1" size="small" text type="warning" @click.stop="handleOffline(a)">
                      下架
                    </el-button>
                    <el-button size="small" text type="danger" @click.stop="handleDelete(a)">
                      删除
                    </el-button>
                  </span>
                </div>
              </div>
            </div>
            <div ref="sentinelRef" class="scroll-sentinel">
              <div v-if="loading" class="sentinel-loading">加载中...</div>
              <div v-else-if="noMore" class="sentinel-end">— 没有更多了 —</div>
            </div>
          </div>
          <div v-else-if="initialized" class="empty"><el-empty description="暂无文章" /></div>
        </div>

        <!-- 通知列表 -->
        <div v-if="activeTab === 'notifications' && isMine" class="notification-list">
          <div class="notif-header" v-if="notifications.length > 0">
            <el-button size="small" text @click="handleMarkAllRead">全部已读</el-button>
          </div>
          <div v-if="notifications.length > 0">
            <div v-for="n in notifications" :key="n.id" class="notif-item" :class="{ unread: n.isRead === 0 }"
                 @click="handleNotifClick(n)">
              <span class="notif-icon">{{ getTypeIcon(n.type) }}</span>
              <div class="notif-body">
                <p class="notif-content">{{ n.content }}</p>
                <span class="notif-time">{{ formatDate(n.createTime) }}</span>
              </div>
            </div>
          </div>
          <div v-else class="empty"><el-empty description="暂无通知" /></div>
        </div>

        <!-- 收藏列表 -->
        <div v-if="activeTab === 'favorites' && isMine" class="article-list">
          <div v-if="favorites.length > 0">
            <div v-for="a in favorites" :key="a.id" class="article-card" @click="goArticle(a.id)">
              <div class="card-body">
                <h3 class="card-title">{{ a.title }}</h3>
                <p class="card-summary">{{ (a.summary || '').substring(0, 100) }}</p>
                <div class="card-footer">
                  <span class="footer-stat"><el-icon><View /></el-icon> {{ formatCount(a.views) }}</span>
                  <span class="footer-stat"><el-icon><Star /></el-icon> {{ formatCount(a.likes) }}</span>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="empty"><el-empty description="暂无收藏" /></div>
        </div>

        <!-- 草稿列表 -->
        <div v-if="activeTab === 'drafts' && isMine" class="article-list">
          <div v-if="drafts.length > 0">
            <div v-for="a in drafts" :key="a.id" class="article-card" @click="router.push(`/write?edit=${a.id}`)">
              <div class="card-body">
                <h3 class="card-title">{{ a.title || '无标题' }}</h3>
                <p class="card-summary">{{ (a.summary || '').substring(0, 100) || '暂无摘要' }}</p>
                <div class="card-footer">
                  <span class="footer-stat draft-badge">草稿</span>
                  <span class="footer-stat">{{ formatDate(a.createTime) }}</span>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="empty"><el-empty description="暂无草稿" /></div>
        </div>

        <!-- 阅读历史 -->
        <div v-if="activeTab === 'history' && isMine" class="article-list">
          <div class="notif-header" v-if="readHistory.length > 0">
            <el-button size="small" text type="danger" @click="handleClearReadHistory">清空历史</el-button>
          </div>
          <div v-if="readHistory.length > 0">
            <div v-for="r in readHistory" :key="r.id" class="article-card" @click="goArticle(r.id)">
              <div class="card-body">
                <h3 class="card-title">{{ r.title }}</h3>
                <div class="card-footer">
                  <span class="footer-stat">最近阅读：{{ formatDate(r.last_read) }}</span>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="empty"><el-empty description="暂无阅读历史" /></div>
        </div>

        <!-- 关注列表 -->
        <div v-if="activeTab === 'following'" class="follow-list">
          <div v-if="followingList.length > 0">
            <div v-for="u in followingList" :key="u.id" class="follow-item" @click="goProfile(u.id)">
              <el-avatar :size="40" :src="u.avatar">{{ u.nickname?.charAt(0) }}</el-avatar>
              <span class="follow-name">{{ u.nickname }}</span>
            </div>
          </div>
          <div v-else class="empty"><el-empty description="还没有关注任何人" /></div>
        </div>

        <!-- 粉丝列表 -->
        <div v-if="activeTab === 'followers'" class="follow-list">
          <div v-if="followersList.length > 0">
            <div v-for="u in followersList" :key="u.id" class="follow-item" @click="goProfile(u.id)">
              <el-avatar :size="40" :src="u.avatar">{{ u.nickname?.charAt(0) }}</el-avatar>
              <span class="follow-name">{{ u.nickname }}</span>
            </div>
          </div>
          <div v-else class="empty"><el-empty description="还没有粉丝" /></div>
        </div>
      </main>
    </template>

  </div>
</template>

<style scoped>
.profile-page { display: flex; gap: 24px; align-items: flex-start; }
.profile-sidebar { width: 260px; flex-shrink: 0; position: sticky; top: 76px; }
.sidebar-card { background: var(--bg-card); border-radius: 12px; padding: 32px 24px; text-align: center; box-shadow: 0 1px 2px rgba(0,0,0,0.04); }
.profile-avatar { margin: 0 auto 12px; display: block; box-shadow: 0 2px 8px rgba(0,0,0,0.08); }
.profile-name { font-size: 20px; font-weight: 700; color: var(--text-primary); margin: 0 0 4px; }
.profile-bio { font-size: 13px; color: var(--text-secondary); margin: 0 0 8px; }
.profile-date { font-size: 12px; color: #c2c8d1; margin: 0 0 20px; }
.profile-stats { display: flex; justify-content: center; gap: 24px; padding-top: 16px; border-top: 1px solid #f0f0f0; }
.stat-item { cursor: pointer; text-align: center; transition: color 0.2s; }
.stat-item:hover { color: #1e80ff; }
.stat-num { display: block; font-size: 18px; font-weight: 700; color: var(--text-primary); }
.stat-label { font-size: 12px; color: var(--text-secondary); }
.profile-content { flex: 1; min-width: 0; background: var(--bg-card); border-radius: 8px; box-shadow: 0 1px 2px rgba(0,0,0,0.04); overflow: hidden; }
.tab-bar { display: flex; gap: 0; padding: 0 20px; border-bottom: 1px solid var(--border-light); }
.tab-item { position: relative; padding: 14px 20px; font-size: 15px; color: var(--text-regular); cursor: pointer; transition: color 0.2s; }
.tab-item:hover,.tab-item.active { color: #1e80ff; font-weight: 600; }
.tab-item.active::after { content: ''; position: absolute; bottom: -1px; left: 50%; transform: translateX(-50%); width: 28px; height: 3px; background: #1e80ff; border-radius: 2px; }

.article-list { padding: 0; }
.article-card { padding: 16px 20px; cursor: pointer; border-bottom: 1px solid var(--border-card); transition: background 0.15s; }
.article-card:hover { background: var(--bg-hover); }
.card-title { font-size: 16px; font-weight: 600; color: var(--text-primary); margin: 0 0 6px; }
.card-summary { font-size: 13px; color: var(--text-secondary); margin: 0 0 8px; }
.card-footer { display: flex; gap: 14px; }
.footer-stat { font-size: 12px; color: var(--text-secondary); display: inline-flex; align-items: center; gap: 3px; }
.card-actions { margin-left: auto; display: flex; gap: 4px; opacity: 0; transition: opacity 0.15s; }
.article-card:hover .card-actions { opacity: 1; }

.notification-list { padding: 0; }
.notif-header { display: flex; justify-content: flex-end; padding: 12px 20px; border-bottom: 1px solid var(--border-card); }
.notif-item { display: flex; align-items: flex-start; gap: 12px; padding: 14px 20px; border-bottom: 1px solid var(--border-card); cursor: pointer; transition: background 0.15s; }
.notif-item:hover { background: var(--bg-hover); }
.notif-item.unread { background: rgba(30,128,255,0.08); }
.notif-icon { font-size: 20px; flex-shrink: 0; margin-top: 2px; }
.notif-body { flex: 1; min-width: 0; }
.notif-content { font-size: 14px; color: var(--text-primary); margin: 0 0 4px; }
.notif-time { font-size: 12px; color: #c2c8d1; }

.scroll-sentinel { text-align: center; padding: 24px 0; font-size: 13px; color: var(--text-secondary); }
.sentinel-end { color: #c2c8d1; }
.follow-list { padding: 0; }
.follow-item { display: flex; align-items: center; gap: 12px; padding: 12px 20px; cursor: pointer; border-bottom: 1px solid var(--border-card); transition: background 0.15s; }
.follow-item:hover { background: var(--bg-hover); }
.follow-name { font-size: 15px; color: var(--text-primary); font-weight: 500; }

.draft-badge { background: #f0f0f0; color: #8a919f; padding: 2px 8px; border-radius: 4px; font-size: 11px; }

.empty { padding: 80px 0; }
.loading-wrap { max-width: 600px; margin: 40px auto; }

@media (max-width: 768px) {
  .profile-page { flex-direction: column; }
  .profile-sidebar { width: 100%; position: static; }
}
</style>
