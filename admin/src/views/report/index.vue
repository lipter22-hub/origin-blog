<script setup>
/**
 * 举报管理页 — 管理员审核处理用户举报
 */
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getReportPage, handleReport } from '@/api/report'

const router = useRouter()

/** 举报列表 */
const tableData = ref([])
/** 加载中 */
const loading = ref(false)
/** 总数 */
const total = ref(0)
/** 当前页 */
const pageNum = ref(1)
/** 每页条数 */
const pageSize = ref(10)
/** 状态筛选 */
const statusFilter = ref(null)

/** 处理弹窗 */
const dialogVisible = ref(false)
const currentReport = ref(null)
const handleStatus = ref(null)
const handleResult = ref('')

/** 加载列表 */
async function loadData() {
  loading.value = true
  try {
    const res = await getReportPage({ pageNum: pageNum.value, pageSize: pageSize.value, status: statusFilter.value })
    if (res.data) {
      tableData.value = res.data.records || []
      total.value = res.data.total || 0
    }
  } catch { /* */ } finally {
    loading.value = false
  }
}

/** 搜索 */
function handleSearch() { pageNum.value = 1; loadData() }

/** 翻页 */
function handlePageChange(p) { pageNum.value = p; loadData() }

/** 打开处理弹窗 */
function openHandleDialog(row) {
  currentReport.value = row
  handleStatus.value = null
  handleResult.value = ''
  dialogVisible.value = true
}

/** 确认处理 */
async function confirmHandle() {
  if (!handleStatus.value) { ElMessage.warning('请选择处理结果'); return }
  try {
    await handleReport(currentReport.value.id, { status: handleStatus.value, handleResult: handleResult.value })
    ElMessage.success('处理完成')
    dialogVisible.value = false
    loadData()
  } catch { /* */ }
}

/** 状态标签 */
function getStatusTag(status) {
  if (status === 0) return { text: '待处理', type: 'danger' }
  if (status === 1) return { text: '已处理', type: 'success' }
  if (status === 2) return { text: '已驳回', type: 'info' }
  return { text: '未知', type: '' }
}

/** 查看被举报的目标：文章→详情页，评论→暂不支持 */
function viewTarget(row) {
  if (row.targetType === 'ARTICLE') {
    router.push(`/article/${row.targetId}`)
  } else {
    ElMessage.info('评论举报暂不支持直接跳转')
  }
}

function formatTime(t) {
  if (!t) return ''
  return t.replace('T', ' ').substring(0, 19)
}

onMounted(() => loadData())
</script>

<template>
  <div class="report-manage">
    <!-- 页头 -->
    <div class="page-header">
      <div>
        <h2>举报管理</h2>
        <p>审核处理用户提交的内容举报</p>
      </div>
    </div>

    <!-- 搜索 + 表格 -->
    <el-card class="content-card">
      <div class="search-bar">
        <el-select v-model="statusFilter" placeholder="处理状态" clearable style="width:130px" @change="handleSearch">
          <el-option label="待处理" :value="0" />
          <el-option label="已处理" :value="1" />
          <el-option label="已驳回" :value="2" />
        </el-select>
        <el-button type="primary" @click="handleSearch">搜索</el-button>
        <el-button @click="statusFilter = null; handleSearch()">重置</el-button>
      </div>

      <el-table :data="tableData" stripe v-loading="loading">
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column prop="reporterId" label="举报人ID" width="90" align="center" />
        <el-table-column label="目标类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.targetType === 'ARTICLE' ? 'primary' : 'warning'" size="small" effect="plain">
              {{ row.targetType === 'ARTICLE' ? '文章' : '评论' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="目标ID" width="100" align="center">
          <template #default="{ row }">
            <el-button
              v-if="row.targetType === 'ARTICLE'"
              type="primary" size="small" link
              @click="viewTarget(row)"
            >{{ row.targetId }}</el-button>
            <span v-else>{{ row.targetId }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="举报原因" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="getStatusTag(row.status).type" size="small">
              {{ getStatusTag(row.status).text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="handleResult" label="处理结果" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.handleResult || '-' }}</template>
        </el-table-column>
        <el-table-column label="举报时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 0"
              type="primary" size="small" link
              @click="openHandleDialog(row)"
            >处理</el-button>
            <span v-else class="handled-text">已处理</span>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-if="total > 0"
        style="margin-top:16px;justify-content:flex-end"
        background
        layout="total, prev, pager, next"
        :total="total"
        :page-size="pageSize"
        v-model:current-page="pageNum"
        @current-change="handlePageChange"
      />
    </el-card>

    <!-- 处理弹窗 -->
    <el-dialog v-model="dialogVisible" title="处理举报" width="440px">
      <div class="handle-form">
        <p class="handle-info">举报原因：{{ currentReport?.reason }}</p>
        <p class="handle-label">处理结果</p>
        <el-select v-model="handleStatus" placeholder="请选择" style="width:100%">
          <el-option label="已处理（通过）" :value="1" />
          <el-option label="驳回" :value="2" />
        </el-select>
        <p class="handle-label" style="margin-top:16px">处理备注</p>
        <el-input v-model="handleResult" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="处理备注..." />
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmHandle">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.report-manage { padding: 20px; }
.page-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px; }
.page-header h2 { font-size: 22px; font-weight: 600; color: #303133; margin: 0; }
.page-header p { font-size: 13px; color: #909399; margin: 4px 0 0; }
.content-card { border-radius: 12px; }
.search-bar { display: flex; gap: 10px; padding-bottom: 18px; border-bottom: 1px solid #f0f0f0; margin-bottom: 16px; }
.handled-text { font-size: 12px; color: #c0c4cc; }
.handle-label { font-size: 13px; color: #606266; margin: 0 0 6px; }
.handle-info { font-size: 13px; color: #909399; margin: 0 0 16px; padding: 8px 12px; background: #f5f7fa; border-radius: 6px; }
</style>
