<template>
  <div class="login-page">
    <div class="login-banner">
      <div class="banner-content">
        <div class="banner-logo">
          <div class="logo-icon">
            <span class="logo-text">CMS</span>
          </div>
          <h1 class="banner-title">CMS 后台管理系统</h1>
          <p class="banner-desc">高效 · 简洁 · 专业的内容管理平台</p>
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

    <div class="login-form-area">
      <div class="form-wrapper">
        <div class="form-header">
          <h2>欢迎登录</h2>
          <p>请输入您的账号信息</p>
        </div>

        <el-form :model="form" :rules="rules" ref="formRef" class="login-form">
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
              placeholder="请输入密码"
              :prefix-icon="Lock"
              size="large"
            />
          </el-form-item>

          <el-form-item prop="captchaCode">
            <div class="captcha-row">
              <el-input
                v-model="form.captchaCode"
                placeholder="验证码"
                size="large"
              />
              <div class="captcha-img-box" @click="refreshCaptcha" title="点击刷新验证码">
                <img v-if="captchaUrl" :src="captchaUrl" class="captcha-img" />
                <el-icon v-else :size="24" class="captcha-loading"><Loading /></el-icon>
              </div>
            </div>
          </el-form-item>

          <el-form-item>
            <el-button
              type="primary"
              size="large"
              class="login-btn"
              :loading="loading"
              @click="handleLogin"
              round
            >
              登 录
            </el-button>
          </el-form-item>

          
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Edit, PieChart, Avatar, Setting, Loading } from '@element-plus/icons-vue'
import { setToken } from '@/utils/token'
import { useUserStore } from '@/stores/user'
import { login } from '@/api/auth'
import axios from 'axios'
import { addDynamicRoutes } from '@/router/dynamic'

const router = useRouter()
const userStore = useUserStore()
const formRef = ref()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
  captchaCode: '',
  captchaKey: '',
})

onMounted(() => {
  refreshCaptcha()
})

const captchaUrl = ref('')
const refreshCaptcha = async () => {
  try {
    const res = await axios.get('/api/auth/captcha', {
      responseType: 'blob',
    })
    const key = res.headers['captcha-key']
    form.captchaKey = key
    const url = URL.createObjectURL(res.data)
    captchaUrl.value = url
  } catch (err) {
    console.error('获取验证码失败', err)
  }
}

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const handleLogin = async () => {
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    const res = await login({
      username: form.username,
      password: form.password,
      captchaCode: form.captchaCode,
      captchaKey: form.captchaKey,
    })
    if (res.code === 200) {
      const { token, avatar, nickName, role, menus, permissions } = res.data
      setToken(token)
      userStore.setUserInfo({
        username: form.username,
        nickname: nickName,
        avatar,
        role,
        token,
        menus,
        permissions,
      })
      await addDynamicRoutes(menus)
      ElMessage.success('登录成功')
      router.push('/')
    } else {
      ElMessage.error(res.msg || '登录失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '登录失败，请检查网络')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  display: flex;
  height: 100vh;
  overflow: hidden;
}

/* ========== 左侧品牌区 ========== */
.login-banner {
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
.login-form-area {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
}

.form-wrapper {
  width: 400px;
  padding: 48px 40px;
  background: #fff;
  border-radius: 16px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.06);
}

.form-header {
  text-align: center;
  margin-bottom: 36px;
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

.login-form .el-form-item {
  margin-bottom: 22px;
}

/* 验证码行 */
.captcha-row {
  display: flex;
  gap: 12px;
}

.captcha-row .el-input {
  flex: 1;
}

.captcha-img-box {
  width: 110px;
  height: 40px;
  border-radius: 8px;
  border: 1px solid #dcdfe6;
  overflow: hidden;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #fafafa;
  transition: border-color 0.3s;
  flex-shrink: 0;
}

.captcha-img-box:hover {
  border-color: #409eff;
}

.captcha-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.captcha-loading {
  color: #c0c4cc;
}

.login-btn {
  width: 100%;
  height: 44px;
  font-size: 16px;
  letter-spacing: 4px;
  margin-top: 8px;
}

/* ========== 响应式 ========== */
@media (max-width: 768px) {
  .login-banner {
    display: none;
  }

  .form-wrapper {
    width: 90%;
    padding: 36px 28px;
  }
}
</style>