<template>
  <div class="attachment-manage">
    <div class="page-header">
      <div>
        <h2>附件管理</h2>
        <p>管理上传的文件、图片和视频资源</p>
      </div>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ total }}</span>
          <span class="mini-stat-label">附件总数</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ imageCount }}</span>
          <span class="mini-stat-label">图片</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #e6a23c">
          <span class="mini-stat-val">{{ videoCount }}</span>
          <span class="mini-stat-label">视频</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #909399">
          <span class="mini-stat-val">{{ otherCount }}</span>
          <span class="mini-stat-label">文档/其他</span>
        </div>
      </el-col>
    </el-row>

    <el-card class="content-card">
      <div class="search-bar">
        <el-input
          v-model="searchForm.name"
          placeholder="搜索文件名"
          clearable
          :prefix-icon="Search"
          style="width: 220px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="searchForm.type"
          placeholder="文件类型"
          clearable
          style="width: 120px"
        >
          <el-option label="图片" value="image" />
          <el-option label="视频" value="video" />
          <el-option label="文档" value="file" />
        </el-select>
        <el-button type="primary" @click="handleSearch">
          <el-icon><Search /></el-icon>
          搜索
        </el-button>
        <el-button @click="resetSearch">
          <el-icon><Refresh /></el-icon>
          重置
        </el-button>
        <div class="search-actions">
          <el-upload
            action="/api/upload/attachment"
            :headers="uploadHeaders"
            :show-file-list="false"
            :on-success="handleUploadSuccess"
            :before-upload="beforeUpload"
            :multiple="true"
          >
            <el-button type="success">
              <el-icon><Upload /></el-icon>
              上传文件
            </el-button>
          </el-upload>
        </div>
      </div>

      <el-table
        :data="tableData"
        row-key="id"
        stripe
        v-loading="loading"
        class="attachment-table"
      >
        <el-table-column label="预览" width="90" align="center">
          <template #default="{ row }">
            <div v-if="row.type === 'image'" class="preview-img">
              <el-image
                :src="row.url"
                :preview-src-list="[row.url]"
                fit="cover"
                style="width: 48px; height: 48px"
              />
            </div>
            <div v-else-if="row.type === 'video'" class="preview-icon preview-icon-video">
              <el-icon :size="24"><VideoCamera /></el-icon>
            </div>
            <div v-else class="preview-icon preview-icon-file">
              <el-icon :size="24"><Document /></el-icon>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="文件名" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="file-name-cell">
              <span class="file-name">{{ row.name }}</span>
              <span class="file-ext" v-if="row.extension">.{{ row.extension }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.type === 'image' ? 'success' : row.type === 'video' ? 'warning' : 'info'"
              effect="light"
              round
              size="small"
            >
              {{ row.type === 'image' ? '图片' : row.type === 'video' ? '视频' : '文件' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="大小" width="120" align="center">
          <template #default="{ row }">
            <span class="size-cell">{{ formatFileSize(row.size) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="username" label="上传者" width="120" align="center">
          <template #default="{ row }">
            <div class="uploader-cell">
              <el-icon :size="14"><User /></el-icon>
              <span>{{ row.username || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="上传时间" width="170">
          <template #default="{ row }">
            <span class="time-cell">{{ formatDateTime(row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleDownload(row)">
              <el-icon><Download /></el-icon>
              下载
            </el-button>
            <el-button type="success" link @click="handleCopyLink(row)">
              <el-icon><Link /></el-icon>
              复制
            </el-button>
            <el-button type="danger" link @click="handleDelete(row)">
              <el-icon><Delete /></el-icon>
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><Folder /></el-icon>
            <p>暂无附件数据</p>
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { VideoCamera, Document, Search, Refresh, Upload, Download, Delete, User, Link, Folder } from '@element-plus/icons-vue'
import { getAttachmentPage, deleteAttachment } from '@/api/attachment'
import { getToken } from '@/utils/token'

const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

const searchForm = reactive({
  name: '',
  type: null,
})

const imageCount = computed(() => tableData.value.filter(r => r.type === 'image').length)
const videoCount = computed(() => tableData.value.filter(r => r.type === 'video').length)
const otherCount = computed(() => tableData.value.filter(r => r.type !== 'image' && r.type !== 'video').length)

const formatDateTime = (dateTimeStr) => {
  if (!dateTimeStr) return '-'
  return dateTimeStr.replace('T', ' ').substring(0, 19)
}

const uploadHeaders = computed(() => ({
  Authorization: `Bearer ${getToken()}`,
}))

const loadData = async () => {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      name: searchForm.name || undefined,
      type: searchForm.type || undefined,
    }
    const res = await getAttachmentPage(params)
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
  searchForm.name = ''
  searchForm.type = null
  handleSearch()
}

const handleCurrentChange = () => loadData()
const handleSizeChange = () => {
  pageNum.value = 1
  loadData()
}

const beforeUpload = (file) => {
  const isLt10M = file.size / 1024 / 1024 < 10
  if (!isLt10M) {
    ElMessage.error('文件大小不能超过 10MB')
    return false
  }
  return true
}

const handleUploadSuccess = (response) => {
  if (response.code === 200) {
    ElMessage.success('上传成功')
    loadData()
  } else {
    ElMessage.error(response.msg || '上传失败')
  }
}

const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除附件「${row.name}」吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deleteAttachment(row.id)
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

const handleDownload = (row) => {
  window.open(row.url, '_blank')
}

const handleCopyLink = (row) => {
  navigator.clipboard.writeText(row.url)
  ElMessage.success('链接已复制到剪贴板')
}

const formatFileSize = (bytes) => {
  if (!bytes) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(2) + ' KB'
  return (bytes / (1024 * 1024)).toFixed(2) + ' MB'
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.attachment-manage {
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
.attachment-table {
  border-radius: 8px;
  overflow: hidden;
}
.attachment-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.attachment-table :deep(.el-table__body tr:hover > td) {
  background-color: #f5f7fa !important;
}

.preview-img {
  width: 48px;
  height: 48px;
  border-radius: 8px;
  overflow: hidden;
  display: inline-block;
}

.preview-icon {
  width: 48px;
  height: 48px;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.preview-icon-video {
  background: #fdf6ec;
  color: #e6a23c;
}
.preview-icon-file {
  background: #f4f4f5;
  color: #909399;
}

.file-name-cell {
  display: flex;
  align-items: baseline;
  gap: 2px;
}
.file-name {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.file-ext {
  font-size: 12px;
  color: #c0c4cc;
  flex-shrink: 0;
}

.size-cell {
  font-size: 13px;
  color: #606266;
  font-weight: 500;
}

.uploader-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #606266;
  font-size: 14px;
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
</style>