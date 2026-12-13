<template>
  <div class="article-manage">
    <div class="page-header">
      <div>
        <h2>文章管理</h2>
        <p>管理系统中的所有文章内容</p>
      </div>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ total }}</span>
          <span class="mini-stat-label">文章总数</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ statusCounts.published }}</span>
          <span class="mini-stat-label">已发布</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #909399">
          <span class="mini-stat-val">{{ statusCounts.draft }}</span>
          <span class="mini-stat-label">草稿</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #f56c6c">
          <span class="mini-stat-val">{{ statusCounts.offShelf }}</span>
          <span class="mini-stat-label">已下架</span>
        </div>
      </el-col>
    </el-row>

    <el-card class="content-card">
      <div class="search-bar">
        <el-input
          v-model="searchForm.title"
          placeholder="搜索文章标题"
          clearable
          :prefix-icon="Search"
          style="width: 200px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="searchForm.categoryId"
          placeholder="文章分类"
          clearable
          style="width: 140px"
        >
          <el-option
            v-for="item in categoryList"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-select
          v-model="searchForm.status"
          placeholder="状态"
          clearable
          style="width: 110px"
        >
          <el-option label="草稿" :value="0" />
          <el-option label="已发布" :value="1" />
          <el-option label="下架" :value="2" />
        </el-select>
        <el-input
          v-model="searchForm.authorName"
          placeholder="作者"
          clearable
          :prefix-icon="User"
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
          <el-button
            v-if="userStore.user?.role === 'admin'"
            type="success"
            @click="openAddDialog"
          >
            <el-icon><Plus /></el-icon>
            新增文章
          </el-button>
        </div>
      </div>

      <el-table
        :data="tableData"
        row-key="id"
        stripe
        v-loading="loading"
        class="article-table"
      >
        <el-table-column label="标题" min-width="260" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="title-cell">
              <div class="cover-thumb" v-if="row.cover">
                <img :src="row.cover" />
              </div>
              <div class="title-info">
                <span class="article-title">{{ row.title }}</span>
                <span class="article-sub" v-if="row.categoryName">{{ row.categoryName }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="authorName" label="作者" width="120">
          <template #default="{ row }">
            <div class="author-cell">
              <el-icon :size="14"><User /></el-icon>
              <span>{{ row.authorName || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="views" label="阅读量" width="110" align="center">
          <template #default="{ row }">
            <div class="views-cell">
              <el-icon :size="14"><View /></el-icon>
              <span>{{ row.views || 0 }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="favorites" label="收藏" width="110" align="center">
          <template #default="{ row }">
            <div class="views-cell">
              <el-icon :size="14"><Collection /></el-icon>
              <span>{{ row.favorites || 0 }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.status === 1 ? 'success' : row.status === 0 ? 'info' : 'danger'"
              effect="light"
              round
            >
              {{ row.status === 1 ? '已发布' : row.status === 0 ? '草稿' : '下架' }}
            </el-tag>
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
        <el-table-column label="发布时间" width="170">
          <template #default="{ row }">
            <span class="time-cell">{{ formatDate(row.publishTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleView(row)">
              <el-icon><Reading /></el-icon>
              详情
            </el-button>
            <el-button
              v-if="userStore.user?.role === 'admin'"
              type="primary"
              link
              @click="handleEdit(row)"
            >
              <el-icon><Edit /></el-icon>
              编辑
            </el-button>
            <el-button
              v-if="userStore.user?.role === 'editor' && row.status !== 2"
              type="danger"
              link
              @click="handleOffline(row)"
            >
              <el-icon><CircleClose /></el-icon>
              下架
            </el-button>
            <el-button
              v-if="userStore.user?.role === 'admin'"
              type="danger"
              link
              @click="handleDelete(row)"
            >
              <el-icon><Delete /></el-icon>
              删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><Document /></el-icon>
            <p>暂无文章数据</p>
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

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="900px" destroy-on-close>
      <el-form :model="formData" :rules="formRules" ref="formRef" class="edit-form">
        <el-form-item label="文章标题" prop="title">
          <el-input v-model="formData.title" placeholder="请输入标题" size="large" />
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="分类" prop="categoryId">
              <el-select v-model="formData.categoryId" placeholder="请选择分类" clearable size="large" style="width: 100%">
                <el-option
                  v-for="item in categoryList"
                  :key="item.id"
                  :label="item.name"
                  :value="item.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态">
              <el-radio-group v-model="formData.status">
                <el-radio-button :label="0">草稿</el-radio-button>
                <el-radio-button :label="1">发布</el-radio-button>
                <el-radio-button :label="2">下架</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="8" v-if="formData.status === 1">
            <el-form-item label="发布时间">
              <el-date-picker
                v-model="formData.publishTime"
                type="datetime"
                placeholder="选择发布时间"
                value-format="YYYY-MM-DD HH:mm:ss"
                :default-time="new Date(2000, 1, 1, 0, 0, 0)"
                size="large"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="封面">
          <el-upload
            class="cover-uploader"
            action="/api/upload/image"
            :show-file-list="false"
            :on-success="handleCoverSuccess"
            :before-upload="beforeImageUpload"
            :headers="uploadHeaders"
          >
            <div v-if="formData.cover" class="cover-preview">
              <img :src="formData.cover" class="cover" />
              <div class="cover-mask">
                <el-icon><Edit /></el-icon>
              </div>
            </div>
            <div v-else class="cover-placeholder">
              <el-icon :size="32"><Picture /></el-icon>
              <span>上传封面</span>
            </div>
          </el-upload>
          <span class="cover-tip">建议尺寸 800×400，JPG/PNG，不超过 2MB</span>
        </el-form-item>
        <el-form-item label="摘要">
          <el-input
            v-model="formData.summary"
            type="textarea"
            :rows="2"
            placeholder="请输入摘要（选填）"
          />
        </el-form-item>
        <el-form-item label="正文" prop="content">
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
          {{ formData.id ? '保存修改' : '发布文章' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh, Edit, Delete, Document, View, Reading, Picture, User, CircleClose, Collection } from '@element-plus/icons-vue'
import { QuillEditor } from '@vueup/vue-quill'
import '@vueup/vue-quill/dist/vue-quill.snow.css'
import {
  getArticlePage,
  getArticleDetail,
  addArticle,
  updateArticle,
  deleteArticle,
} from '@/api/article'
import { getCategoryList } from '@/api/category'
import { getToken } from '@/utils/token'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const categoryList = ref([])
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const submitting = ref(false)

const searchForm = reactive({
  title: '',
  categoryId: null,
  status: null,
  authorName: '',
})
const dateRange = ref([])

const statusCounts = computed(() => ({
  published: tableData.value.filter(r => r.status === 1).length,
  draft: tableData.value.filter(r => r.status === 0).length,
  offShelf: tableData.value.filter(r => r.status === 2).length,
}))

const dialogVisible = ref(false)
const dialogTitle = ref('新增文章')
const formData = reactive({
  id: undefined,
  title: '',
  categoryId: null,
  cover: '',
  summary: '',
  content: '',
  status: 0,
  publishTime: '',
})
const formRef = ref(null)

const formRules = {
  title: [{ required: true, message: '请输入文章标题', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择文章分类', trigger: 'change' }],
  content: [{ required: true, message: '请输入文章内容', trigger: 'blur' }],
}

const uploadHeaders = computed(() => ({
  Authorization: `Bearer ${getToken()}`,
}))

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.replace('T', ' ').substring(0, 10)
}

const loadCategories = async () => {
  try {
    const res = await getCategoryList()
    if (res.code === 200) {
      categoryList.value = res.data
    }
  } catch {
    console.error('加载分类失败')
  }
}

const loadData = async () => {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      title: searchForm.title || undefined,
      categoryId: searchForm.categoryId || undefined,
      status: searchForm.status !== null ? searchForm.status : undefined,
      authorName: searchForm.authorName || undefined,
      startTime: dateRange.value?.[0],
      endTime: dateRange.value?.[1],
    }
    const res = await getArticlePage(params)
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
  searchForm.categoryId = null
  searchForm.status = null
  searchForm.authorName = ''
  dateRange.value = []
  handleSearch()
}

const handleCurrentChange = () => loadData()
const handleSizeChange = () => {
  pageNum.value = 1
  loadData()
}

const openAddDialog = () => {
  dialogTitle.value = '新增文章'
  Object.assign(formData, {
    id: undefined,
    title: '',
    categoryId: null,
    cover: '',
    summary: '',
    content: '',
    status: 0,
    publishTime: '',
  })
  dialogVisible.value = true
}

const handleEdit = async (row) => {
  dialogTitle.value = '编辑文章'
  try {
    const res = await getArticleDetail(row.id)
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
  ElMessageBox.confirm(`确定删除文章「${row.title}」吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deleteArticle(row.id)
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

// 审核员下架文章：弹出原因输入框，调用更新接口将 status 改为 2
const handleOffline = async (row) => {
  try {
    const { value: reason } = await ElMessageBox.prompt(
      '请输入下架原因',
      '下架文章',
      {
        confirmButtonText: '确认下架',
        cancelButtonText: '取消',
        inputPlaceholder: '请填写审核原因...',
        inputType: 'textarea'
      }
    )
    if (reason !== undefined) {
      // 调用更新接口，将 status 改为 2（下架），同时传 reason
      const res = await updateArticle({
        id: row.id,
        title: row.title,
        status: 2,
        categoryId: row.categoryId,
        summary: row.summary,
        content: row.content,
        cover: row.cover
      }, reason || '')
      if (res.code === 200) {
        row.status = 2
        ElMessage.success('文章已下架')
        loadData()
      } else {
        ElMessage.error(res.msg || '操作失败')
      }
    }
  } catch (err) {
    // 用户取消弹窗，不做任何操作
  }
}

// 跳转到文章详情页
const handleView = (row) => {
  router.push(`/article/${row.id}`)
}

const handleCoverSuccess = (response) => {
  if (response.code === 200) {
    formData.cover = response.data.url
    ElMessage.success('封面上传成功')
  } else {
    ElMessage.error(response.msg || '上传失败')
  }
}

const beforeImageUpload = (file) => {
  const isImage = file.type.startsWith('image/')
  const isLt2M = file.size / 1024 / 1024 < 2
  if (!isImage) {
    ElMessage.error('只能上传图片文件!')
    return false
  }
  if (!isLt2M) {
    ElMessage.error('图片大小不能超过2MB!')
    return false
  }
  return true
}

const submitForm = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  if (formData.status === 1 && !formData.publishTime) {
    const now = new Date()
    const year = now.getFullYear()
    const month = String(now.getMonth() + 1).padStart(2, '0')
    const day = String(now.getDate()).padStart(2, '0')
    const hours = String(now.getHours()).padStart(2, '0')
    const minutes = String(now.getMinutes()).padStart(2, '0')
    const seconds = String(now.getSeconds()).padStart(2, '0')
    formData.publishTime = `${year}-${month}-${day} ${hours}:${minutes}:${seconds}`
  }

  submitting.value = true
  try {
    let res
    if (formData.id) {
      res = await updateArticle(formData)
    } else {
      res = await addArticle(formData)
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
  loadCategories()
  loadData()
})
</script>

<style scoped>
.article-manage {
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
.article-table {
  border-radius: 8px;
  overflow: hidden;
}
.article-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.article-table :deep(.el-table__body tr:hover > td) {
  background-color: #f5f7fa !important;
}

.title-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}
.cover-thumb {
  width: 42px;
  height: 42px;
  border-radius: 6px;
  overflow: hidden;
  flex-shrink: 0;
  background: #f5f5f5;
}
.cover-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.title-info {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}
.article-title {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.article-sub {
  font-size: 12px;
  color: #909399;
}

.author-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #606266;
  font-size: 14px;
}

.views-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #909399;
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

/* ========== 编辑弹窗 ========== */
.edit-form :deep(.el-form-item__label) {
  font-weight: 600;
}

.cover-uploader {
  cursor: pointer;
  display: inline-block;
  vertical-align: middle;
}
.cover-preview {
  position: relative;
  width: 160px;
  height: 100px;
  border-radius: 8px;
  overflow: hidden;
}
.cover-preview .cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.cover-mask {
  position: absolute;
  inset: 0;
  background: rgba(0, 0, 0, 0.3);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  opacity: 0;
  transition: opacity 0.3s;
}
.cover-preview:hover .cover-mask {
  opacity: 1;
}
.cover-placeholder {
  width: 160px;
  height: 100px;
  border: 2px dashed #dcdfe6;
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: #909399;
  font-size: 13px;
  transition: all 0.3s;
}
.cover-placeholder:hover {
  border-color: #409eff;
  color: #409eff;
}
.cover-tip {
  font-size: 12px;
  color: #909399;
  margin-left: 12px;
  vertical-align: middle;
}

.editor-wrapper {
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  overflow: hidden;
}
.editor-wrapper :deep(.ql-editor) {
  min-height: 240px;
}
</style>