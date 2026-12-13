<template>
  <div class="my-article">
    <div class="page-header">
      <div>
        <h2>我的文章</h2>
        <p>管理您创作的文章内容</p>
      </div>
      <el-button type="primary" size="large" @click="openAddDialog" round>
        <el-icon><Edit /></el-icon>
        写文章
      </el-button>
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
          <span class="mini-stat-val">{{ publishedCount }}</span>
          <span class="mini-stat-label">已发布</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #909399">
          <span class="mini-stat-val">{{ draftCount }}</span>
          <span class="mini-stat-label">草稿</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #e6a23c">
          <span class="mini-stat-val">{{ totalViews }}</span>
          <span class="mini-stat-label">总阅读量</span>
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
          style="width: 240px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="searchForm.status"
          placeholder="文章状态"
          clearable
          style="width: 130px"
        >
          <el-option label="草稿" :value="0" />
          <el-option label="已发布" :value="1" />
          <el-option label="下架" :value="2" />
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
        class="article-table"
        :row-class-name="getRowClassName"
      >
        <el-table-column width="48" align="center">
          <template #default="{ row }">
            <el-icon v-if="row.userTop == 1" color="#e6a23c" size="20">
              <Pointer />
            </el-icon>
          </template>
        </el-table-column>
        <el-table-column label="标题" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="title-cell">
              <div class="cover-thumb" v-if="row.cover">
                <img :src="row.cover" />
              </div>
              <div class="title-info">
                <span class="article-title">{{ row.title }}</span>
                <span class="article-category" v-if="row.categoryName">{{ row.categoryName }}</span>
              </div>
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
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">
            <span class="time-cell">{{ formatDate(row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="340" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleView(row)">
              <el-icon><Reading /></el-icon>
              查看
            </el-button>
            <el-button type="primary" link @click="handleEdit(row)">
              <el-icon><Edit /></el-icon>
              编辑
            </el-button>
            <div class="views-cell" style="display:inline-flex;align-items:center;gap:4px;margin-left:8px;color:#909399">
              <el-icon :size="14"><Collection /></el-icon>
              <span>{{ row.favorites || 0 }}</span>
            </div>
            <el-button
              :type="row.userTop == 1 ? 'warning' : 'info'"
              link
              @click="handleToggleUserTop(row)"
            >
              <el-icon><Pointer /></el-icon>
              {{ row.userTop == 1 ? '取消' : '置顶' }}
            </el-button>
            <el-button type="danger" link @click="handleDelete(row)">
              <el-icon><Delete /></el-icon>
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><Document /></el-icon>
            <p>还没有文章</p>
            <el-button type="primary" @click="openAddDialog">立即创作</el-button>
          </div>
        </template>
      </el-table>

      <div v-if="total > 0" class="table-footer">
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
    </el-card>

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="760px" destroy-on-close>
      <el-form :model="formData" :rules="formRules" ref="formRef" class="edit-form">
        <el-form-item label="文章标题" prop="title">
          <el-input v-model="formData.title" placeholder="请输入标题" size="large" />
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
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
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="formData.status">
                <el-radio-button :label="0">草稿</el-radio-button>
                <el-radio-button :label="1">发布</el-radio-button>
                <el-radio-button :label="2">下架</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="摘要">
          <el-input
            v-model="formData.summary"
            type="textarea"
            :rows="2"
            placeholder="请输入摘要（选填）"
          />
        </el-form-item>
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
          {{ isEdit ? '保存修改' : '发布文章' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Edit, Search, Refresh, Pointer, Delete, Document, View, Picture, Reading, Collection } from '@element-plus/icons-vue'
import { getCategoryList } from '@/api/category'
import { getToken } from '@/utils/token'
import { QuillEditor } from '@vueup/vue-quill'
import '@vueup/vue-quill/dist/vue-quill.snow.css'
import {
  getMyArticles,
  addMyArticle,
  deleteMyArticle,
  updateMyArticle,
  toggleUserTop,
} from '@/api/my_article'

const categoryList = ref([])
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const router = useRouter()

const searchForm = reactive({
  title: '',
  status: null,
})

const publishedCount = computed(() => tableData.value.filter(r => r.status === 1).length)
const draftCount = computed(() => tableData.value.filter(r => r.status === 0).length)
const totalViews = computed(() => tableData.value.reduce((sum, r) => sum + (r.views || 0), 0))

// 跳转到文章详情页
const handleView = (row) => {
  router.push(`/article/${row.id}`)
}

const handleToggleUserTop = async (row) => {
  try {
    const res = await toggleUserTop(row.id)
    if (res.code === 200) {
      ElMessage.success(row.userTop == 1 ? '已取消个人置顶' : '已个人置顶')
      loadData()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch {
    ElMessage.error('请求失败')
  }
}

const dialogVisible = ref(false)
const dialogTitle = ref('写文章')
const isEdit = ref(false)
const currentId = ref(null)
const formRef = ref(null)
const submitting = ref(false)
const formData = reactive({
  title: '',
  categoryId: null,
  summary: '',
  content: '',
  status: 0,
  cover: '',
})

const formRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入正文', trigger: 'blur' }],
}

const uploadHeaders = computed(() => ({
  Authorization: `Bearer ${getToken()}`,
}))

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.replace('T', ' ').substring(0, 10)
}

const loadCategories = async () => {
  const res = await getCategoryList()
  if (res.code === 200) {
    categoryList.value = res.data
  }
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
    const res = await getMyArticles(params)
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

const openAddDialog = () => {
  isEdit.value = false
  currentId.value = null
  dialogTitle.value = '写文章'
  Object.assign(formData, {
    title: '',
    categoryId: null,
    summary: '',
    content: '',
    status: 0,
    cover: '',
  })
  dialogVisible.value = true
}

const handleEdit = (row) => {
  isEdit.value = true
  currentId.value = row.id
  dialogTitle.value = '编辑文章'
  Object.assign(formData, {
    title: row.title,
    categoryId: row.categoryId,
    summary: row.summary || '',
    content: row.content,
    status: row.status,
    cover: row.cover || '',
  })
  dialogVisible.value = true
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
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    let res
    if (isEdit.value) {
      res = await updateMyArticle({ ...formData, id: currentId.value })
    } else {
      res = await addMyArticle(formData)
    }
    if (res.code === 200) {
      ElMessage.success(isEdit.value ? '修改成功' : '新增成功')
      dialogVisible.value = false
      pageNum.value = 1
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

const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除文章「${row.title}」吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deleteMyArticle(row.id)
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

// 置顶行添加高亮 class
const getRowClassName = ({ row }) => {
  if (row.userTop == 1) {
    return 'row-pinned'
  }
  return ''
}

onMounted(() => {
  loadCategories()
  loadData()
})
</script>

<style scoped>
.my-article {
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
  gap: 12px;
  margin-bottom: 20px;
  padding-bottom: 18px;
  border-bottom: 1px solid #f0f0f0;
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
/* 置顶行高亮，!important 覆盖斑马纹 */
.article-table :deep(tr.row-pinned > td) {
  background-color: #fef7e8 !important;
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

.article-category {
  font-size: 12px;
  color: #909399;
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

/* 空状态 */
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
  margin-bottom: 16px;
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

.editor-wrapper {
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  overflow: hidden;
}
.editor-wrapper :deep(.ql-editor) {
  min-height: 240px;
}
</style>