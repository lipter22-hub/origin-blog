<template>
  <div class="user-manage">
    <div class="page-header">
      <div>
        <h2>用户管理</h2>
        <p>管理系统用户账号与权限</p>
      </div>
      <el-button type="primary" size="large" @click="handleAdd" round>
        <el-icon><Plus /></el-icon>
        新增用户
      </el-button>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ total }}</span>
          <span class="mini-stat-label">用户总数</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #e6a23c">
          <span class="mini-stat-val">{{ adminCount }}</span>
          <span class="mini-stat-label">管理员</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ enabledCount }}</span>
          <span class="mini-stat-label">已启用</span>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="mini-stat" style="border-left-color: #f56c6c">
          <span class="mini-stat-val">{{ disabledCount }}</span>
          <span class="mini-stat-label">已禁用</span>
        </div>
      </el-col>
    </el-row>

    <el-card class="content-card">
      <div class="search-bar">
        <div class="search-item">
          <span class="search-label">用户名</span>
          <el-input
            v-model="searchForm.username"
            placeholder="请输入用户名"
            clearable
            :prefix-icon="Search"
            style="width: 180px"
            @clear="handleSearch"
            @keyup.enter="handleSearch"
          />
        </div>
        <div class="search-item">
          <span class="search-label">昵称</span>
          <el-input
            v-model="searchForm.nickName"
            placeholder="请输入昵称"
            clearable
            :prefix-icon="Search"
            style="width: 180px"
            @clear="handleSearch"
            @keyup.enter="handleSearch"
          />
        </div>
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
        class="user-table"
      >
        <el-table-column label="用户" min-width="200">
          <template #default="{ row }">
            <div class="user-cell">
              <div class="user-avatar" v-if="row.avatar">
                <img :src="row.avatar" />
              </div>
              <div class="user-avatar user-avatar-placeholder" v-else>
                <el-icon :size="20"><User /></el-icon>
              </div>
              <div class="user-info">
                <span class="user-name">{{ row.username }}</span>
                <span class="user-nick" v-if="row.nickname">{{ row.nickname }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="110" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.role === 'admin' ? 'warning' : 'info'"
              effect="light"
              round
            >
              {{ row.role === 'admin' ? '管理员' : '审核员' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="email-cell">{{ row.email || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">
            <span class="phone-cell">{{ row.phone || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="followingCount" label="关注" width="80" align="center">
          <template #default="{ row }">
            <span>{{ row.followingCount || 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="followerCount" label="粉丝" width="80" align="center">
          <template #default="{ row }">
            <span>{{ row.followerCount || 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="deptName" label="部门" width="110" align="center">
          <template #default="{ row }">
            <span class="dept-cell">{{ row.deptName || '-' }}</span>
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
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">
            <span class="time-cell">{{ formatDate(row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">
              <el-icon><Edit /></el-icon>
              编辑
            </el-button>
            <el-button type="danger" link @click="handleDelete(row)">
              <el-icon><Delete /></el-icon>
              删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-block">
            <el-icon :size="48"><User /></el-icon>
            <p>暂无用户数据</p>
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

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="560px" destroy-on-close>
      <el-form :model="formData" :rules="formRules" ref="formRef" class="edit-form">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="用户名" prop="username">
              <el-input v-model="formData.username" placeholder="请输入用户名" size="large" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="昵称">
              <el-input v-model="formData.nickname" placeholder="请输入昵称" size="large" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="密码" prop="password" v-if="!formData.id">
          <el-input v-model="formData.password" type="password" show-password placeholder="请输入密码" size="large" />
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="角色" prop="role">
              <el-select v-model="formData.role" placeholder="请选择角色" size="large" style="width: 100%">
                <el-option label="管理员" value="admin" />
                <el-option label="编辑" value="editor" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="部门">
              <el-select v-model="formData.deptId" placeholder="请选择部门" clearable size="large" style="width: 100%">
                <el-option
                  v-for="dept in deptList"
                  :key="dept.id"
                  :label="dept.name"
                  :value="dept.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="邮箱">
              <el-input v-model="formData.email" placeholder="请输入邮箱" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="电话">
              <el-input v-model="formData.phone" placeholder="请输入电话" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="生日">
              <el-date-picker
                v-model="formData.birthday"
                type="date"
                placeholder="选择生日"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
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
        <el-form-item label="头像">
          <el-upload
            class="avatar-uploader"
            action="/api/user/upload"
            :show-file-list="false"
            :on-success="handleAvatarSuccess"
            :before-upload="beforeAvatarUpload"
            :headers="uploadHeaders"
          >
            <div v-if="formData.avatar" class="avatar-preview">
              <img :src="formData.avatar" class="avatar-img" />
              <div class="avatar-mask">
                <el-icon><Edit /></el-icon>
              </div>
            </div>
            <div v-else class="avatar-placeholder">
              <el-icon :size="32"><Picture /></el-icon>
              <span>上传头像</span>
            </div>
          </el-upload>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="formData.remark" type="textarea" :rows="2" placeholder="请输入备注" />
        </el-form-item>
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
import { Plus, Search, Refresh, Edit, Delete, User, Picture } from '@element-plus/icons-vue'
import { getUserPage, addUser, updateUser, deleteUser } from '@/api/user'
import { getToken } from '@/utils/token'
import { getDeptList } from '@/api/dept'

const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const submitting = ref(false)
const deptList = ref([])

const searchForm = reactive({
  username: '',
  nickName: '',
})

const adminCount = computed(() => tableData.value.filter(r => r.role === 'admin').length)
const enabledCount = computed(() => tableData.value.filter(r => r.status === 1).length)
const disabledCount = computed(() => tableData.value.filter(r => r.status === 0).length)

const dialogVisible = ref(false)
const dialogTitle = ref('')
const formData = reactive({
  id: undefined,
  username: '',
  nickname: '',
  password: '',
  email: '',
  phone: '',
  deptName: '',
  deptId: '',
  avatar: '',
  birthday: '',
  remark: '',
  role: 'editor',
  status: 1,
})
const formRef = ref(null)

const formRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
}

const uploadHeaders = computed(() => ({
  Authorization: `Bearer ${getToken()}`,
}))

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.replace('T', ' ').substring(0, 10)
}

const handleAvatarSuccess = (response) => {
  if (response.code === 200) {
    formData.avatar = response.data.url
    ElMessage.success('头像上传成功')
  } else {
    ElMessage.error(response.msg || '上传失败')
  }
}

const beforeAvatarUpload = (file) => {
  const isImage = file.type.startsWith('image/')
  const isLt2M = file.size / 1024 / 1024 < 2
  if (!isImage) {
    ElMessage.error('只能上传图片文件!')
    return false
  }
  if (!isLt2M) {
    ElMessage.error('图片大小不能超过 2MB!')
    return false
  }
  return true
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getUserPage({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      username: searchForm.username,
      nickname: searchForm.nickName,
    })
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
  searchForm.nickName = ''
  handleSearch()
}

const handleCurrentChange = () => loadData()
const handleSizeChange = () => {
  pageNum.value = 1
  loadData()
}

const fetchDeptList = async () => {
  try {
    const res = await getDeptList()
    if (res.code === 200) {
      deptList.value = res.data
    }
  } catch {
    console.error('获取部门列表失败')
  }
}

const handleAdd = () => {
  dialogTitle.value = '新增用户'
  Object.assign(formData, {
    id: undefined,
    username: '',
    nickname: '',
    password: '',
    role: 'editor',
    email: '',
    phone: '',
    deptName: '',
    deptId: '',
    birthday: '',
    avatar: '',
    remark: '',
    status: 1,
  })
  dialogVisible.value = true
}

const handleEdit = (row) => {
  dialogTitle.value = '编辑用户'
  Object.assign(formData, row)
  formData.password = ''
  dialogVisible.value = true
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
      res = await updateUser(formData)
    } else {
      res = await addUser(formData)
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

const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除用户「${row.username}」吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      const res = await deleteUser(row.id)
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

onMounted(() => {
  loadData()
  fetchDeptList()
})
</script>

<style scoped>
.user-manage {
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

.search-item {
  display: flex;
  align-items: center;
  gap: 8px;
}
.search-label {
  font-size: 13px;
  color: #606266;
  white-space: nowrap;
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
.user-table {
  border-radius: 8px;
  overflow: hidden;
}
.user-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.user-table :deep(.el-table__body tr:hover > td) {
  background-color: #f5f7fa !important;
}

/* 用户头像+信息 */
.user-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  overflow: hidden;
  flex-shrink: 0;
}
.user-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.user-avatar-placeholder {
  background: linear-gradient(135deg, #a0cfff, #409eff);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
}

.user-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.user-name {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
}
.nick-empty {
  color: #c0c4cc;
}
.user-nick {
  font-size: 12px;
  color: #909399;
}

.email-cell {
  font-size: 13px;
  color: #606266;
}

.phone-cell {
  font-size: 13px;
  color: #606266;
}

.dept-cell {
  font-size: 13px;
  color: #606266;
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

.avatar-uploader {
  cursor: pointer;
  display: inline-block;
}
.avatar-preview {
  position: relative;
  width: 100px;
  height: 100px;
  border-radius: 50%;
  overflow: hidden;
}
.avatar-preview .avatar-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.avatar-mask {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.3);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  opacity: 0;
  transition: opacity 0.3s;
}
.avatar-preview:hover .avatar-mask {
  opacity: 1;
}
.avatar-placeholder {
  width: 100px;
  height: 100px;
  border: 2px dashed #dcdfe6;
  border-radius: 50%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: #909399;
  font-size: 13px;
  transition: all 0.3s;
}
.avatar-placeholder:hover {
  border-color: #409eff;
  color: #409eff;
}
</style>
