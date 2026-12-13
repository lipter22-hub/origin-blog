<script setup>
/**
 * 系列管理页面 — 管理端
 * 提供系列的 CRUD、文章归属管理功能
 */
import { ref, onMounted, reactive, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh, Edit, Delete, Document, FolderOpened, Picture } from '@element-plus/icons-vue'
import { getToken } from '@/utils/token'
import {
  getSeriesPage,
  getSeriesDetail,
  createSeries,
  updateSeries,
  deleteSeries,
  removeArticleFromSeries,
} from '@/api/series'

/** 查询参数 */
const searchForm = reactive({ keyword: '' })
/** 表格数据 */
const tableData = ref([])
/** 表格加载 */
const loading = ref(false)
/** 分页 */
const pagination = reactive({ current: 1, size: 10, total: 0 })

/** 弹窗控制 */
const dialogVisible = ref(false)
const dialogTitle = ref('')
const isEdit = ref(false)
const formRef = ref(null)
const form = reactive({ id: null, title: '', description: '', cover: '', sort: 0 })

/** 文章管理弹窗 */
const articleDialogVisible = ref(false)
const currentSeriesId = ref(null)
const currentSeriesTitle = ref('')
const seriesArticles = ref([])
const articlesLoading = ref(false)

/** 上传请求头（携带 JWT Token） */
const uploadHeaders = computed(() => ({
  Authorization: `Bearer ${getToken()}`,
}))

/** 封面上传成功回调 */
const handleCoverSuccess = (response) => {
  if (response.code === 200) {
    form.cover = response.data.url
    ElMessage.success('封面上传成功')
  } else {
    ElMessage.error(response.msg || '上传失败')
  }
}

/** 封面上传前校验 */
const beforeImageUpload = (file) => {
  const isImage = file.type.startsWith('image/')
  const isLt2M = file.size / 1024 / 1024 < 2
  if (!isImage) { ElMessage.error('只能上传图片文件!'); return false }
  if (!isLt2M) { ElMessage.error('图片大小不能超过 2MB!'); return false }
  return true
}

/** 表单校验规则 */
const rules = {
  title: [{ required: true, message: '请输入系列名称', trigger: 'blur' }],
}

/** 加载系列分页列表 */
async function loadData() {
  loading.value = true
  try {
    const res = await getSeriesPage({
      keyword: searchForm.keyword,
      pageNum: pagination.current,
      pageSize: pagination.size,
    })
    if (res.data) {
      tableData.value = res.data.records || []
      pagination.total = res.data.total || 0
    }
  } catch { /* */ } finally {
    loading.value = false
  }
}

/** 搜索 */
function handleSearch() {
  pagination.current = 1
  loadData()
}

/** 重置 */
function resetSearch() {
  searchForm.keyword = ''
  handleSearch()
}

/** 分页变化 */
function handlePageChange(page) {
  pagination.current = page
  loadData()
}

/** 打开新增弹窗 */
function handleAdd() {
  dialogTitle.value = '新增系列'
  isEdit.value = false
  form.id = null
  form.title = ''
  form.description = ''
  form.cover = ''
  form.sort = 0
  dialogVisible.value = true
}

/** 打开编辑弹窗 */
function handleEdit(row) {
  dialogTitle.value = '编辑系列'
  isEdit.value = true
  form.id = row.id
  form.title = row.title
  form.description = row.description || ''
  form.cover = row.cover || ''
  form.sort = row.sort || 0
  dialogVisible.value = true
}

/** 提交表单 */
async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const data = {
    title: form.title,
    description: form.description || null,
    cover: form.cover || null,
    sort: form.sort || 0,
  }

  try {
    if (isEdit.value) {
      await updateSeries(form.id, data)
      ElMessage.success('更新成功')
    } else {
      await createSeries(data)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    loadData()
  } catch { /* */ }
}

/** 删除系列 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `确定要删除系列「${row.title}」吗？系列下的文章关联将被清除，但文章本身不受影响。`,
      '确认删除',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
    await deleteSeries(row.id)
    ElMessage.success('已删除')
    loadData()
  } catch { /* 取消 */ }
}

/** 打开文章管理弹窗 */
async function handleManageArticles(row) {
  currentSeriesId.value = row.id
  currentSeriesTitle.value = row.title
  articlesLoading.value = true
  articleDialogVisible.value = true
  try {
    const res = await getSeriesDetail(row.id)
    seriesArticles.value = res.data?.articles || []
  } catch { /* */ } finally {
    articlesLoading.value = false
  }
}

/** 从系列中移除文章 */
async function handleRemoveArticle(article) {
  try {
    await ElMessageBox.confirm(
      `确定从系列中移除「${article.title}」？`,
      '确认移除',
      { confirmButtonText: '移除', cancelButtonText: '取消', type: 'warning' },
    )
    await removeArticleFromSeries(currentSeriesId.value, article.id)
    ElMessage.success('已移除')
    // 刷新文章列表
    const res = await getSeriesDetail(currentSeriesId.value)
    seriesArticles.value = res.data?.articles || []
    loadData() // 刷新表格数据（更新 article_count）
  } catch { /* 取消 */ }
}

onMounted(() => loadData())
</script>

<template>
  <div class="series-manage">
    <!-- 页头 -->
    <div class="page-header">
      <div>
        <h2>系列管理</h2>
        <p>管理文章系列/专栏，将多篇文章归入系列方便读者连续阅读</p>
      </div>
      <el-button type="primary" size="large" round @click="handleAdd">
        <el-icon><Plus /></el-icon>新增系列
      </el-button>
    </div>

    <!-- 搜索 + 表格 -->
    <el-card class="content-card">
      <div class="search-bar">
        <el-input
          v-model="searchForm.keyword"
          placeholder="搜索系列名称"
          clearable
          :prefix-icon="Search"
          style="width: 240px"
          @keyup.enter="handleSearch"
        />
        <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon>搜索</el-button>
        <el-button @click="resetSearch"><el-icon><Refresh /></el-icon>重置</el-button>
      </div>

      <el-table :data="tableData" stripe v-loading="loading" class="series-table">
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column prop="title" label="系列名称" min-width="160">
          <template #default="{ row }">
            <span style="font-weight:600;color:#303133">{{ row.title }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="简介" min-width="200" show-overflow-tooltip />
        <el-table-column prop="authorName" label="作者" width="120" align="center" />
        <el-table-column prop="articleCount" label="文章数" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" round>{{ row.articleCount || 0 }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="70" align="center" />
        <el-table-column prop="createTime" label="创建时间" width="170" align="center" />
        <el-table-column label="操作" width="200" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleManageArticles(row)">
              <el-icon><FolderOpened /></el-icon>文章
            </el-button>
            <el-button type="primary" link size="small" @click="handleEdit(row)">
              <el-icon><Edit /></el-icon>编辑
            </el-button>
            <el-button type="danger" link size="small" @click="handleDelete(row)">
              <el-icon><Delete /></el-icon>删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div style="display:flex;justify-content:flex-end;margin-top:16px">
        <el-pagination
          v-model:current-page="pagination.current"
          v-model:page-size="pagination.size"
          :total="pagination.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px" label-position="top">
        <el-form-item label="系列名称" prop="title">
          <el-input v-model="form.title" placeholder="请输入系列名称" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="简介">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            placeholder="系列简介（可选）"
            maxlength="500"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="封面图">
          <el-upload
            class="cover-uploader"
            action="/api/upload/attachment"
            :show-file-list="false"
            :on-success="handleCoverSuccess"
            :before-upload="beforeImageUpload"
            :headers="uploadHeaders"
          >
            <div v-if="form.cover" class="cover-preview">
              <img :src="form.cover" class="cover-img" />
              <div class="cover-mask">
                <el-icon><Edit /></el-icon>
              </div>
            </div>
            <div v-else class="cover-placeholder">
              <el-icon :size="28"><Picture /></el-icon>
              <span>点击上传封面</span>
            </div>
          </el-upload>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="9999" placeholder="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 文章管理弹窗 -->
    <el-dialog v-model="articleDialogVisible" :title="`系列文章 — ${currentSeriesTitle}`" width="600px" destroy-on-close>
      <el-table :data="seriesArticles" stripe v-loading="articlesLoading" max-height="400">
        <el-table-column type="index" label="#" width="50" align="center" />
        <el-table-column prop="title" label="文章标题" min-width="300" show-overflow-tooltip />
        <el-table-column prop="sort" label="排序" width="70" align="center" />
        <el-table-column label="操作" width="90" align="center">
          <template #default="{ row: article }">
            <el-button type="danger" link size="small" @click="handleRemoveArticle(article)">
              移除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="seriesArticles.length === 0 && !articlesLoading" style="text-align:center;padding:40px;color:#909399">
        该系列暂无文章
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.series-manage { padding: 0; }
.page-header {
  display: flex; align-items: center; justify-content: space-between;
  margin-bottom: 20px;
}
.page-header h2 { font-size: 22px; font-weight: 600; color: #303133; margin: 0; }
.page-header p { font-size: 13px; color: #909399; margin: 4px 0 0; }

.content-card { border-radius: 12px; }
.search-bar {
  display: flex; gap: 10px; align-items: center;
  padding-bottom: 18px; margin-bottom: 18px;
  border-bottom: 1px solid #f0f0f0;
}
.series-table :deep(.el-table__header-wrapper) th {
  background: #fafafa; border-bottom: 2px solid #f0f0f0;
}

/* 封面上传 */
.cover-uploader :deep(.el-upload) {
  border: 1px dashed #d9d9d9;
  border-radius: 8px;
  cursor: pointer;
  overflow: hidden;
}
.cover-uploader :deep(.el-upload:hover) {
  border-color: #409eff;
}
.cover-preview {
  position: relative;
  width: 200px;
  height: 120px;
  overflow: hidden;
}
.cover-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.cover-mask {
  position: absolute;
  top: 0; left: 0; right: 0; bottom: 0;
  background: rgba(0,0,0,0.4);
  display: flex; align-items: center; justify-content: center;
  color: #fff;
  font-size: 20px;
  opacity: 0;
  transition: opacity 0.2s;
}
.cover-preview:hover .cover-mask {
  opacity: 1;
}
.cover-placeholder {
  width: 200px;
  height: 120px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #8c939d;
  font-size: 13px;
}
</style>
