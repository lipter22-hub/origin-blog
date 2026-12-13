<template>
  <div class="comment-manage">
    <!-- 页头 -->
    <div class="page-header">
      <div>
        <h2>评论管理</h2>
        <p>管理系统中所有用户的评论内容，可禁用违规评论或删除</p>
      </div>
    </div>

    <!-- 统计卡片 -->
    <el-row :gutter="16" class="stats-row">
      <el-col :span="8">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ total }}</span>
          <span class="mini-stat-label">评论总数</span>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ enabledCount }}</span>
          <span class="mini-stat-label">正常</span>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="mini-stat" style="border-left-color: #f56c6c">
          <span class="mini-stat-val">{{ disabledCount }}</span>
          <span class="mini-stat-label">已禁用</span>
        </div>
      </el-col>
    </el-row>

    <!-- 搜索 + 表格 -->
    <el-card class="content-card">
      <div class="search-bar">
        <el-input
          v-model="searchForm.keyword"
          placeholder="搜索评论内容"
          clearable
          :prefix-icon="Search"
          style="width: 240px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="searchForm.status"
          placeholder="评论状态"
          clearable
          style="width: 120px"
        >
          <el-option label="正常" :value="1" />
          <el-option label="已禁用" :value="0" />
        </el-select>
        <el-button type="primary" @click="handleSearch">
          <el-icon><Search /></el-icon>
          搜索
        </el-button>
        <el-button @click="resetSearch">
          <el-icon><Refresh /></el-icon>
          重置
        </el-button>
      </div>

      <el-table
        :data="tableData"
        row-key="id"
        stripe
        v-loading="loading"
        class="comment-table"
      >
        <el-table-column label="ID" width="80" align="center">
          <template #default="{ row }">
            <span class="id-badge">{{ row.id }}</span>
          </template>
        </el-table-column>
        <el-table-column label="评论内容" min-width="260" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="content-cell">
              <span class="comment-text">{{ row.content }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="所属文章" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="article-title-link">{{ row.articleTitle || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="评论者" width="130">
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="24" :src="row.userAvatar" />
              <span>{{ row.userNickname }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.status === 1 ? 'success' : 'danger'"
              effect="light"
              round
            >
              {{ row.status === 1 ? '正常' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="情感" width="80" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.sentiment === 1" type="success" effect="light" round size="small">👍 正面</el-tag>
            <el-tag v-else-if="row.sentiment === 2" type="danger" effect="light" round size="small">👎 负面</el-tag>
            <el-tag v-else-if="row.sentiment === 0" type="info" effect="light" round size="small">😐 中性</el-tag>
            <span v-else style="color:var(--text-placeholder);font-size:12px">分析中</span>
          </template>
        </el-table-column>
        <el-table-column label="AI 审核" width="90" align="center">
          <template #default="{ row }">
            <el-tag
              v-if="row.aiRisk === 'LOW'"
              type="success"
              effect="plain"
              round
              size="small"
            >低风险</el-tag>
            <el-tag
              v-else-if="row.aiRisk === 'MEDIUM'"
              type="warning"
              effect="plain"
              round
              size="small"
            >中风险</el-tag>
            <el-tag
              v-else-if="row.aiRisk === 'HIGH'"
              type="danger"
              effect="plain"
              round
              size="small"
            >高风险</el-tag>
            <span v-else class="cell-placeholder">-</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">
            <span class="time-cell">{{ row.createTime }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="openDetail(row)">
              <el-icon><View /></el-icon>
              详情
            </el-button>
            <el-button
              :type="row.status === 1 ? 'warning' : 'success'"
              link
              @click="handleToggleStatus(row)"
            >
              <el-icon><Switch /></el-icon>
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
            <el-button type="danger" link @click="handleDelete(row)">
              <el-icon><Delete /></el-icon>
              删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><ChatDotRound /></el-icon>
            <p>暂无评论数据</p>
          </div>
        </template>
      </el-table>

      <div v-if="total > 0" class="table-footer">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
          background
        />
      </div>
    </el-card>

    <!-- 评论详情弹窗 -->
    <el-dialog v-model="detailVisible" title="评论详情" width="620px" destroy-on-close>
      <div class="detail-body" v-if="detailComment">
        <div class="detail-row">
          <span class="detail-label">评论ID</span>
          <span class="detail-value">{{ detailComment.id }}</span>
        </div>
        <div class="detail-row">
          <span class="detail-label">评论者</span>
          <span class="detail-value">
            <el-avatar :size="20" :src="detailComment.userAvatar" />
            {{ detailComment.userNickname }}
          </span>
        </div>
        <div class="detail-row">
          <span class="detail-label">所属文章</span>
          <span class="detail-value">{{ detailComment.articleTitle || '-' }}</span>
        </div>
        <div class="detail-row">
          <span class="detail-label">状态</span>
          <span class="detail-value">
            <el-tag :type="detailComment.status === 1 ? 'success' : 'danger'" effect="light" round size="small">
              {{ detailComment.status === 1 ? '正常' : '禁用' }}
            </el-tag>
          </span>
        </div>
        <div class="detail-row">
          <span class="detail-label">发布时间</span>
          <span class="detail-value">{{ detailComment.createTime }}</span>
        </div>
        <div class="detail-row detail-row-content">
          <span class="detail-label">评论内容</span>
          <div class="detail-content-box">{{ detailComment.content }}</div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Switch, Delete, View, ChatDotRound } from '@element-plus/icons-vue'
import { getCommentPage, toggleCommentStatus, deleteComment } from '@/api/comment'

// 表格数据
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

// 搜索条件
const searchForm = reactive({
  keyword: '',
  status: null
})

// 统计数据
const enabledCount = computed(() => tableData.value.filter(r => r.status === 1).length)
const disabledCount = computed(() => tableData.value.filter(r => r.status === 0).length)

// 评论详情弹窗
const detailVisible = ref(false)
const detailComment = ref(null)

/**
 * 加载评论列表数据
 */
const loadData = async () => {
  loading.value = true
  try {
    const res = await getCommentPage({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: searchForm.keyword || undefined,
      status: searchForm.status
    })
    if (res.code === 200) {
      tableData.value = res.data.records
      total.value = res.data.total
    }
  } finally {
    loading.value = false
  }
}

/**
 * 搜索
 */
const handleSearch = () => {
  pageNum.value = 1
  loadData()
}

/**
 * 重置搜索条件
 */
const resetSearch = () => {
  searchForm.keyword = ''
  searchForm.status = null
  handleSearch()
}

/**
 * 每页条数变化
 */
const handleSizeChange = (val) => {
  pageSize.value = val
  loadData()
}

/**
 * 页码变化
 */
const handleCurrentChange = (val) => {
  pageNum.value = val
  loadData()
}

/**
 * 打开评论详情弹窗
 * @param {Object} row - 当前行数据
 */
const openDetail = (row) => {
  detailComment.value = row
  detailVisible.value = true
}

/**
 * 切换评论启用/禁用状态
 * 弹出审核原因输入框，审核员需填写操作原因
 * @param {Object} row - 当前行数据
 */
const handleToggleStatus = async (row) => {
  const actionLabel = row.status === 1 ? '禁用' : '启用'
  try {
    const { value: reason } = await ElMessageBox.prompt(
      `请输入${actionLabel}原因`,
      `${actionLabel}评论`,
      {
        confirmButtonText: `确认${actionLabel}`,
        cancelButtonText: '取消',
        inputPlaceholder: '请填写审核原因...'
      }
    )
    if (reason !== undefined) {
      const res = await toggleCommentStatus(row.id, reason || '')
      if (res.code === 200) {
        ElMessage.success(row.status === 1 ? '已禁用该评论' : '已启用该评论')
        loadData()
      } else {
        ElMessage.error(res.msg || '操作失败')
      }
    }
  } catch (err) {
    if (err !== 'cancel') {
      // 用户取消弹窗，不做任何操作
    }
  }
}

/**
 * 删除评论
 * 弹出删除确认 + 审核原因输入框
 * @param {Object} row - 当前行数据
 */
const handleDelete = async (row) => {
  try {
    const { value: reason } = await ElMessageBox.prompt(
      '请输入删除原因',
      '删除评论',
      {
        confirmButtonText: '确定删除',
        cancelButtonText: '取消',
        inputPlaceholder: '请填写审核原因...',
        inputType: 'textarea'
      }
    )
    if (reason !== undefined) {
      const res = await deleteComment(row.id, reason || '')
      if (res.code === 200) {
        ElMessage.success('评论已删除')
        loadData()
      } else {
        ElMessage.error(res.msg || '操作失败')
      }
    }
  } catch (err) {
    // 用户取消弹窗，不做任何操作
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.comment-manage {
  padding: 0;
}

/* 页头 */
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}
.page-header h2 {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  margin: 0;
}
.page-header p {
  font-size: 13px;
  color: #909399;
  margin: 4px 0 0;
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

/* 搜索栏 */
.content-card {
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}
.search-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 18px;
  border-bottom: 1px solid #f0f0f0;
  margin-bottom: 18px;
  flex-wrap: wrap;
}

/* 表格 */
.comment-table :deep(.el-table__header th) {
  background: #fafafa;
  border-bottom: 2px solid #f0f0f0;
}

.id-badge {
  display: inline-block;
  background: #f5f7fa;
  border-radius: 6px;
  padding: 2px 8px;
  font-weight: 600;
  font-size: 12px;
  color: #606266;
}

.content-cell {
  max-width: 0;
}
.comment-text {
  font-size: 13px;
  color: #303133;
  line-height: 1.5;
}

.article-title-link {
  font-size: 13px;
  color: #409eff;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #303133;
}

.time-cell {
  font-size: 12px;
  color: #909399;
}

/* 空状态 */
.empty-block {
  text-align: center;
  padding: 40px 0;
  color: #909399;
}
.empty-block p {
  font-size: 14px;
  margin-top: 12px;
}

/* 分页 */
.table-footer {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

/* 评论详情弹窗 */
.detail-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.detail-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}
.detail-label {
  width: 70px;
  flex-shrink: 0;
  font-size: 13px;
  color: #909399;
  line-height: 32px;
}
.detail-value {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  color: #303133;
  word-break: break-all;
}
.detail-row-content {
  flex-direction: column;
  gap: 8px;
}
.detail-content-box {
  background: #f5f7fa;
  border-radius: 8px;
  padding: 14px 16px;
  font-size: 14px;
  color: #303133;
  line-height: 1.8;
  word-break: break-all;
  white-space: pre-wrap;
  max-height: 300px;
  overflow-y: auto;
}
</style>