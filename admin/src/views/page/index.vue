<template>
  <div class="page-manage">
    <div class="page-header">
      <div>
        <h2>页面管理</h2>
        <p>管理自定义页面的内容与状态</p>
      </div>
      <el-button
        v-if="userStore.user?.role === 'admin'"
        type="primary"
        size="large"
        @click="handleAdd"
        round
      >
        <el-icon><Plus /></el-icon>
        新增页面
      </el-button>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="8">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ total }}</span>
          <span class="mini-stat-label">页面总数</span>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ enabledCount }}</span>
          <span class="mini-stat-label">已启用</span>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="mini-stat" style="border-left-color: #e6a23c">
          <span class="mini-stat-val">{{ disabledCount }}</span>
          <span class="mini-stat-label">已禁用</span>
        </div>
      </el-col>
    </el-row>

    <el-card class="content-card">
      <div class="search-bar">
        <el-input
          v-model="searchForm.title"
          placeholder="搜索页面标题"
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
        class="page-table"
      >
        <el-table-column label="ID" width="80" align="center">
          <template #default="{ row }">
            <span class="id-badge">{{ row.id }}</span>
          </template>
        </el-table-column>
        <el-table-column label="页面标题" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="title-cell">
              <el-icon color="#409eff" :size="20"><Document /></el-icon>
              <div class="title-info">
                <span class="page-title">{{ row.title }}</span>
                <span class="page-alias" v-if="row.alias">/{{ row.alias }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="模板" width="120" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.template === 'wide' ? 'warning' : 'info'"
              effect="light"
              round
              size="small"
            >
              {{ row.template === 'wide' ? '宽屏' : row.template || '默认' }}
            </el-tag>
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
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">
            <span class="time-cell">{{ formatDateTime(row.updateTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleView(row)">
              <el-icon><Reading /></el-icon>
              详情
            </el-button>
            <template v-if="userStore.user?.role === 'admin'">
              <el-button type="primary" link @click="handleEdit(row)">
                <el-icon><Edit /></el-icon>
                编辑
              </el-button>
              <el-button type="danger" link @click="handleDelete(row)">
                <el-icon><Delete /></el-icon>
              </el-button>
            </template>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><Document /></el-icon>
            <p>暂无页面数据</p>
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

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="800px" destroy-on-close>
      <el-form :model="formData" :rules="formRules" ref="formRef" class="edit-form">
        <el-row :gutter="20">
          <el-col :span="14">
            <el-form-item label="页面标题" prop="title">
              <el-input v-model="formData.title" placeholder="请输入标题" size="large" />
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="别名" prop="alias">
              <el-input v-model="formData.alias" placeholder="URL 友好，如 about" size="large" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="模板">
              <el-select v-model="formData.template" placeholder="请选择模板" clearable size="large" style="width: 100%">
                <el-option label="默认模板" value="default" />
                <el-option label="宽屏模板" value="wide" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="formData.status">
                <el-radio-button :label="1">启用</el-radio-button>
                <el-radio-button :label="0">禁用</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="页面内容" prop="content">
          <div class="editor-wrapper">
            <QuillEditor
              v-model:content="formData.content"
              content-type="html"
              theme="snow"
              toolbar="full"
            />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false" size="large">取消</el-button>
        <el-button type="primary" @click="submitForm" :loading="submitting" size="large">
          {{ formData.id ? '保存修改' : '确认新增' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog title="页面详情" v-model="viewDialogVisible" width="800px" destroy-on-close>
      <div class="page-detail">
        <h2 class="detail-title">{{ viewPage.title }}</h2>
        <div class="detail-meta">
          <el-tag
            :type="viewPage.status === 1 ? 'success' : 'danger'"
            effect="light"
            round
            size="small"
          >
            {{ viewPage.status === 1 ? '启用' : '禁用' }}
          </el-tag>
          <span class="meta-dot">·</span>
          <span>别名：{{ viewPage.alias || '-' }}</span>
          <span class="meta-dot">·</span>
          <span>模板：{{ viewPage.template === 'wide' ? '宽屏' : viewPage.template || '默认' }}</span>
          <span class="meta-dot">·</span>
          <span>{{ formatDateTime(viewPage.updateTime) }}</span>
        </div>
        <div class="detail-content" v-html="viewPage.content"></div>
      </div>
      <template #footer>
        <el-button @click="viewDialogVisible = false" size="large">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh, Edit, Delete, Document, Reading } from '@element-plus/icons-vue'
import { QuillEditor } from '@vueup/vue-quill'
import '@vueup/vue-quill/dist/vue-quill.snow.css'
import { getPagePage, getPageDetail, addPage, updatePage, deletePage } from '@/api/page'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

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
const disabledCount = computed(() => tableData.value.filter(r => r.status === 0).length)

const dialogVisible = ref(false)
const dialogTitle = ref('')
const formData = reactive({
  id: undefined,
  title: '',
  alias: '',
  template: '',
  content: '',
  status: 1,
})
const formRef = ref(null)

const viewDialogVisible = ref(false)
const viewPage = ref({})

const formRules = {
  title: [{ required: true, message: '请输入页面标题', trigger: 'blur' }],
  alias: [{ required: true, message: '请输入别名', trigger: 'blur' }],
  content: [{ required: true, message: '请输入页面内容', trigger: 'blur' }],
}

const formatDateTime = (dateTimeStr) => {
  if (!dateTimeStr) return '-'
  return dateTimeStr.replace('T', ' ').substring(0, 19)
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
    const res = await getPagePage(params)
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
  dialogTitle.value = '新增页面'
  resetForm()
  dialogVisible.value = true
}

const handleEdit = async (row) => {
  dialogTitle.value = '编辑页面'
  try {
    const res = await getPageDetail(row.id)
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
  ElMessageBox.confirm(`确定删除页面「${row.title}」吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deletePage(row.id)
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

const handleView = async (row) => {
  try {
    if (row.content) {
      viewPage.value = row
    } else {
      const res = await getPageDetail(row.id)
      if (res.code === 200) {
        viewPage.value = res.data
      } else {
        ElMessage.error(res.msg || '获取详情失败')
        return
      }
    }
    viewDialogVisible.value = true
  } catch {
    ElMessage.error('请求失败')
  }
}

const resetForm = () => {
  Object.assign(formData, {
    id: undefined,
    title: '',
    alias: '',
    template: '',
    content: '',
    status: 1,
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
      res = await updatePage(formData)
    } else {
      res = await addPage(formData)
    }
    if (res.code === 200) {
      ElMessage.success(formData.id ? '更新成功' : '新增成功')
      dialogVisible.value = false
      loadData()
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
.page-manage {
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
.page-table {
  border-radius: 8px;
  overflow: hidden;
}
.page-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.page-table :deep(.el-table__body tr:hover > td) {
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
  gap: 12px;
}
.title-info {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}
.page-title {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.page-alias {
  font-size: 12px;
  color: #909399;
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
  min-height: 300px;
}

/* ========== 详情弹窗 ========== */
.page-detail {
  max-height: 60vh;
  overflow-y: auto;
  padding: 4px;
}
.detail-title {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  text-align: center;
  margin-bottom: 14px;
  line-height: 1.4;
}
.detail-meta {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #909399;
  font-size: 13px;
  margin-bottom: 24px;
  padding-bottom: 16px;
  border-bottom: 1px solid #ebeef5;
  flex-wrap: wrap;
}
.meta-dot {
  color: #dcdfe6;
}
.detail-content {
  font-size: 15px;
  line-height: 1.8;
  color: #303133;
}
.detail-content :deep(img) {
  max-width: 100%;
  border-radius: 8px;
}
</style>