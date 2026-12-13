<template>
  <div class="log-manage">
    <div class="page-header">
      <div>
        <h2>操作日志</h2>
        <p>跟踪系统操作行为与请求记录</p>
      </div>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ total }}</span>
          <span class="mini-stat-label">日志总数</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ fastCount }}</span>
          <span class="mini-stat-label">快速请求(&lt;500ms)</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #e6a23c">
          <span class="mini-stat-val">{{ slowCount }}</span>
          <span class="mini-stat-label">较慢请求</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #f56c6c">
          <span class="mini-stat-val">{{ verySlowCount }}</span>
          <span class="mini-stat-label">慢请求(&gt;1s)</span>
        </div>
      </el-col>
    </el-row>

    <el-card class="content-card">
      <div class="search-bar">
        <el-input
          v-model="searchForm.username"
          placeholder="用户名"
          clearable
          :prefix-icon="Search"
          style="width: 140px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-input
          v-model="searchForm.module"
          placeholder="操作模块"
          clearable
          :prefix-icon="Search"
          style="width: 140px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-input
          v-model="searchForm.operation"
          placeholder="操作类型"
          clearable
          :prefix-icon="Search"
          style="width: 140px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-date-picker
          v-model="dateRange"
          type="datetimerange"
          range-separator="至"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          value-format="YYYY-MM-DD HH:mm:ss"
          style="width: 340px"
          @change="handleSearch"
        />
        <div class="search-actions">
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="resetSearch">
            <el-icon><Refresh /></el-icon>
            重置
          </el-button>
        </div>
      </div>

      <el-table
        :data="tableData"
        row-key="id"
        stripe
        v-loading="loading"
        class="log-table"
      >
        <el-table-column label="ID" width="80" align="center">
          <template #default="{ row }">
            <span class="id-badge">{{ row.id }}</span>
          </template>
        </el-table-column>
        <el-table-column label="用户" width="120">
          <template #default="{ row }">
            <div class="user-cell">
              <el-icon :size="14"><User /></el-icon>
              <span>{{ row.username || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作模块" width="130">
          <template #default="{ row }">
            <el-tag effect="light" round size="small">{{ row.module || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作类型" width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="operation-text">{{ row.operation || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="请求方法" width="140" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.method === 'GET' ? 'success' : row.method === 'POST' ? 'primary' : row.method === 'PUT' ? 'warning' : 'danger'"
              effect="dark"
              round
              size="small"
            >
              {{ row.method || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="IP地址" width="140">
          <template #default="{ row }">
            <span class="mono-text">{{ row.ip || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="110" align="center">
          <template #default="{ row }">
            <span
              class="cost-badge"
              :class="{
                'cost-fast': row.costTime <= 500,
                'cost-warn': row.costTime > 500 && row.costTime <= 1000,
                'cost-slow': row.costTime > 1000
              }"
            >
              {{ row.costTime }} ms
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作时间" width="170">
          <template #default="{ row }">
            <span class="time-cell">{{ formatDate(row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="参数" width="100" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="showParams(row)">
              <el-icon><Reading /></el-icon>
              查看
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><Document /></el-icon>
            <p>暂无日志数据</p>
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

    <el-dialog title="操作参数详情" v-model="paramsDialogVisible" width="550px">
      <pre class="params-content">{{ currentParams }}</pre>
      <template #footer>
        <el-button @click="paramsDialogVisible = false" size="large">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh, User, Reading, Document } from '@element-plus/icons-vue'
import { getLogPage } from '@/api/log'

const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

const searchForm = reactive({
  username: '',
  module: '',
  operation: '',
})
const dateRange = ref([])

const fastCount = computed(() => tableData.value.filter(r => r.costTime <= 500).length)
const slowCount = computed(() => tableData.value.filter(r => r.costTime > 500 && r.costTime <= 1000).length)
const verySlowCount = computed(() => tableData.value.filter(r => r.costTime > 1000).length)

const paramsDialogVisible = ref(false)
const currentParams = ref('')

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.replace('T', ' ').substring(0, 19)
}

const loadData = async () => {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      username: searchForm.username || undefined,
      module: searchForm.module || undefined,
      operation: searchForm.operation || undefined,
      startTime: dateRange.value?.[0],
      endTime: dateRange.value?.[1],
    }
    const res = await getLogPage(params)
    if (res.code === 200) {
      tableData.value = res.data.records
      total.value = res.data.total
    } else {
      ElMessage.error(res.msg || '加载失败')
    }
  } catch {
    ElMessage.error('请求失败')
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  pageNum.value = 1
  loadData()
}

const resetSearch = () => {
  searchForm.username = ''
  searchForm.module = ''
  searchForm.operation = ''
  dateRange.value = []
  handleSearch()
}

const handleCurrentChange = () => loadData()
const handleSizeChange = () => {
  pageNum.value = 1
  loadData()
}

const showParams = (row) => {
  currentParams.value = row.params || '无参数'
  paramsDialogVisible.value = true
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.log-manage {
  padding: 24px;
}

/* ========== 页头 ========== */
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 20px;
}
.page-header h2 {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
}
.page-header p {
  font-size: 13px;
  color: #909399;
}

/* ========== 统计条 ========== */
.stats-row {
  margin-bottom: 20px;
}

.mini-stat {
  background: #fff;
  border-radius: 10px;
  border-left: 3px solid #409eff;
  padding: 16px 20px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  box-shadow: 0 1px 8px rgba(0, 0, 0, 0.03);
  transition: box-shadow 0.2s;
}
.mini-stat:hover {
  box-shadow: 0 3px 16px rgba(0, 0, 0, 0.06);
}
.mini-stat-val {
  font-size: 24px;
  font-weight: 700;
  color: #303133;
}
.mini-stat-label {
  font-size: 12px;
  color: #909399;
}

/* ========== 内容卡片 ========== */
.content-card {
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}
.content-card :deep(.el-card__body) {
  padding: 20px 24px;
}

.search-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 20px;
  padding-bottom: 18px;
  border-bottom: 1px solid #f0f0f0;
}
.search-actions {
  display: flex;
  gap: 8px;
  margin-left: auto;
}

/* ========== 表格 ========== */
.log-table {
  border-radius: 8px;
  overflow: hidden;
}
.log-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.log-table :deep(.el-table__body tr:hover > td) {
  background-color: #f5f7fa !important;
}

.id-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 28px;
  height: 24px;
  background: #f5f7fa;
  border-radius: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #606266;
  padding: 0 8px;
}

.user-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #606266;
  font-size: 14px;
}

.operation-text {
  font-size: 13px;
  color: #303133;
}

.mono-text {
  font-family: 'Consolas', 'Courier New', monospace;
  font-size: 13px;
  color: #606266;
}

.cost-badge {
  display: inline-block;
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 600;
}
.cost-fast {
  background: #e1f3d8;
  color: #529b2e;
}
.cost-warn {
  background: #faecd8;
  color: #b88230;
}
.cost-slow {
  background: #fde2e2;
  color: #c45656;
}

.time-cell {
  font-size: 13px;
  color: #909399;
}

.empty-block {
  padding: 60px 20px;
  text-align: center;
  color: #c0c4cc;
}
.empty-block .el-icon {
  margin-bottom: 12px;
}
.empty-block p {
  font-size: 14px;
}

.table-footer {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #f0f0f0;
}

/* ========== 参数弹窗 ========== */
.params-content {
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 400px;
  overflow-y: auto;
  background: #f5f7fa;
  padding: 16px;
  border-radius: 10px;
  margin: 0;
  font-size: 13px;
  font-family: 'Consolas', 'Courier New', monospace;
  color: #303133;
  line-height: 1.6;
}
</style>