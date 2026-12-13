<template>
  <div class="notification-container">
    <div class="page-header">
      <h2>通知中心</h2>
      <p>查看和管理您的系统通知</p>
    </div>

    <div class="notify-layout">
      <div class="notify-sidebar">
        <div class="side-menu">
          <div
            class="side-item"
            :class="{ active: activeTab === 'unread' }"
            @click="switchTab('unread')"
          >
            <el-icon :size="20"><Bell /></el-icon>
            <span>未读通知</span>
            <el-badge v-if="unreadCount > 0" :value="unreadCount" class="side-badge" />
          </div>
          <div
            class="side-item"
            :class="{ active: activeTab === 'all' }"
            @click="switchTab('all')"
          >
            <el-icon :size="20"><List /></el-icon>
            <span>全部通知</span>
          </div>
        </div>

        <div class="side-actions">
          <el-button
            class="mark-all-btn"
            @click="markAllRead"
            :disabled="unreadCount === 0"
          >
            <el-icon><Select /></el-icon>
            全部已读
          </el-button>
        </div>
      </div>

      <div class="notify-main">
        <div class="notify-list" v-loading="loading">
          <template v-if="notificationList.length > 0">
            <div
              v-for="item in notificationList"
              :key="item.id"
              class="notify-item"
              :class="{ unread: !item.isRead }"
              @click="viewDetail(item)"
            >
              <div class="notify-icon" :class="item.type === 1 ? 'icon-system' : item.type === 3 ? 'icon-like' : 'icon-other'">
                <el-icon :size="20">
                  <Bell v-if="item.type === 1" />
                  <Star v-else-if="item.type === 3" />
                  <InfoFilled v-else />
                </el-icon>
              </div>
              <div class="notify-body">
                <div class="notify-title-row">
                  <span class="notify-title">{{ item.title }}</span>
                  <el-tag
                    size="small"
                    :type="item.type === 1 ? 'primary' : item.type === 3 ? 'warning' : 'info'"
                    effect="plain"
                  >
                    {{ item.type === 1 ? '系统消息' : item.type === 3 ? '点赞' : '其他' }}
                  </el-tag>
                </div>
                <p class="notify-content">{{ truncateContent(item.content) }}</p>
                <span class="notify-time">{{ formatDateTime(item.createTime) }}</span>
              </div>
              <div class="notify-actions" @click.stop>
                <el-tooltip content="删除" placement="top">
                  <el-button
                    type="danger"
                    link
                    :icon="Delete"
                    @click="handleDelete(item.id)"
                  />
                </el-tooltip>
              </div>
            </div>
          </template>

          <div v-else class="empty-state">
            <el-icon :size="48"><Bell /></el-icon>
            <p>{{ activeTab === 'unread' ? '暂无未读通知' : '暂无通知' }}</p>
          </div>
        </div>

        <div v-if="total > 0" class="notify-pagination">
          <el-pagination
            v-model:current-page="pageNum"
            v-model:page-size="pageSize"
            :total="total"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="loadData"
            @current-change="loadData"
            background
          />
        </div>
      </div>
    </div>

    <el-drawer v-model="detailVisible" title="通知详情" direction="rtl" size="480px">
      <template #header>
        <div class="drawer-header">
          <el-icon :size="20" class="drawer-icon">
            <Bell v-if="currentNotification.type === 1" />
            <InfoFilled v-else />
          </el-icon>
          <span>通知详情</span>
        </div>
      </template>

      <div class="detail-card">
        <div class="detail-title">{{ currentNotification.title }}</div>
        <div class="detail-meta">
          <el-tag
            size="small"
            :type="currentNotification.type === 1 ? 'primary' : 'info'"
            effect="plain"
          >
            {{ currentNotification.type === 1 ? '系统消息' : '其他' }}
          </el-tag>
          <span class="meta-dot">·</span>
          <span>{{ currentNotification.isRead === 1 ? '已读' : '未读' }}</span>
          <span class="meta-dot">·</span>
          <span>{{ formatDateTime(currentNotification.createTime) }}</span>
        </div>
        <div class="detail-content" v-html="currentNotification.content"></div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bell, List, Select, InfoFilled, Delete, Star } from '@element-plus/icons-vue'
import {
  getUnreadNotifications,
  getAllNotifications,
  markAsRead,
  deleteNotification,
} from '@/api/notification'

const router = useRouter()

const activeTab = ref('unread')
const notificationList = ref([])
const unreadCount = ref(0)
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const detailVisible = ref(false)
const currentNotification = ref({})

const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.replace('T', ' ').substring(0, 19)
}

const truncateContent = (content) => {
  if (!content) return ''
  const text = content.replace(/<[^>]+>/g, '')
  return text.length > 60 ? text.substring(0, 60) + '...' : text
}

const switchTab = (tab) => {
  activeTab.value = tab
  pageNum.value = 1
  loadData()
}

const loadData = async () => {
  loading.value = true
  const params = { pageNum: pageNum.value, pageSize: pageSize.value }
  try {
    let res
    if (activeTab.value === 'unread') {
      res = await getUnreadNotifications(params)
    } else {
      res = await getAllNotifications(params)
    }
    if (res.code === 200) {
      notificationList.value = res.data.records || []
      total.value = res.data.total || 0
      if (activeTab.value === 'unread') {
        unreadCount.value = res.data.total || 0
      }
    } else {
      ElMessage.error(res.msg || '加载失败')
    }
  } catch {
    ElMessage.error('网络请求失败')
  } finally {
    loading.value = false
  }
}

const markAllRead = async () => {
  try {
    await markAsRead({ all: true })
    ElMessage.success('已全部标为已读')
    unreadCount.value = 0
    loadData()
  } catch {
    ElMessage.error('操作失败')
  }
}

/**
 * 点击通知项
 * <p>
 * 根据通知类型决定行为：
 * <ul>
 *   <li>type=2（评论回复）：跳转到文章详情页评论区</li>
 *   <li>type=3（文章点赞）：跳转到文章详情页</li>
 *   <li>type=1（系统消息）：打开抽屉查看详情</li>
 * </ul>
 * 同时将未读通知标记为已读
 * </p>
 */
const viewDetail = (row) => {
  // 先标记已读
  if (!row.isRead) {
    markAsRead({ id: row.id }).then(() => {
      row.isRead = 1
      unreadCount.value = Math.max(0, unreadCount.value - 1)
    })
  }

  // type=2 评论回复 或 type=3 文章点赞 → 跳转到文章详情页
  if ((row.type === 2 || row.type === 3) && row.articleId) {
    const hash = row.type === 2 ? '#comments' : ''
    router.push({ name: 'ArticleDetail', params: { id: row.articleId }, hash })
    return
  }

  // type=1 系统消息 → 打开抽屉查看详情
  currentNotification.value = row
  detailVisible.value = true
}

const handleDelete = (id) => {
  ElMessageBox.confirm('确定删除该通知吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deleteNotification(id)
      if (res.code === 200) {
        ElMessage.success('删除成功')
        loadData()
      } else {
        ElMessage.error(res.msg || '删除失败')
      }
    } catch {
      ElMessage.error('请求失败')
    }
  })
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.notification-container {
  padding: 24px;
}

.page-header {
  margin-bottom: 24px;
}
.page-header h2 {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 6px;
}
.page-header p {
  font-size: 14px;
  color: #909399;
}

/* ========== 布局 ========== */
.notify-layout {
  display: flex;
  gap: 24px;
  align-items: flex-start;
}

/* ========== 左侧菜单 ========== */
.notify-sidebar {
  width: 200px;
  flex-shrink: 0;
}

.side-menu {
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  overflow: hidden;
  margin-bottom: 12px;
}

.side-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 18px;
  cursor: pointer;
  color: #606266;
  font-size: 14px;
  transition: all 0.2s;
  border-left: 3px solid transparent;
}
.side-item:hover {
  background: #f5f7fa;
  color: #409eff;
}
.side-item.active {
  background: #ecf5ff;
  color: #409eff;
  font-weight: 600;
  border-left-color: #409eff;
}

.side-badge {
  margin-left: auto;
}
.side-badge :deep(.el-badge__content) {
  font-size: 11px;
}

.side-actions {
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  padding: 12px;
}

.mark-all-btn {
  width: 100%;
  border-radius: 8px;
}

/* ========== 右侧列表 ========== */
.notify-main {
  flex: 1;
  min-width: 0;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  overflow: hidden;
}

.notify-list {
  min-height: 300px;
}

.notify-item {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 16px 20px;
  cursor: pointer;
  transition: background 0.2s;
  border-bottom: 1px solid #f5f5f5;
}
.notify-item:last-child {
  border-bottom: none;
}
.notify-item:hover {
  background: #f9fafc;
}
.notify-item.unread {
  background: #f0f6ff;
  position: relative;
}
.notify-item.unread::before {
  content: '';
  position: absolute;
  left: 0;
  top: 16px;
  bottom: 16px;
  width: 3px;
  background: #409eff;
  border-radius: 0 3px 3px 0;
}

.notify-icon {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 2px;
}
.icon-system {
  background: #ecf5ff;
  color: #409eff;
}
.icon-like {
  background: #fdf6ec;
  color: #e6a23c;
}
.icon-other {
  background: #f4f4f5;
  color: #909399;
}

.notify-body {
  flex: 1;
  min-width: 0;
}

.notify-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 6px;
}

.notify-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.notify-content {
  font-size: 13px;
  color: #909399;
  line-height: 1.5;
  margin-bottom: 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notify-time {
  font-size: 12px;
  color: #c0c4cc;
}

.notify-actions {
  display: flex;
  align-items: center;
  flex-shrink: 0;
  opacity: 0;
  transition: opacity 0.2s;
}
.notify-item:hover .notify-actions {
  opacity: 1;
}

/* 空状态 */
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 80px 20px;
  color: #c0c4cc;
}
.empty-state .el-icon {
  margin-bottom: 12px;
}
.empty-state p {
  font-size: 14px;
}

.notify-pagination {
  padding: 16px 20px;
  border-top: 1px solid #f5f5f5;
}

/* ========== 抽屉详情 ========== */
.drawer-header {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
}
.drawer-icon {
  color: #409eff;
}

.detail-card {
  padding: 4px;
}
.detail-title {
  font-size: 20px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 12px;
  line-height: 1.4;
}
.detail-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #909399;
  font-size: 13px;
  margin-bottom: 24px;
  padding-bottom: 16px;
  border-bottom: 1px solid #ebeef5;
}
.meta-dot {
  color: #dcdfe6;
}
.detail-content {
  font-size: 14px;
  line-height: 1.8;
  color: #303133;
}
.detail-content :deep(img) {
  max-width: 100%;
  border-radius: 8px;
}

/* 响应式 */
@media (max-width: 768px) {
  .notify-layout {
    flex-direction: column;
  }
  .notify-sidebar {
    width: 100%;
  }
  .side-menu {
    display: flex;
  }
  .side-item {
    flex: 1;
    justify-content: center;
    border-left: none;
    border-bottom: 3px solid transparent;
  }
  .side-item.active {
    border-left-color: transparent;
    border-bottom-color: #409eff;
  }
}
</style>