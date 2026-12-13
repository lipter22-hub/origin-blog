<script setup>
/**
 * 账号设置页 — 掘金风格
 * 左侧菜单：个人资料 / 账号安全 / 修改密码
 * 用户只能编辑自己权限范围内的信息：昵称、简介、头像、性别、生日、手机、邮箱
 */
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { getMyProfile, updateProfile, changePassword, sendResetCode, resetPassword } from '@/api/public'
import request from '@/api/request'

const router = useRouter()
const userStore = useUserStore()
if (!userStore.isLoggedIn) { router.replace({ path: '/login', query: { redirect: '/settings' } }) }

/** 当前菜单 */
const activeMenu = ref('profile')

/** 菜单项 */
const menus = [
  { key: 'profile', label: '个人资料', icon: '👤' },
  { key: 'notify', label: '消息设置', icon: '🔔' },
  { key: 'account', label: '账号安全', icon: '🔒' },
  { key: 'password', label: '修改密码', icon: '🔑' },
]

/** 用户信息（从服务端加载的完整数据） */
const profile = ref(null)

/** 个人资料表单 — 用户可编辑字段 */
const profileForm = reactive({
  nickname: '',
  remark: '',
  avatar: '',
  gender: 0,
  birthday: '',
  phone: '',
  email: '',
  emailNotify: 1,
})
const profileLoading = ref(false)

/** 头像上传 */
const avatarUploading = ref(false)
const fileInput = ref(null)

async function handleAvatarUpload(e) {
  const file = e.target.files?.[0] || e.raw
  if (!file) return
  if (!file.type.startsWith('image/')) { ElMessage.warning('请选择图片文件'); return }
  if (file.size > 2 * 1024 * 1024) { ElMessage.warning('图片不能超过2MB'); return }
  avatarUploading.value = true
  try {
    const form = new FormData()
    form.append('file', file)
    const res = await request({ url: '/upload/avatar', method: 'post', data: form, headers: { 'Content-Type': 'multipart/form-data' } })
    if (res.code === 200 && res.data?.url) {
      profileForm.avatar = res.data.url
      ElMessage.success('头像上传成功')
    }
  } catch { /* */ } finally { avatarUploading.value = false }
}

/** 修改密码表单 */
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const passwordLoading = ref(false)

/** 性别选项 */
const genderOptions = [
  { value: 0, label: '保密' },
  { value: 1, label: '男' },
  { value: 2, label: '女' },
]

/** 加载用户信息 */
async function loadProfile() {
  const res = await getMyProfile()
  if (res.data) {
    profile.value = res.data
    profileForm.nickname = res.data.nickname || ''
    profileForm.remark = res.data.remark || ''
    profileForm.avatar = res.data.avatar || ''
    profileForm.gender = res.data.gender ?? 0
    profileForm.birthday = res.data.birthday || ''
    profileForm.phone = res.data.phone || ''
    profileForm.email = res.data.email || ''
    profileForm.emailNotify = res.data.emailNotify ?? 1
  }
}

/** 保存个人资料 */
async function handleSaveProfile() {
  profileLoading.value = true
  try {
    const res = await updateProfile({
      nickname: profileForm.nickname,
      remark: profileForm.remark,
      avatar: profileForm.avatar,
      gender: profileForm.gender,
      birthday: profileForm.birthday || null,
      phone: profileForm.phone || null,
      email: profileForm.email || null,
      emailNotify: profileForm.emailNotify,
    })
    if (res.code === 200) {
      ElMessage.success('资料已更新')
      // 同步更新 Pinia store 中的展示字段
      if (userStore.user) {
        userStore.user.nickname = profileForm.nickname
        userStore.user.avatar = profileForm.avatar
      }
      loadProfile()
    }
  } catch { /* */ } finally { profileLoading.value = false }
}

/** 保存消息设置（仅邮件通知开关，即时保存） */
async function handleSaveNotify() {
  try {
    await updateProfile({ emailNotify: profileForm.emailNotify })
    ElMessage.success('已更新')
  } catch { /* */ }
}

/** 修改密码 */
async function handleChangePassword() {
  if (!passwordForm.oldPassword) { ElMessage.warning('请输入原密码'); return }
  if (passwordForm.newPassword.length < 4) { ElMessage.warning('新密码至少4位'); return }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) { ElMessage.warning('两次密码不一致'); return }
  passwordLoading.value = true
  try {
    const res = await changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
    })
    if (res.code === 200) {
      ElMessage.success('密码已修改，请重新登录')
      userStore.logout()
      router.push('/login')
    }
  } catch { /* */ } finally { passwordLoading.value = false }
}

/** 忘记密码模式 */
const showForgotPassword = ref(false)

/** 忘记密码表单 */
const forgotForm = reactive({ email: '', code: '', newPassword: '', confirmPassword: '' })
const forgotLoading = ref(false)
const codeSending = ref(false)
const codeCountdown = ref(0)

/** 发送验证码 */
async function handleSendCode() {
  if (!forgotForm.email) { ElMessage.warning('请输入邮箱'); return }
  codeSending.value = true
  try {
    const res = await sendResetCode(forgotForm.email)
    if (res.code === 200) {
      ElMessage.success('验证码已发送')
      codeCountdown.value = 60
      const timer = setInterval(() => {
        codeCountdown.value--
        if (codeCountdown.value <= 0) clearInterval(timer)
      }, 1000)
    }
  } catch { /* */ } finally { codeSending.value = false }
}

/** 重置密码 */
async function handleResetPassword() {
  if (!forgotForm.email) { ElMessage.warning('请输入邮箱'); return }
  if (!forgotForm.code) { ElMessage.warning('请输入验证码'); return }
  if (forgotForm.newPassword.length < 4) { ElMessage.warning('新密码至少4位'); return }
  if (forgotForm.newPassword !== forgotForm.confirmPassword) { ElMessage.warning('两次密码不一致'); return }
  forgotLoading.value = true
  try {
    const res = await resetPassword({
      email: forgotForm.email,
      code: forgotForm.code,
      newPassword: forgotForm.newPassword,
    })
    if (res.code === 200) {
      ElMessage.success('密码已重置，请登录')
      router.push('/login')
    }
  } catch { /* */ } finally { forgotLoading.value = false }
}

onMounted(() => loadProfile())
</script>

<template>
  <div class="settings-page">
    <div class="settings-header">
      <span class="sh-back" @click="router.push('/profile')">← 返回个人中心</span>
      <h2>账号设置</h2>
    </div>

    <div class="settings-body">
      <!-- 左侧菜单 -->
      <aside class="settings-menu">
        <div v-for="m in menus" :key="m.key" class="menu-item"
          :class="{ active: activeMenu === m.key }" @click="activeMenu = m.key">
          <span class="menu-icon">{{ m.icon }}</span>
          <span class="menu-label">{{ m.label }}</span>
        </div>
      </aside>

      <!-- 右侧内容 -->
      <main class="settings-content">
        <!-- ===== 个人资料 ===== -->
        <div v-if="activeMenu === 'profile'" class="setting-section">
          <h3>个人资料</h3>

          <!-- 头像预览区 -->
          <div class="profile-preview">
            <el-avatar :size="72" :src="profileForm.avatar">
              {{ (profileForm.nickname || userStore.displayName).charAt(0) }}
            </el-avatar>
            <div class="pp-info">
              <p class="pp-name">{{ profileForm.nickname || userStore.displayName }}</p>
              <p class="pp-tip">头像和昵称将显示在文章、评论和个人主页中</p>
            </div>
          </div>

          <el-form label-position="top" class="setting-form">
            <!-- 头像 -->
            <el-form-item label="头像">
              <div class="avatar-upload">
                <el-avatar :size="64" :src="profileForm.avatar" class="au-preview">
                  {{ (profileForm.nickname || '?').charAt(0) }}
                </el-avatar>
                <div class="au-btn">
                  <input id="avatarFileInput" type="file" accept="image/*" hidden @change="handleAvatarUpload" ref="fileInput" />
                  <el-button :loading="avatarUploading" size="small" round
                    @click="fileInput?.click()">
                    {{ profileForm.avatar ? '更换头像' : '上传头像' }}
                  </el-button>
                </div>
                <span class="au-tip">支持 JPG/PNG，不超过 2MB</span>
              </div>
            </el-form-item>

            <!-- 昵称 -->
            <el-form-item label="昵称">
              <el-input v-model="profileForm.nickname" maxlength="50" placeholder="你的昵称" />
            </el-form-item>

            <!-- 个人简介 -->
            <el-form-item label="个人简介">
              <el-input v-model="profileForm.remark" type="textarea" :rows="3" maxlength="200"
                placeholder="介绍一下自己，将显示在个人主页" />
            </el-form-item>

            <!-- 性别 + 生日 同行 -->
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="性别">
                  <el-select v-model="profileForm.gender" style="width: 100%">
                    <el-option v-for="g in genderOptions" :key="g.value" :label="g.label" :value="g.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="生日">
                  <el-date-picker v-model="profileForm.birthday" type="date" placeholder="选择日期"
                    value-format="YYYY-MM-DD" style="width: 100%" />
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 手机 + 邮箱 同行 -->
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="手机号">
                  <el-input v-model="profileForm.phone" maxlength="20" placeholder="你的手机号" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="邮箱">
                  <el-input v-model="profileForm.email" maxlength="100" placeholder="你的邮箱" />
                </el-form-item>
              </el-col>
            </el-row>

            <el-form-item>
              <el-button type="primary" :loading="profileLoading" @click="handleSaveProfile" round>保存修改</el-button>
            </el-form-item>
          </el-form>
        </div>

        <!-- ===== 消息设置 ===== -->
        <div v-if="activeMenu === 'notify'" class="setting-section">
          <h3>消息设置</h3>
          <div class="notify-item">
            <div class="notify-info">
              <span class="notify-label">邮件通知</span>
              <span class="notify-desc">关注和评论回复时发送邮件通知</span>
            </div>
            <el-switch
              v-model="profileForm.emailNotify"
              :active-value="1"
              :inactive-value="0"
              @change="handleSaveNotify"
            />
          </div>
        </div>

        <!-- ===== 账号安全 ===== -->
        <div v-if="activeMenu === 'account'" class="setting-section">
          <h3>账号安全</h3>
          <p class="section-desc">以下为你的账号基本信息，部分信息可在"个人资料"中修改</p>

          <div class="info-row">
            <span class="ir-label">用户名</span>
            <span class="ir-value">{{ userStore.user?.username || '-' }}</span>
            <span class="ir-tag">不可修改</span>
          </div>
          <div class="info-row">
            <span class="ir-label">邮箱</span>
            <span class="ir-value">{{ profile?.email || '未绑定' }}</span>
            <span class="ir-tag editable">可修改</span>
          </div>
          <div class="info-row">
            <span class="ir-label">手机号</span>
            <span class="ir-value">{{ profile?.phone || '未绑定' }}</span>
            <span class="ir-tag editable">可修改</span>
          </div>
          <div class="info-row">
            <span class="ir-label">注册时间</span>
            <span class="ir-value">{{ profile?.createTime || '-' }}</span>
          </div>
        </div>

        <!-- ===== 修改密码 ===== -->
        <div v-if="activeMenu === 'password'" class="setting-section">
          <h3>修改密码</h3>
          <p class="section-desc">修改密码后需要重新登录，请保管好新密码</p>

          <!-- 已登录状态：原密码修改 -->
          <template v-if="!showForgotPassword">
            <el-form label-position="top" class="setting-form">
              <el-form-item label="原密码">
                <el-input v-model="passwordForm.oldPassword" type="password" show-password
                  placeholder="输入原密码" />
              </el-form-item>
              <el-form-item label="新密码">
                <el-input v-model="passwordForm.newPassword" type="password" show-password
                  placeholder="至少4位" maxlength="100" />
              </el-form-item>
              <el-form-item label="确认新密码">
                <el-input v-model="passwordForm.confirmPassword" type="password" show-password
                  placeholder="再次输入新密码" maxlength="100" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="passwordLoading" @click="handleChangePassword" round>
                  修改密码
                </el-button>
                <el-button text type="primary" style="margin-left:12px" @click="showForgotPassword = true">
                  忘记原密码？
                </el-button>
              </el-form-item>
            </el-form>
          </template>

          <!-- 忘记密码：邮箱验证码重置 -->
          <template v-else>
            <el-form label-position="top" class="setting-form">
              <el-form-item label="注册邮箱">
                <el-input v-model="forgotForm.email" placeholder="输入注册时使用的邮箱" maxlength="100" />
              </el-form-item>
              <el-form-item label="验证码">
                <div class="code-row">
                  <el-input v-model="forgotForm.code" placeholder="6位验证码" maxlength="6" style="flex:1" />
                  <el-button type="primary" plain :loading="codeSending" :disabled="codeCountdown > 0"
                    @click="handleSendCode" style="min-width:120px">
                    {{ codeCountdown > 0 ? `${codeCountdown}s 后重发` : '发送验证码' }}
                  </el-button>
                </div>
              </el-form-item>
              <el-form-item label="新密码">
                <el-input v-model="forgotForm.newPassword" type="password" show-password
                  placeholder="至少4位" maxlength="100" />
              </el-form-item>
              <el-form-item label="确认新密码">
                <el-input v-model="forgotForm.confirmPassword" type="password" show-password
                  placeholder="再次输入新密码" maxlength="100" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="forgotLoading" @click="handleResetPassword" round>
                  重置密码并登录
                </el-button>
                <el-button text style="margin-left:12px" @click="showForgotPassword = false">
                  ← 返回修改密码
                </el-button>
              </el-form-item>
            </el-form>
          </template>
        </div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.settings-page { max-width: 960px; margin: 0 auto; padding: 24px; }
.settings-header { display: flex; align-items: center; gap: 16px; margin-bottom: 24px; }
.sh-back { font-size: 13px; color: var(--text-secondary); cursor: pointer; transition: color 0.15s; }
.sh-back:hover { color: #1e80ff; }
.settings-header h2 { font-size: 22px; font-weight: 700; color: var(--text-primary); margin: 0; }

.settings-body { display: flex; gap: 24px; align-items: flex-start; }

/* 左侧菜单 */
.settings-menu {
  width: 180px; flex-shrink: 0;
  background: var(--bg-card); border-radius: 8px; padding: 8px 0;
  box-shadow: 0 1px 2px rgba(0,0,0,0.04);
}
.menu-item {
  display: flex; align-items: center; gap: 10px; padding: 12px 20px;
  font-size: 14px; color: var(--text-regular); cursor: pointer;
  transition: all 0.15s;
}
.menu-item:hover { background: var(--bg-hover); color: #1e80ff; }
.menu-item.active { color: #1e80ff; background: rgba(30,128,255,0.06); font-weight: 600; }
.menu-icon { font-size: 16px; }
.menu-label { font-size: 14px; }

/* 右侧内容 */
.settings-content {
  flex: 1; min-width: 0;
  background: var(--bg-card); border-radius: 8px; padding: 32px;
  box-shadow: 0 1px 2px rgba(0,0,0,0.04);
}
.setting-section h3 {
  font-size: 18px; font-weight: 700; color: var(--text-primary);
  margin: 0 0 8px; padding-bottom: 16px; border-bottom: 1px solid var(--border-card);
}
.section-desc {
  font-size: 13px; color: var(--text-secondary); margin: -4px 0 20px;
}

/* 头像预览卡片 */
.profile-preview {
  display: flex; align-items: center; gap: 16px; margin-bottom: 28px;
  padding: 20px; background: var(--bg-secondary); border-radius: 8px;
}
.pp-info { flex: 1; }
.pp-name { font-size: 18px; font-weight: 600; color: var(--text-primary); margin: 0 0 4px; }
.pp-tip { font-size: 13px; color: var(--text-secondary); margin: 0; }

.setting-form { max-width: 560px; }

/* 消息设置 */
.notify-item {
  display: flex; align-items: center; justify-content: space-between;
  padding: 20px; background: var(--bg-secondary); border-radius: 8px;
}
.notify-info { display: flex; flex-direction: column; gap: 4px; }
.notify-label { font-size: 15px; font-weight: 600; color: var(--text-primary); }
.notify-desc { font-size: 12px; color: var(--text-placeholder); }

/* 账号安全 - 信息行 */
.info-row {
  display: flex; align-items: center; padding: 14px 0;
  border-bottom: 1px solid var(--border-card);
}
.ir-label { width: 96px; font-size: 14px; color: var(--text-secondary); flex-shrink: 0; }
.ir-value { flex: 1; font-size: 14px; color: var(--text-primary); }
.ir-tag {
  font-size: 12px; color: var(--text-placeholder); flex-shrink: 0;
  padding: 2px 8px; background: var(--bg-secondary); border-radius: 4px;
}
.ir-tag.editable { color: #1e80ff; background: rgba(30,128,255,0.06); }

/* 头像上传 */
.avatar-upload { display: flex; align-items: center; gap: 16px; }
.au-preview { flex-shrink: 0; }
.au-btn { cursor: pointer; }
.au-tip { font-size: 12px; color: var(--text-placeholder); }

/* 验证码行 */
.code-row { display: flex; gap: 12px; align-items: center; }
</style>
