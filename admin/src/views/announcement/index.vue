<template>
  <div class="announcement-manage">
    <div class="page-header">
      <div>
        <h2>公告管理</h2>
        <p>发布和管理系统公告信息</p>
      </div>
      <el-button type="primary" size="large" @click="handleAdd" round>
        <el-icon><Plus /></el-icon>
        新增公告
      </el-button>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ total }}</span>
          <span class="mini-stat-label">公告总数</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ enabledCount }}</span>
          <span class="mini-stat-label">已启用</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #e6a23c">
          <span class="mini-stat-val">{{ topCount }}</span>
          <span class="mini-stat-label">已置顶</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #909399">
          <span class="mini-stat-val">{{ pushedCount }}</span>
          <span class="mini-stat-label">已推送</span>
        </div>
      </el-col>
    </el-row>

    <el-card class="content-card">
      <div class="search-bar">
        <el-input
          v-model="searchForm.title"
          placeholder="搜索公告标题"
          clearable
          :prefix-icon="Search"
          style="width: 220px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="searchForm.status"
          placeholder="状态"
          clearable
          style="width: 110px"
        >
          <el-option label="启用" :value="1" />
          <el-option label="禁用" :value="0" />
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
        class="announce-table"
      >
        <el-table-column label="ID" width="80" align="center">
          <template #default="{ row }">
            <span class="id-badge">{{ row.id }}</span>
          </template>
        </el-table-column>
        <el-table-column label="公告标题" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="title-cell">
              <el-icon v-if="row.isTop === 1" color="#e6a23c" :size="18">
                <Pointer />
              </el-icon>
              <span class="announce-title">{{ row.title }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.status === 1 ? 'success' : 'danger'"
              effect="light"
              round
            >
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="置顶" width="80" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.isTop === 1 ? 'warning' : 'info'"
              effect="light"
              round
              size="small"
            >
              {{ row.isTop === 1 ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="推送" width="100" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.isPushed === 1 ? 'success' : 'info'"
              effect="light"
              round
              size="small"
            >
              {{ row.isPushed === 1 ? '已推送' : '未推送' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">
            <span class="time-cell">{{ formatDate(row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="310" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">
              <el-icon><Edit /></el-icon>
              编辑
            </el-button>
            <el-button
              :type="row.isTop === 1 ? 'warning' : 'info'"
              link
              @click="handleToggleTop(row)"
            >
              <el-icon><Pointer /></el-icon>
              {{ row.isTop === 1 ? '取消' : '置顶' }}
            </el-button>
            <el-button
              v-if="row.isPushed !== 1"
              type="success"
              link
              @click="handlePush(row)"
            >
              <el-icon><Promotion /></el-icon>
              推送
            </el-button>
            <el-button type="danger" link @click="handleDelete(row)">
              <el-icon><Delete /></el-icon>
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><Bell /></el-icon>
            <p>暂无公告数据</p>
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

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="760px" destroy-on-close>
      <el-form :model="formData" :rules="formRules" ref="formRef" class="edit-form">
        <el-form-item label="公告标题" prop="title">
          <el-input v-model="formData.title" placeholder="请输入标题" size="large" />
        </el-form-item>
        <el-form-item label="公告内容" prop="content">
          <div class="editor-wrapper">
            <QuillEditor
              v-model:content="formData.content"
              content-type="html"
              theme="snow"
              toolbar="full"
            />
          </div>
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="状态">
              <el-radio-group v-model="formData.status">
                <el-radio-button :label="1">启用</el-radio-button>
                <el-radio-button :label="0">禁用</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="置顶">
              <el-switch
                v-model="formData.isTop"
                :active-value="1"
                :inactive-value="0"
                inline-prompt
                active-text="是"
                inactive-text="否"
                size="large"
              />
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="推送通知">
              <el-checkbox v-model="formData.pushToAll" size="large">
                发布后推送给所有用户
              </el-checkbox>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false" size="large">取消</el-button>
        <el-button type="primary" @click="submitForm" :loading="submitting" size="large">
          {{ formData.id ? '保存修改' : '发布公告' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh, Edit, Delete, Pointer, Bell, Promotion } from '@element-plus/icons-vue'
import { QuillEditor } from '@vueup/vue-quill'
import '@vueup/vue-quill/dist/vue-quill.snow.css'
import {
  getAnnouncementPage,
  getAnnouncementDetail,
  addAnnouncement,
  updateAnnouncement,
  deleteAnnouncement,
  pushAnnouncementToAll,
  toggleAnnouncementTop,
} from '@/api/announcement'

const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const submitting = ref(false)

const searchForm = reactive({
  title: '',
  status: null,
})

const enabledCount = computed(() => tableData.value.filter(r => r.status === 1).length)
const topCount = computed(() => tableData.value.filter(r => r.isTop === 1).length)
const pushedCount = computed(() => tableData.value.filter(r => r.isPushed === 1).length)

const dialogVisible = ref(false)
const dialogTitle = ref('')
const formData = reactive({
  id: undefined,
  title: '',
  content: '',
  status: 1,
  isTop: 0,
  pushToAll: false,
})
const formRef = ref(null)

const formRules = {
  title: [{ required: true, message: '请输入公告标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入公告内容', trigger: 'blur' }],
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.replace('T', ' ').substring(0, 10)
}

const loadData = async () => {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      title: searchForm.title || undefined,
      status: searchForm.status !== null ? searchForm.status : undefined,
    }
    const res = await getAnnouncementPage(params)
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
  searchForm.title = ''
  searchForm.status = null
  handleSearch()
}

const handleCurrentChange = () => loadData()
const handleSizeChange = () => {
  pageNum.value = 1
  loadData()
}

const handleAdd = () => {
  dialogTitle.value = '新增公告'
  resetForm()
  dialogVisible.value = true
}

const handleEdit = async (row) => {
  dialogTitle.value = '编辑公告'
  try {
    const res = await getAnnouncementDetail(row.id)
    if (res.code === 200) {
      Object.assign(formData, res.data)
      dialogVisible.value = true
    } else {
      ElMessage.error(res.msg || '获取详情失败')
    }
  } catch {
    ElMessage.error('请求失败')
  }
}

const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除公告「${row.title}」吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deleteAnnouncement(row.id)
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

const handlePush = async (row) => {
  try {
    await pushAnnouncementToAll(row.id)
    ElMessage.success('推送任务已启动')
    loadData()
  } catch {
    ElMessage.error('推送失败')
  }
}

// 切换公告置顶状态
const handleToggleTop = async (row) => {
  try {
    const res = await toggleAnnouncementTop(row.id)
    if (res.code === 200) {
      row.isTop = res.data
      ElMessage.success(row.isTop === 1 ? '已置顶' : '已取消置顶')
      loadData()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch {
    ElMessage.error('请求失败')
  }
}

const resetForm = () => {
  Object.assign(formData, {
    id: undefined,
    title: '',
    content: '',
    status: 1,
    isTop: 0,
    pushToAll: false,
  })
}

const submitForm = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    let res
    if (formData.id) {
      res = await updateAnnouncement(formData)
    } else {
      res = await addAnnouncement(formData)
    }
    if (res.code === 200) {
      const savedId = formData.id || (res.data && res.data.id)
      ElMessage.success(formData.id ? '更新成功' : '新增成功')
      dialogVisible.value = false
      loadData()
      if (formData.pushToAll && savedId) {
        await pushAnnouncementToAll(savedId)
        ElMessage.success('推送任务已启动，所有用户将收到通知')
      }
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch {
    ElMessage.error('请求失败')
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.announcement-manage {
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

/* ========== 表格 ========== */
.announce-table {
  border-radius: 8px;
  overflow: hidden;
}
.announce-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.announce-table :deep(.el-table__body tr:hover > td) {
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

.title-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.announce-title {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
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

/* ========== 编辑弹窗 ========== */
.edit-form :deep(.el-form-item__label) {
  font-weight: 600;
}

.editor-wrapper {
  width: 100%;
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  overflow: hidden;
}
.editor-wrapper :deep(.ql-editor) {
  min-height: 280px;
}
</style>