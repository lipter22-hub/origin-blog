<template>
  <div class="category-manage">
    <div class="page-header">
      <div>
        <h2>分类管理</h2>
        <p>管理文章的分类体系，支持多级嵌套</p>
      </div>
      <el-button type="primary" size="large" @click="handleAdd" round>
        <el-icon><Plus /></el-icon>
        新增分类
      </el-button>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="8">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ allCount }}</span>
          <span class="mini-stat-label">全部分类</span>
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
          v-model="searchForm.name"
          placeholder="搜索分类名称"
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
        class="category-table"
        :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
        :row-class-name="getRowClassName"
        default-expand-all
      >
        <el-table-column label="分类名称" min-width="240">
          <template #default="{ row }">
            <div class="cat-name-cell" :style="{ paddingLeft: (rowDepths.get(row.id) || 0) * 24 + 'px' }">
              <el-tag
                v-if="row.children && row.children.length > 0"
                type="primary"
                effect="plain"
                size="small"
                class="child-count"
              >
                {{ countAllChildren(row) }} 项
              </el-tag>
              <el-icon
                v-if="!row.children || row.children.length === 0"
                color="#409eff"
                :size="18"
              >
                <Collection />
              </el-icon>
              <el-icon v-else color="#e6a23c" :size="18">
                <Folder />
              </el-icon>
              <span class="cat-name">{{ row.name }}</span>
              <span class="cat-alias" v-if="row.alias">{{ row.alias }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="desc-text">{{ row.description || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="90" align="center">
          <template #default="{ row }">
            <span class="sort-badge">{{ row.sort || 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              v-model="row.status"
              :active-value="1"
              :inactive-value="0"
              inline-prompt
              active-text="启用"
              inactive-text="禁用"
              @change="handleStatusChange(row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">
              <el-icon><Edit /></el-icon>
              编辑
            </el-button>
            <el-button type="success" link @click="handleAddSub(row)">
              <el-icon><Plus /></el-icon>
              子分类
            </el-button>
            <el-button type="danger" link @click="handleDelete(row)">
              <el-icon><Delete /></el-icon>
              删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><Collection /></el-icon>
            <p>暂无分类数据</p>
          </div>
        </template>
      </el-table>
    </el-card>

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="520px" destroy-on-close>
      <el-form :model="formData" :rules="formRules" ref="formRef" class="edit-form">
        <el-form-item label="父级分类">
          <el-tree-select
            v-model="formData.parentId"
            :data="treeOptions"
            :props="{ label: 'name', value: 'id', children: 'children' }"
            placeholder="不选则为顶级分类"
            check-strictly
            clearable
            size="large"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="分类名称" prop="name">
          <el-input v-model="formData.name" placeholder="请输入分类名称" size="large" />
        </el-form-item>
        <el-form-item label="别名">
          <el-input v-model="formData.alias" placeholder="URL 友好的英文别名" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input
            v-model="formData.description"
            type="textarea"
            :rows="2"
            placeholder="请输入描述"
          />
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="排序">
              <el-input-number v-model="formData.sort" :min="0" :max="999" size="large" />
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
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false" size="large">取消</el-button>
        <el-button type="primary" @click="submitForm" :loading="submitting" size="large">
          {{ formData.id ? '保存修改' : '确认新增' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh, Edit, Delete, Collection, Folder } from '@element-plus/icons-vue'
import {
  getCategoryTree,
  getCategoryDetail,
  addCategory,
  updateCategory,
  deleteCategory,
} from '@/api/category'

const tableData = ref([])
const loading = ref(false)
const submitting = ref(false)

const searchForm = reactive({
  name: '',
  status: null,
})

const dialogVisible = ref(false)
const dialogTitle = ref('')
const formData = reactive({
  id: undefined,
  parentId: undefined,
  name: '',
  alias: '',
  description: '',
  sort: 0,
  status: 1,
})
const formRef = ref(null)
const treeOptions = ref([])
const rowDepths = ref(new Map())

const buildDepthMap = (nodes, depth = 0) => {
  if (!nodes) return
  nodes.forEach((node) => {
    rowDepths.value.set(node.id, depth)
    if (node.children && node.children.length > 0) {
      buildDepthMap(node.children, depth + 1)
    }
  })
}

const getRowClassName = ({ row }) => {
  const depth = rowDepths.value.get(row.id) ?? 0
  if (depth === 0) return 'tree-level-0'
  if (depth === 1) return 'tree-level-1'
  return 'tree-level-2-plus'
}

const formRules = {
  name: [{ required: true, message: '请输入分类名称', trigger: 'blur' }],
}

const countTree = (nodes, filter) => {
  let count = 0
  const walk = (list) => {
    if (!list) return
    list.forEach((node) => {
      if (filter(node)) count++
      walk(node.children)
    })
  }
  walk(nodes)
  return count
}

const allCount = computed(() => countTree(tableData.value, () => true))
const enabledCount = computed(() => countTree(tableData.value, (n) => n.status === 1))
const disabledCount = computed(() => countTree(tableData.value, (n) => n.status === 0))

const countAllChildren = (node) => {
  let count = 0
  const walk = (list) => {
    if (!list) return
    list.forEach((n) => {
      count++
      walk(n.children)
    })
  }
  walk(node.children)
  return count
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getCategoryTree({
      name: searchForm.name || undefined,
      status: searchForm.status !== null ? searchForm.status : undefined,
    })
    if (res.code === 200) {
      tableData.value = res.data
      rowDepths.value = new Map()
      buildDepthMap(res.data)
      await loadTreeOptions()
    } else {
      ElMessage.error(res.msg || '加载失败')
    }
  } catch {
    ElMessage.error('请求失败')
  } finally {
    loading.value = false
  }
}

const loadTreeOptions = async () => {
  try {
    const res = await getCategoryTree({})
    if (res.code === 200) {
      treeOptions.value = cloneTree(res.data)
    }
  } catch {
    console.error('加载分类树失败')
  }
}

const cloneTree = (nodes) => {
  if (!nodes) return []
  return nodes.map((node) => ({
    ...node,
    children: cloneTree(node.children),
  }))
}

const handleSearch = () => {
  loadData()
}

const resetSearch = () => {
  searchForm.name = ''
  searchForm.status = null
  loadData()
}

const handleAdd = () => {
  dialogTitle.value = '新增分类'
  resetForm()
  dialogVisible.value = true
}

const handleAddSub = (parentRow) => {
  dialogTitle.value = '新增子分类'
  resetForm()
  formData.parentId = parentRow.id
  dialogVisible.value = true
}

const handleEdit = async (row) => {
  dialogTitle.value = '编辑分类'
  try {
    const res = await getCategoryDetail(row.id)
    if (res.code === 200) {
      Object.assign(formData, res.data)
      const filterSelf = (nodes) => {
        return nodes
          .filter((node) => node.id !== formData.id)
          .map((node) => ({
            ...node,
            children: filterSelf(node.children || []),
          }))
      }
      treeOptions.value = filterSelf(cloneTree(treeOptions.value))
      dialogVisible.value = true
    } else {
      ElMessage.error(res.msg || '获取详情失败')
    }
  } catch {
    ElMessage.error('请求失败')
  }
}

const handleDelete = (row) => {
  if (row.children && row.children.length > 0) {
    ElMessage.warning('该分类下存在子分类，请先删除子分类')
    return
  }
  ElMessageBox.confirm(`确定删除分类「${row.name}」吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deleteCategory(row.id)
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

const handleStatusChange = async (row) => {
  try {
    const res = await updateCategory({ id: row.id, status: row.status })
    if (res.code !== 200) {
      row.status = row.status === 1 ? 0 : 1
      ElMessage.error(res.msg || '更新状态失败')
    } else {
      ElMessage.success('状态更新成功')
      loadData()
    }
  } catch {
    row.status = row.status === 1 ? 0 : 1
    ElMessage.error('请求失败')
  }
}

const resetForm = () => {
  Object.assign(formData, {
    id: undefined,
    parentId: undefined,
    name: '',
    alias: '',
    description: '',
    sort: 0,
    status: 1,
  })
  loadTreeOptions()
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
      res = await updateCategory(formData)
    } else {
      res = await addCategory(formData)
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
.category-manage {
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
.category-table {
  border-radius: 8px;
  overflow: hidden;
}
.category-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.category-table :deep(.el-table__body tr:hover > td) {
  background-color: #f5f7fa !important;
}

.category-table :deep(tr.tree-level-0) {
  font-weight: 600;
}
.category-table :deep(tr.tree-level-0 td) {
  background-color: #fafbfd !important;
  border-bottom: 1px solid #ebeef5;
}

.category-table :deep(tr.tree-level-0.tree-level-0--striped td) {
  background-color: #f5f6fa !important;
}

.category-table :deep(tr.tree-level-0:hover td) {
  background-color: #eef0f5 !important;
}

.category-table :deep(tr.tree-level-1 td) {
  background-color: #fdfdfd !important;
}
.category-table :deep(tr.tree-level-1.tree-level-1--striped td) {
  background-color: #fbfbfb !important;
}
.category-table :deep(tr.tree-level-1:hover td) {
  background-color: #f5f7fa !important;
}

.category-table :deep(tr.tree-level-2-plus td) {
  background-color: #fff !important;
}
.category-table :deep(tr.tree-level-2-plus:hover td) {
  background-color: #f5f7fa !important;
}

.category-table :deep(tr.tree-level-1 td:first-child),
.category-table :deep(tr.tree-level-2-plus td:first-child) {
  position: relative;
}
.category-table :deep(tr.tree-level-1 td:first-child::after),
.category-table :deep(tr.tree-level-2-plus td:first-child::after) {
  content: '';
  position: absolute;
  left: 14px;
  top: 50%;
  transform: translateY(-50%);
  width: 10px;
  height: 1px;
  background: #c0c4cc;
  border-radius: 1px;
}
.category-table :deep(tr.tree-level-2-plus td:first-child::before) {
  content: '';
  position: absolute;
  left: 8px;
  top: 50%;
  transform: translateY(-50%);
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: #dcdfe6;
}

.cat-name-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.cat-name-cell .el-icon {
  flex-shrink: 0;
}
.cat-name {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
}
.cat-alias {
  font-size: 12px;
  color: #909399;
  background: #f5f7fa;
  padding: 1px 8px;
  border-radius: 4px;
  margin-left: 4px;
}
.child-count {
  flex-shrink: 0;
}

.desc-text {
  font-size: 13px;
  color: #909399;
}

.sort-badge {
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

/* ========== 弹窗 ========== */
.edit-form :deep(.el-form-item__label) {
  font-weight: 600;
}
</style>