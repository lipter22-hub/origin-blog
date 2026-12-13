<template>
  <div class="menu-manage">
    <div class="page-header">
      <div>
        <h2>菜单管理</h2>
        <p>管理系统导航菜单与权限配置</p>
      </div>
      <el-button type="primary" size="large" @click="handleAdd" round>
        <el-icon><Plus /></el-icon>
        新增菜单
      </el-button>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ allCount }}</span>
          <span class="mini-stat-label">菜单总数</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #909399">
          <span class="mini-stat-val">{{ dirCount }}</span>
          <span class="mini-stat-label">目录</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ menuItemCount }}</span>
          <span class="mini-stat-label">菜单项</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #e6a23c">
          <span class="mini-stat-val">{{ btnCount }}</span>
          <span class="mini-stat-label">按钮权限</span>
        </div>
      </el-col>
    </el-row>

    <el-card class="content-card">
      <div class="search-bar">
        <el-input
          v-model="searchForm.name"
          placeholder="搜索菜单名称"
          clearable
          :prefix-icon="Search"
          style="width: 200px"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="searchForm.type"
          placeholder="菜单类型"
          clearable
          style="width: 120px"
        >
          <el-option label="目录" :value="0" />
          <el-option label="菜单" :value="1" />
          <el-option label="按钮" :value="2" />
        </el-select>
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
        class="menu-table"
        :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
        :row-class-name="getRowClassName"
        default-expand-all
      >
        <el-table-column label="菜单名称" min-width="240">
          <template #default="{ row }">
            <div class="menu-name-cell" :style="{ paddingLeft: (menuDepths.get(row.id) || 0) * 24 + 'px' }">
              <el-tag
                v-if="row.children && row.children.length > 0"
                type="primary"
                effect="plain"
                size="small"
                class="child-count"
              >
                {{ countAllChildren(row) }} 项
              </el-tag>
              <div class="menu-icon-box" :class="'icon-type-' + row.type">
                <el-icon v-if="row.icon" :size="18"><component :is="getIconComponent(row.icon)" /></el-icon>
                <el-icon v-else :size="18">
                  <Folder v-if="row.type === 0" />
                  <Menu v-else-if="row.type === 1" />
                  <Operation v-else />
                </el-icon>
              </div>
              <div class="menu-info">
                <span class="menu-name">{{ row.name }}</span>
                <span class="menu-path" v-if="row.path">{{ row.path }}</span>
                <span class="menu-perm" v-if="row.permission">{{ row.permission }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.type === 0 ? 'info' : row.type === 1 ? 'success' : 'warning'"
              effect="light"
              round
              size="small"
            >
              {{ row.type === 0 ? '目录' : row.type === 1 ? '菜单' : '按钮' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="component" label="组件路径" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="mono-text" v-if="row.component">{{ row.component }}</span>
            <span class="dash-text" v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="90" align="center">
          <template #default="{ row }">
            <span class="sort-badge">{{ row.sort || 0 }}</span>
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
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">
              <el-icon><Edit /></el-icon>
              编辑
            </el-button>
            <el-button
              v-if="row.type !== 2"
              type="success"
              link
              @click="handleAddSub(row)"
            >
              <el-icon><Plus /></el-icon>
              子菜单
            </el-button>
            <el-button type="danger" link @click="handleDelete(row)">
              <el-icon><Delete /></el-icon>
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><Menu /></el-icon>
            <p>暂无菜单数据</p>
          </div>
        </template>
      </el-table>
    </el-card>

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="600px" destroy-on-close>
      <el-form :model="formData" :rules="formRules" ref="formRef" class="edit-form">
        <el-form-item label="父级菜单">
          <el-tree-select
            v-model="formData.parentId"
            :data="menuTreeOptions"
            :props="{ label: 'name', value: 'id', children: 'children' }"
            placeholder="不选则为顶级菜单"
            check-strictly
            clearable
            size="large"
            style="width: 100%"
          />
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="14">
            <el-form-item label="菜单名称" prop="name">
              <el-input v-model="formData.name" placeholder="请输入菜单名称" size="large" />
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="类型" prop="type">
              <el-radio-group v-model="formData.type" @change="onTypeChange">
                <el-radio-button :label="0">目录</el-radio-button>
                <el-radio-button :label="1">菜单</el-radio-button>
                <el-radio-button :label="2">按钮</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="图标">
          <el-select v-model="formData.icon" placeholder="请选择图标" filterable clearable size="large">
            <el-option
              v-for="icon in iconList"
              :key="icon"
              :label="icon"
              :value="icon"
            >
              <div class="icon-option">
                <el-icon><component :is="getIconComponent(icon)" /></el-icon>
                <span>{{ icon }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-row :gutter="20" v-if="formData.type === 1">
          <el-col :span="12">
            <el-form-item label="路由路径" prop="path">
              <el-input v-model="formData.path" placeholder="例如：/user" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="组件路径" prop="component">
              <el-input v-model="formData.component" placeholder="例如：user/index" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="权限标识" prop="permission" v-if="formData.type === 2">
          <el-input v-model="formData.permission" placeholder="例如：user:add" />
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
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import { Plus, Search, Refresh, Edit, Delete, Folder, Menu as MenuIcon, Operation } from '@element-plus/icons-vue'
import { getMenuTree, getMenuDetail, addMenu, updateMenu, deleteMenu } from '@/api/menu'

const iconList = [
  'Monitor', 'User', 'Setting', 'Folder', 'Document', 'Edit', 'Picture',
  'Menu', 'Avatar', 'Tickets', 'TrendCharts', 'Histogram', 'Bell', 'Lock', 'Plus',
]

const getIconComponent = (iconName) => {
  if (!iconName) return null
  return ElementPlusIconsVue[iconName]
}

const tableData = ref([])
const fullTree = ref([])
const loading = ref(false)
const submitting = ref(false)
const menuDepths = ref(new Map())

const searchForm = reactive({
  name: '',
  type: null,
  status: null,
})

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
const dirCount = computed(() => countTree(tableData.value, (n) => n.type === 0))
const menuItemCount = computed(() => countTree(tableData.value, (n) => n.type === 1))
const btnCount = computed(() => countTree(tableData.value, (n) => n.type === 2))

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

const buildDepthMap = (nodes, depth = 0) => {
  if (!nodes) return
  nodes.forEach((node) => {
    menuDepths.value.set(node.id, depth)
    if (node.children && node.children.length > 0) {
      buildDepthMap(node.children, depth + 1)
    }
  })
}

const getRowClassName = ({ row }) => {
  const depth = menuDepths.value.get(row.id) ?? 0
  if (depth === 0) return 'menu-level-0'
  if (depth === 1) return 'menu-level-1'
  return 'menu-level-2-plus'
}

const dialogVisible = ref(false)
const dialogTitle = ref('')
const formData = reactive({
  id: undefined,
  parentId: undefined,
  name: '',
  type: 0,
  icon: '',
  path: '',
  component: '',
  permission: '',
  sort: 0,
  status: 1,
})
const formRef = ref(null)
const menuTreeOptions = ref([])

const formRules = {
  name: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择菜单类型', trigger: 'change' }],
  path: [{ required: true, message: '请输入路由路径', trigger: 'blur' }],
  component: [{ required: true, message: '请输入组件路径', trigger: 'blur' }],
  permission: [{ required: true, message: '请输入权限标识', trigger: 'blur' }],
}

const cloneTree = (nodes) => {
  if (!nodes) return []
  return nodes.map((node) => ({
    ...node,
    children: cloneTree(node.children),
  }))
}

const loadFullTree = async () => {
  try {
    const res = await getMenuTree({})
    if (res.code === 200) {
      fullTree.value = res.data
      menuTreeOptions.value = cloneTree(res.data)
    } else {
      ElMessage.error(res.msg || '加载完整菜单树失败')
    }
  } catch {
    ElMessage.error('请求失败')
  }
}

const loadTableData = async () => {
  loading.value = true
  try {
    const params = {}
    if (searchForm.name && searchForm.name.trim() !== '') params.name = searchForm.name
    if (searchForm.type !== null && searchForm.type !== undefined) params.type = searchForm.type
    if (searchForm.status !== null && searchForm.status !== undefined) params.status = searchForm.status
    const res = await getMenuTree(params)
    if (res.code === 200) {
      tableData.value = res.data
      menuDepths.value = new Map()
      buildDepthMap(res.data)
    }
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  loadTableData()
}

const resetSearch = () => {
  searchForm.name = ''
  searchForm.type = null
  searchForm.status = null
  loadTableData()
}

const handleAdd = () => {
  dialogTitle.value = '新增菜单'
  resetForm()
  dialogVisible.value = true
}

const handleAddSub = (parentRow) => {
  dialogTitle.value = '新增子菜单'
  resetForm()
  formData.parentId = parentRow.id
  dialogVisible.value = true
}

const handleEdit = async (row) => {
  dialogTitle.value = '编辑菜单'
  try {
    const res = await getMenuDetail(row.id)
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
      menuTreeOptions.value = filterSelf(cloneTree(fullTree.value))
      dialogVisible.value = true
    } else {
      ElMessage.error(res.msg || '获取详情失败')
    }
  } catch {
    ElMessage.error('请求失败')
  }
}

const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除菜单「${row.name}」吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deleteMenu(row.id)
      if (res.code === 200) {
        ElMessage.success('删除成功')
        await loadFullTree()
        await loadTableData()
      } else {
        ElMessage.error(res.msg || '删除失败')
      }
    } catch {
      ElMessage.error('请求失败')
    }
  })
}

const resetForm = () => {
  Object.assign(formData, {
    id: undefined,
    parentId: undefined,
    name: '',
    type: 0,
    icon: '',
    path: '',
    component: '',
    permission: '',
    sort: 0,
    status: 1,
  })
  menuTreeOptions.value = cloneTree(fullTree.value)
}

const onTypeChange = (val) => {
  if (val === 0) {
    formData.path = ''
    formData.component = ''
    formData.permission = ''
  } else if (val === 1) {
    formData.permission = ''
  } else {
    formData.path = ''
    formData.component = ''
  }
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
      res = await updateMenu(formData)
    } else {
      res = await addMenu(formData)
    }
    if (res.code === 200) {
      ElMessage.success(formData.id ? '更新成功' : '新增成功')
      dialogVisible.value = false
      await loadFullTree()
      await loadTableData()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch {
    ElMessage.error('请求失败')
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await loadFullTree()
  await loadTableData()
})
</script>

<style scoped>
.menu-manage {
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
.menu-table {
  border-radius: 8px;
  overflow: hidden;
}
.menu-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.menu-table :deep(.el-table__body tr:hover > td) {
  background-color: #f5f7fa !important;
}

/* 树形层级 */
.menu-table :deep(tr.menu-level-0) {
  font-weight: 600;
}
.menu-table :deep(tr.menu-level-0 td) {
  background-color: #fafbfd !important;
  border-bottom: 1px solid #ebeef5;
}
.menu-table :deep(tr.menu-level-0:hover td) {
  background-color: #eef0f5 !important;
}
.menu-table :deep(tr.menu-level-1 td) {
  background-color: #fdfdfd !important;
}
.menu-table :deep(tr.menu-level-1:hover td) {
  background-color: #f5f7fa !important;
}
.menu-table :deep(tr.menu-level-2-plus td) {
  background-color: #fff !important;
}
.menu-table :deep(tr.menu-level-2-plus:hover td) {
  background-color: #f5f7fa !important;
}

/* 菜单名称 */
.menu-name-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.menu-icon-box {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.icon-type-0 {
  background: #f4f4f5;
  color: #909399;
}
.icon-type-1 {
  background: #e1f3d8;
  color: #67c23a;
}
.icon-type-2 {
  background: #faecd8;
  color: #e6a23c;
}

.menu-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.menu-name {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
}
.menu-path {
  font-size: 12px;
  color: #409eff;
  font-family: 'Consolas', 'Courier New', monospace;
}
.menu-perm {
  font-size: 12px;
  color: #e6a23c;
  font-family: 'Consolas', 'Courier New', monospace;
}

.child-count {
  flex-shrink: 0;
}

.mono-text {
  font-size: 13px;
  color: #606266;
  font-family: 'Consolas', 'Courier New', monospace;
}

.dash-text {
  color: #c0c4cc;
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

/* ========== 编辑弹窗 ========== */
.edit-form :deep(.el-form-item__label) {
  font-weight: 600;
}

.icon-option {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>