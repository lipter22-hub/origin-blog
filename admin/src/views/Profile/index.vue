<template>
  <div class="profile-container">
    <div class="page-header">
      <h2>个人中心</h2>
      <p>管理您的个人信息</p>
    </div>

    <div class="profile-layout">
      <div class="profile-sidebar">
        <div class="avatar-section">
          <div class="avatar-wrapper">
            <el-upload
              class="avatar-uploader"
              action="/api/upload/avatar"
              :show-file-list="false"
              :on-success="handleAvatarSuccess"
              :before-upload="beforeAvatarUpload"
              :headers="uploadHeaders"
            >
              <img v-if="profileForm.avatar" :src="profileForm.avatar" class="avatar-img" />
              <div v-else class="avatar-placeholder">
                <el-icon :size="36"><UserFilled /></el-icon>
              </div>
              <div class="avatar-mask">
                <el-icon :size="24"><Camera /></el-icon>
                <span>更换头像</span>
              </div>
            </el-upload>
          </div>
          <div class="avatar-info">
            <h3>{{ profileForm.nickname || profileForm.username || '未设置' }}</h3>
            <p>{{ profileForm.email || '未绑定邮箱' }}</p>
          </div>
        </div>

        <div class="sidebar-stats">
          <div class="stat-item">
            <el-icon :size="22"><User /></el-icon>
            <div>
              <span class="stat-label">角色</span>
              <span class="stat-val">{{ userStore.user?.role === 'admin' ? '管理员' : '编辑' }}</span>
            </div>
          </div>
          <div class="stat-item">
            <el-icon :size="22"><Calendar /></el-icon>
            <div>
              <span class="stat-label">注册时间</span>
              <span class="stat-val">{{ formatDate(userStore.user?.createTime) }}</span>
            </div>
          </div>
          <div class="stat-item">
            <el-icon :size="22"><Phone /></el-icon>
            <div>
              <span class="stat-label">手机号</span>
              <span class="stat-val">{{ profileForm.phone || '未设置' }}</span>
            </div>
          </div>
        </div>

        <el-button
          type="primary"
          class="change-pwd-btn"
          @click="router.push('/password')"
        >
          <el-icon><Lock /></el-icon>
          修改密码
        </el-button>
      </div>

      <div class="profile-main">
        <el-card class="info-card">
          <template #header>
            <div class="card-title">
              <el-icon><Edit /></el-icon>
              <span>基本信息</span>
            </div>
          </template>

          <el-form
            :model="profileForm"
            :rules="profileRules"
            ref="profileFormRef"
            label-width="80px"
            class="profile-form"
          >
            <el-row :gutter="24">
              <el-col :span="12">
                <el-form-item label="用户名">
                  <el-input
                    v-model="profileForm.username"
                    disabled
                    :prefix-icon="User"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="昵称" prop="nickname">
                  <el-input
                    v-model="profileForm.nickname"
                    placeholder="请输入昵称"
                    :prefix-icon="Edit"
                  />
                </el-form-item>
              </el-col>
            </el-row>

            <el-row :gutter="24">
              <el-col :span="12">
                <el-form-item label="邮箱" prop="email">
                  <el-input
                    v-model="profileForm.email"
                    placeholder="请输入邮箱"
                    :prefix-icon="Message"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="手机号" prop="phone">
                  <el-input
                    v-model="profileForm.phone"
                    placeholder="请输入手机号"
                    :prefix-icon="Phone"
                  />
                </el-form-item>
              </el-col>
            </el-row>

            <el-row :gutter="24">
              <el-col :span="12">
                <el-form-item label="性别">
                  <el-radio-group v-model="profileForm.gender">
                    <el-radio-button :label="0">未知</el-radio-button>
                    <el-radio-button :label="1">男</el-radio-button>
                    <el-radio-button :label="2">女</el-radio-button>
                  </el-radio-group>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="生日">
                  <el-date-picker
                    v-model="profileForm.birthday"
                    type="date"
                    placeholder="选择生日"
                    value-format="YYYY-MM-DD"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
            </el-row>

            <el-form-item label="备注">
              <el-input
                v-model="profileForm.remark"
                type="textarea"
                :rows="3"
                placeholder="请输入备注"
              />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" @click="submitProfile" :loading="profileLoading">
                <el-icon><Check /></el-icon>
                保存修改
              </el-button>
              <el-button @click="resetProfile">
                <el-icon><Refresh /></el-icon>
                重置
              </el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  UserFilled, Camera, User, Edit, Message, Phone,
  Calendar, Lock, Check, Refresh
} from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { getToken } from '@/utils/token'
import { updateUserInfo } from '@/api/user'

const router = useRouter()
const userStore = useUserStore()

const profileForm = reactive({
  username: '',
  nickname: '',
  email: '',
  phone: '',
  gender: 0,
  birthday: '',
  remark: '',
  avatar: '',
})

const profileFormRef = ref(null)
const profileLoading = ref(false)

const uploadHeaders = computed(() => ({
  Authorization: `Bearer ${getToken()}`,
}))

const profileRules = {
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  email: [{ type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }],
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.replace('T', ' ').substring(0, 10)
}

const initProfile = () => {
  const user = userStore.user
  if (user) {
    profileForm.username = user.username || ''
    profileForm.nickname = user.nickname || ''
    profileForm.email = user.email || ''
    profileForm.phone = user.phone || ''
    profileForm.gender = user.gender ?? 0
    profileForm.birthday = user.birthday || ''
    profileForm.remark = user.remark || ''
    profileForm.avatar = user.avatar || ''
  }
}

onMounted(() => {
  initProfile()
})

const resetProfile = () => {
  initProfile()
}

const submitProfile = async () => {
  if (!profileFormRef.value) return
  try {
    await profileFormRef.value.validate()
  } catch {
    return
  }
  profileLoading.value = true
  try {
    const res = await updateUserInfo(profileForm)
    if (res.code === 200) {
      userStore.updateUserInfo(profileForm)
      ElMessage.success('保存成功')
    } else {
      ElMessage.error(res.msg || '保存失败')
    }
  } catch {
    ElMessage.error('请求失败')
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
    ElMessage.error('图片大小不能超过2MB!')
    return false
  }
  return true
}

const handleAvatarSuccess = (response) => {
  if (response.code === 200) {
    profileForm.avatar = response.data.url
    ElMessage.success('头像上传成功')
  } else {
    ElMessage.error(response.msg || '上传失败')
  }
}
</script>

<style scoped>
.profile-container {
  padding: 24px;
}

.page-header {
  margin-bottom: 28px;
}
.page-header h2 {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 6px;
}
.page-header p {
  font-size: 14px;
  color: #909399;
}

/* ========== 布局 ========== */
.profile-layout {
  display: flex;
  gap: 24px;
  align-items: flex-start;
}

/* ========== 左侧边栏 ========== */
.profile-sidebar {
  width: 280px;
  flex-shrink: 0;
}

.avatar-section {
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  padding: 28px 24px 24px;
  text-align: center;
  margin-bottom: 16px;
}

.avatar-wrapper {
  position: relative;
  display: inline-block;
}

.avatar-uploader {
  display: block;
  width: 96px;
  height: 96px;
  border-radius: 50%;
  overflow: hidden;
  cursor: pointer;
  position: relative;
}

.avatar-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
}

.avatar-placeholder {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  background: linear-gradient(135deg, #409eff, #67c23a);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
}

.avatar-mask {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.4);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: #fff;
  font-size: 12px;
  opacity: 0;
  transition: opacity 0.3s;
}

.avatar-wrapper:hover .avatar-mask {
  opacity: 1;
}

.avatar-info {
  margin-top: 16px;
}
.avatar-info h3 {
  font-size: 17px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
}
.avatar-info p {
  font-size: 13px;
  color: #909399;
}

/* 统计条目 */
.sidebar-stats {
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  padding: 16px 20px;
  margin-bottom: 16px;
}

.stat-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  color: #606266;
}
.stat-item + .stat-item {
  border-top: 1px solid #f0f0f0;
}
.stat-item .el-icon {
  color: #409eff;
  flex-shrink: 0;
}
.stat-item > div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.stat-label {
  font-size: 12px;
  color: #909399;
}
.stat-val {
  font-size: 14px;
  color: #303133;
  font-weight: 500;
}

.change-pwd-btn {
  width: 100%;
  border-radius: 10px;
  height: 42px;
}

/* ========== 右侧表单 ========== */
.profile-main {
  flex: 1;
  min-width: 0;
}

.info-card {
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}
.info-card :deep(.el-card__header) {
  padding: 16px 24px;
  border-bottom: 1px solid #f0f0f0;
}
.card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}
.card-title .el-icon {
  color: #409eff;
}

.profile-form {
  padding-top: 8px;
}
.profile-form .el-form-item {
  margin-bottom: 20px;
}

/* 响应式 */
@media (max-width: 900px) {
  .profile-layout {
    flex-direction: column;
  }
  .profile-sidebar {
    width: 100%;
  }
}
</style>