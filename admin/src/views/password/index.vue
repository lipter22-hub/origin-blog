<template>
  <div class="password-container">
    <div class="page-header">
      <h2>修改密码</h2>
      <p>通过邮箱验证码重置密码</p>
    </div>

    <div class="pwd-card-wrapper">
      <div class="pwd-illustration">
        <div class="illust-icon">
          <el-icon :size="48"><Lock /></el-icon>
        </div>
        <h3>保护您的账户安全</h3>
        <ul class="tips-list">
          <li>请使用强度较高的密码</li>
          <li>密码长度不小于 6 位</li>
          <li>建议包含字母、数字和符号</li>
        </ul>
      </div>

      <el-card class="pwd-card">
        <template #header>
          <div class="card-title">
            <el-icon><Key /></el-icon>
            <span>重置密码</span>
          </div>
        </template>

        <el-form
          ref="passwordFormRef"
          :model="passwordForm"
          :rules="passwordRules"
          class="pwd-form"
        >
          <el-form-item prop="email">
            <el-input
              v-model="passwordForm.email"
              placeholder="请输入绑定的邮箱"
              :prefix-icon="Message"
              size="large"
            />
          </el-form-item>

          <el-form-item prop="captchaCode">
            <div class="captcha-row">
              <el-input
                v-model="passwordForm.captchaCode"
                placeholder="请输入验证码"
                :prefix-icon="Key"
                size="large"
              />
              <el-button
                :disabled="captchaDisabled"
                @click="sendCaptcha"
                class="captcha-btn"
              >
                {{ captchaText }}
              </el-button>
            </div>
          </el-form-item>

          <div v-if="step >= 2">
            <el-form-item prop="newPassword">
              <el-input
                v-model="passwordForm.newPassword"
                type="password"
                show-password
                placeholder="请输入新密码（至少6位）"
                :prefix-icon="Lock"
                size="large"
              />
            </el-form-item>

            <el-form-item prop="confirmPassword">
              <el-input
                v-model="passwordForm.confirmPassword"
                type="password"
                show-password
                placeholder="请再次输入新密码"
                :prefix-icon="Lock"
                size="large"
              />
            </el-form-item>
          </div>

          <el-form-item>
            <el-button
              type="primary"
              size="large"
              class="submit-btn"
              @click="submitPassword"
              :loading="loading"
              round
            >
              {{ step >= 2 ? '确认修改' : '验证邮箱' }}
            </el-button>
            <el-button size="large" @click="resetForm" round>重置</el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { Lock, Key, Message } from '@element-plus/icons-vue'
import { sendEmailCode, updatePasswordWithCode } from '@/api/user'

const passwordFormRef = ref(null)
const loading = ref(false)
const captchaDisabled = ref(false)
const captchaText = ref('获取验证码')
const step = ref(1)
let timer = null

const passwordForm = reactive({
  email: '',
  captchaCode: '',
  newPassword: '',
  confirmPassword: '',
})

const validateConfirm = (rule, value, callback) => {
  if (value !== passwordForm.newPassword) {
    callback(new Error('两次输入的新密码不一致'))
  } else {
    callback()
  }
}

const passwordRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' },
  ],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能小于6位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' },
  ],
}

const sendCaptcha = async () => {
  if (!passwordForm.email) {
    ElMessage.warning('请先填写邮箱')
    return
  }
  if (!/^[^\s@]+@([^\s@.,]+\.)+[^\s@.,]{2,}$/.test(passwordForm.email)) {
    ElMessage.warning('邮箱格式不正确')
    return
  }
  try {
    const res = await sendEmailCode({ email: passwordForm.email })
    if (res.code === 200) {
      ElMessage.success('验证码已发送至邮箱')
      step.value = 2
      let countdown = 60
      captchaDisabled.value = true
      timer = setInterval(() => {
        countdown--
        captchaText.value = `${countdown}秒后重试`
        if (countdown <= 0) {
          clearInterval(timer)
          captchaDisabled.value = false
          captchaText.value = '获取验证码'
        }
      }, 1000)
    } else {
      ElMessage.error(res.msg || '发送失败')
    }
  } catch {
    ElMessage.error('请求失败')
  }
}

const submitPassword = async () => {
  if (!passwordFormRef.value) return

  if (step.value < 2) {
    await sendCaptcha()
    return
  }

  try {
    await passwordFormRef.value.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    const res = await updatePasswordWithCode({
      email: passwordForm.email,
      code: passwordForm.captchaCode,
      newPassword: passwordForm.newPassword,
    })
    if (res.code === 200) {
      ElMessage.success('密码修改成功，请重新登录')
      step.value = 1
    } else {
      ElMessage.error(res.msg || '修改失败')
    }
  } catch (error) {
    ElMessage.error(error.response?.data?.msg || '请求失败')
  } finally {
    loading.value = false
  }
}

const resetForm = () => {
  passwordFormRef.value?.resetFields()
  step.value = 1
  if (timer) clearInterval(timer)
  captchaDisabled.value = false
  captchaText.value = '获取验证码'
}

import { onUnmounted } from 'vue'
onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.password-container {
  padding: 24px;
}

.page-header {
  text-align: center;
  margin-bottom: 36px;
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

/* ========== 卡片区域 ========== */
.pwd-card-wrapper {
  display: flex;
  gap: 32px;
  max-width: 820px;
  margin: 0 auto;
  align-items: flex-start;
}

/* ========== 左侧插画区 ========== */
.pwd-illustration {
  width: 280px;
  flex-shrink: 0;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  padding: 40px 28px;
  text-align: center;
}

.illust-icon {
  width: 88px;
  height: 88px;
  border-radius: 50%;
  background: linear-gradient(135deg, #409eff, #66b1ff);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  margin: 0 auto 20px;
}

.pwd-illustration h3 {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 20px;
}

.tips-list {
  list-style: none;
  text-align: left;
  padding: 0;
}
.tips-list li {
  position: relative;
  padding: 8px 0 8px 20px;
  font-size: 13px;
  color: #606266;
  line-height: 1.6;
}
.tips-list li::before {
  content: '';
  position: absolute;
  left: 0;
  top: 13px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #67c23a;
}

/* ========== 右侧表单卡片 ========== */
.pwd-card {
  flex: 1;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}
.pwd-card :deep(.el-card__header) {
  padding: 18px 24px;
  border-bottom: 1px solid #f0f0f0;
}
.pwd-card :deep(.el-card__body) {
  padding: 28px 32px 24px;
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

.pwd-form .el-form-item {
  margin-bottom: 22px;
}

.captcha-row {
  display: flex;
  gap: 12px;
}
.captcha-row .el-input {
  flex: 1;
}
.captcha-btn {
  flex-shrink: 0;
  height: 40px;
  border-radius: 8px;
}

.submit-btn {
  min-width: 140px;
  height: 44px;
  font-size: 15px;
  letter-spacing: 2px;
}

/* ========== 响应式 ========== */
@media (max-width: 768px) {
  .pwd-card-wrapper {
    flex-direction: column;
    max-width: 100%;
  }
  .pwd-illustration {
    width: 100%;
    padding: 28px 24px;
  }
  .pwd-card :deep(.el-card__body) {
    padding: 20px;
  }
}
</style>