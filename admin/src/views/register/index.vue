<template>
  <div class="register-page">
    <div class="register-banner">
      <div class="banner-content">
        <div class="banner-logo">
          <div class="logo-icon">
            <span class="logo-text">CMS</span>
          </div>
          <h1 class="banner-title">加入 CMS 管理系统</h1>
          <p class="banner-desc">注册账号，开启高效内容管理之旅</p>
        </div>
        <div class="banner-features">
          <div class="feature-item">
            <el-icon :size="22"><Edit /></el-icon>
            <span>文章管理</span>
          </div>
          <div class="feature-item">
            <el-icon :size="22"><PieChart /></el-icon>
            <span>数据统计</span>
          </div>
          <div class="feature-item">
            <el-icon :size="22"><Avatar /></el-icon>
            <span>用户管理</span>
          </div>
          <div class="feature-item">
            <el-icon :size="22"><Setting /></el-icon>
            <span>系统配置</span>
          </div>
        </div>
      </div>
      <div class="banner-decoration">
        <div class="circle circle-1"></div>
        <div class="circle circle-2"></div>
        <div class="circle circle-3"></div>
      </div>
    </div>

    <div class="register-form-area">
      <div class="form-wrapper">
        <div class="form-header">
          <h2>用户注册</h2>
          <p>填写信息创建您的账号</p>
        </div>

        <el-form :model="form" :rules="rules" ref="formRef" class="register-form">
          <el-form-item prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入用户名"
              :prefix-icon="User"
              size="large"
            />
          </el-form-item>

          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              placeholder="请输入密码（至少6位）"
              :prefix-icon="Lock"
              size="large"
            />
          </el-form-item>

          <el-form-item prop="confirmPassword">
            <el-input
              v-model="form.confirmPassword"
              type="password"
              show-password
              placeholder="请再次输入密码"
              :prefix-icon="Lock"
              size="large"
            />
          </el-form-item>

          <el-form-item prop="nickname">
            <el-input
              v-model="form.nickname"
              placeholder="请输入昵称（选填）"
              :prefix-icon="UserFilled"
              size="large"
            />
          </el-form-item>

          <el-form-item prop="email">
            <div class="email-row">
              <el-input
                v-model="form.email"
                placeholder="请输入邮箱"
                :prefix-icon="Message"
                size="large"
              />
              <el-button
                :disabled="captchaDisabled"
                @click="sendEmailCode"
                class="send-code-btn"
              >
                {{ captchaText }}
              </el-button>
            </div>
          </el-form-item>

          <el-form-item prop="captchaCode">
            <el-input
              v-model="form.captchaCode"
              placeholder="请输入邮箱验证码"
              :prefix-icon="Key"
              size="large"
            />
          </el-form-item>

          <el-form-item prop="phone">
            <el-input
              v-model="form.phone"
              placeholder="请输入手机号"
              :prefix-icon="Phone"
              size="large"
            />
          </el-form-item>

          <el-form-item>
            <el-button
              type="primary"
              size="large"
              class="register-btn"
              :loading="loading"
              @click="handleRegister"
              round
            >
              注 册
            </el-button>
          </el-form-item>

          <div class="form-footer">
            <span class="login-link" @click="goToLogin">
              已有账号？<span class="link-text">立即登录</span>
            </span>
          </div>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, UserFilled, Message, Key, Phone, Edit, PieChart, Avatar, Setting } from '@element-plus/icons-vue'
import { register, sendRegisterCode } from '@/api/auth'

const router = useRouter()
const formRef = ref()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  nickname: '',
  email: '',
  phone: '',
  captchaCode: '',
})

const captchaDisabled = ref(false)
const captchaText = ref('获取验证码')
let timer = null

const validateConfirm = (rule, value, callback) => {
  if (value !== form.password) {
    callback(new Error('两次输入密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能小于6位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' },
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' },
  ],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }],
}

const sendEmailCode = async () => {
  if (!form.email) {
    ElMessage.warning('请先填写邮箱')
    return
  }
  if (!/^[^\s@]+@([^\s@.,]+\.)+[^\s@.,]{2,}$/.test(form.email)) {
    ElMessage.warning('邮箱格式不正确')
    return
  }
  try {
    const res = await sendRegisterCode({ email: form.email })
    if (res.code === 200) {
      ElMessage.success('验证码已发送至邮箱')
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

const handleRegister = async () => {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    const res = await register({
      username: form.username,
      password: form.password,
      nickname: form.nickname,
      email: form.email,
      phone: form.phone,
      captchaCode: form.captchaCode,
    })
    if (res.code === 200) {
      ElMessage.success('注册成功，请登录')
      router.push('/login')
    } else {
      ElMessage.error(res.msg || '注册失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '注册失败，请检查网络')
  } finally {
    loading.value = false
  }
}

const goToLogin = () => {
  router.push('/login')
}

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.register-page {
  display: flex;
  height: 100vh;
  overflow: hidden;
}

/* ========== 左侧品牌区 ========== */
.register-banner {
  flex: 1;
  background: linear-gradient(135deg, #2b3a4a 0%, #304156 40%, #1890ff 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
}

.banner-content {
  position: relative;
  z-index: 1;
  text-align: center;
  padding: 40px;
}

.banner-logo {
  margin-bottom: 48px;
}

.logo-icon {
  display: inline-block;
  width: 80px;
  height: 80px;
  line-height: 80px;
  background: rgba(255, 255, 255, 0.15);
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-radius: 20px;
  backdrop-filter: blur(10px);
  margin-bottom: 24px;
}

.logo-text {
  color: #fff;
  font-size: 28px;
  font-weight: 800;
  letter-spacing: 3px;
}

.banner-title {
  font-size: 28px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 12px;
  letter-spacing: 2px;
}

.banner-desc {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.7);
  letter-spacing: 1px;
}

.banner-features {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 32px;
  margin-top: 16px;
}

.feature-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  color: rgba(255, 255, 255, 0.8);
  font-size: 13px;
  transition: all 0.3s;
}

.feature-item:hover {
  color: #fff;
  transform: translateY(-2px);
}

/* 装饰圆形 */
.banner-decoration {
  position: absolute;
  inset: 0;
}

.circle {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.05);
}

.circle-1 {
  width: 400px;
  height: 400px;
  top: -150px;
  right: -100px;
}

.circle-2 {
  width: 300px;
  height: 300px;
  bottom: -100px;
  left: -80px;
}

.circle-3 {
  width: 200px;
  height: 200px;
  top: 50%;
  left: 60%;
  transform: translate(-50%, -50%);
  background: rgba(255, 255, 255, 0.03);
}

/* ========== 右侧表单区 ========== */
.register-form-area {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
}

.form-wrapper {
  width: 460px;
  max-height: 90vh;
  overflow-y: auto;
  padding: 40px 44px;
  background: #fff;
  border-radius: 16px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.06);
}

.form-header {
  text-align: center;
  margin-bottom: 32px;
}

.form-header h2 {
  font-size: 24px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}

.form-header p {
  font-size: 14px;
  color: #909399;
}

.register-form .el-form-item {
  margin-bottom: 18px;
}

.email-row {
  display: flex;
  gap: 12px;
}

.email-row .el-input {
  flex: 1;
}

.send-code-btn {
  flex-shrink: 0;
  height: 40px;
  border-radius: 8px;
}

.register-btn {
  width: 100%;
  height: 44px;
  font-size: 16px;
  letter-spacing: 4px;
  margin-top: 8px;
}

.form-footer {
  text-align: center;
  margin-top: 16px;
}

.login-link {
  font-size: 13px;
  color: #909399;
  cursor: pointer;
  user-select: none;
}

.link-text {
  color: #409eff;
  margin-left: 4px;
}

.login-link:hover .link-text {
  text-decoration: underline;
}

/* ========== 响应式 ========== */
@media (max-width: 768px) {
  .register-banner {
    display: none;
  }

  .form-wrapper {
    width: 90%;
    padding: 32px 28px;
  }
}
</style>