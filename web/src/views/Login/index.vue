<script setup>
/**
 * 用户端登录/注册页
 * 复用 cms_user 表账号体系
 * 登录安全：同一用户名连续失败 3 次 → 弹出图片验证码，登录成功后清除计数
 * 注册需通过邮箱验证码校验
 * 登录成功后将 Token 和用户信息存入 Pinia，跳转首页
 */
import { ref, reactive, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { User, Lock, Message, Iphone, Clock, Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { login, register, sendRegisterCode, getCaptcha } from '@/api/public'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

/** 当前模式：true=注册，false=登录 */
const isRegister = ref(false)

/** 表单引用，用于手动触发校验 */
const formRef = ref(null)

/** 登录/注册按钮 loading 状态 */
const loading = ref(false)

/** 邮箱验证码发送按钮状态 */
const captchaDisabled = ref(false)
const captchaText = ref('获取验证码')
let captchaTimer = null

/** 登录失败累计次数（本地追踪，用于判断是否显示图片验证码） */
const loginFailCount = ref(0)

/** 图片验证码唯一标识 key（从后端响应头获取） */
const captchaKey = ref('')

/** 图片验证码 blob URL（供 <img> 展示） */
const captchaImgSrc = ref('')

/** 图片验证码加载中状态 */
const captchaLoading = ref(false)

/**
 * 是否显示图片验证码区域
 * 后端阈值 ≥3 次，前端同步：本地失败计数 ≥3 时展示
 */
const showImageCaptcha = computed(() => loginFailCount.value >= 3)

/** 表单数据 */
const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  email: '',
  captchaCode: '',
  nickname: '',
  phone: '',
  gender: 0,
  birthday: '',
})

/** 登录模式的校验规则 */
const loginRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 2, message: '用户名至少 2 个字符', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 4, message: '密码至少 4 个字符', trigger: 'blur' },
  ],
}

/** 注册模式的校验规则 */
const registerRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 2, max: 50, message: '用户名长度需在 2~50 位之间', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 4, max: 100, message: '密码长度需在 4~100 位之间', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur',
    },
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
  ],
  captchaCode: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
  ],
  nickname: [
    { max: 50, message: '昵称长度不能超过 50 位', trigger: 'blur' },
  ],
  phone: [
    { max: 20, message: '手机号长度不能超过 20 位', trigger: 'blur' },
  ],
}

/** 当前生效的校验规则（根据模式切换） */
const currentRules = ref(loginRules)

/**
 * 切换登录/注册模式
 * 清空表单数据和校验状态
 */
function toggleMode() {
  isRegister.value = !isRegister.value
  currentRules.value = isRegister.value ? registerRules : loginRules
  form.username = ''
  form.password = ''
  form.confirmPassword = ''
  form.email = ''
  form.captchaCode = ''
  form.nickname = ''
  form.phone = ''
  form.gender = 0
  form.birthday = ''
  // 清除邮箱验证码倒计时
  if (captchaTimer) {
    clearInterval(captchaTimer)
    captchaTimer = null
  }
  captchaDisabled.value = false
  captchaText.value = '获取验证码'
  // 清除登录失败计数和图片验证码
  loginFailCount.value = 0
  captchaKey.value = ''
  // 释放旧的 blob URL，防止内存泄漏
  if (captchaImgSrc.value) {
    URL.revokeObjectURL(captchaImgSrc.value)
    captchaImgSrc.value = ''
  }
  // 重置表单校验状态
  formRef.value?.resetFields()
}

/**
 * 加载图片验证码
 * <p>
 * 调用后端 /public/auth/captcha 获取验证码图片 blob + captcha-key，
 * 将图片转为本地 blob URL 绑定到 <img> 标签展示。
 * 每次调用释放旧的 blob URL 防止内存泄漏
 * </p>
 */
async function loadCaptcha() {
  captchaLoading.value = true
  try {
    // 释放旧 blob URL
    if (captchaImgSrc.value) {
      URL.revokeObjectURL(captchaImgSrc.value)
    }
    const { blobUrl, captchaKey: key } = await getCaptcha()
    captchaImgSrc.value = blobUrl
    captchaKey.value = key
  } catch {
    // 加载失败不阻塞登录流程
  } finally {
    captchaLoading.value = false
  }
}

/**
 * 发送注册验证码到邮箱
 * 校验邮箱格式 → 调用 API → 开始 60 秒倒计时
 */
async function handleSendCode() {
  if (!form.email) {
    ElMessage.warning('请先填写邮箱地址')
    return
  }
  // 简单校验邮箱格式
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
    ElMessage.warning('邮箱格式不正确')
    return
  }
  captchaDisabled.value = true
  try {
    await sendRegisterCode(form.email)
    ElMessage.success('验证码已发送，请查收邮件')
    // 60 秒倒计时
    let countdown = 60
    captchaText.value = `${countdown}秒后重试`
    captchaTimer = setInterval(() => {
      countdown--
      captchaText.value = `${countdown}秒后重试`
      if (countdown <= 0) {
        clearInterval(captchaTimer)
        captchaTimer = null
        captchaDisabled.value = false
        captchaText.value = '重新获取'
      }
    }, 1000)
  } catch {
    captchaDisabled.value = false
    // 错误提示由 axios 拦截器统一处理
  }
}

/**
 * 执行登录
 * 1. 表单校验 → 2. 构建登录参数（含可选验证码） → 3. 调用登录 API → 4. 成功/失败处理
 * <p>
 * 失败累计 ≥3 次后自动显示图片验证码，成功则清除所有计数
 * </p>
 */
async function handleLogin() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    // 构建登录请求体
    const loginData = {
      username: form.username,
      password: form.password,
    }
    // 当图片验证码显示时，附加 captchaCode 和 captchaKey
    if (showImageCaptcha.value) {
      loginData.captchaCode = form.captchaCode
      loginData.captchaKey = captchaKey.value
    }

    const res = await login(loginData)
    if (res.data) {
      const { token, userId, nickname, avatar, role } = res.data
      userStore.setLoginData(
        { id: userId, nickname, avatar, role, username: form.username },
        token,
      )
      // 登录成功：重置失败计数和验证码
      loginFailCount.value = 0
      captchaKey.value = ''
      if (captchaImgSrc.value) {
        URL.revokeObjectURL(captchaImgSrc.value)
        captchaImgSrc.value = ''
      }
      ElMessage.success('登录成功')
      const redirect = route.query.redirect || '/'
      router.push(redirect)
    }
  } catch {
    // 登录失败：递增失败计数
    loginFailCount.value++
    // 达到阈值后自动加载验证码图片
    if (loginFailCount.value >= 3) {
      loadCaptcha()
      form.captchaCode = ''
    }
    // 错误提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

/**
 * 执行注册
 * 1. 表单校验 → 2. 构建注册数据 → 3. 调用注册 API → 4. 提示成功并切换到登录模式
 */
async function handleRegister() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    // 构建注册数据，必填 + 选填字段
    const registerData = {
      username: form.username,
      password: form.password,
      email: form.email,
      captchaCode: form.captchaCode,
    }
    // 选填字段：有值则传
    if (form.nickname.trim()) {
      registerData.nickname = form.nickname.trim()
    }
    if (form.phone.trim()) {
      registerData.phone = form.phone.trim()
    }
    if (form.gender && form.gender !== '0') {
      registerData.gender = Number(form.gender)
    }
    if (form.birthday) {
      registerData.birthday = form.birthday
    }
    await register(registerData)
    ElMessage.success('注册成功，请登录')
    // 切换到登录模式
    toggleMode()
  } catch {
    // 错误提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

/**
 * 统一的提交处理：根据当前模式分发到登录或注册
 */
function handleSubmit() {
  if (isRegister.value) {
    handleRegister()
  } else {
    handleLogin()
  }
}

/** 回首页 */
function goHome() {
  router.push('/')
}
</script>

<template>
  <div class="login-page">
    <!-- 左侧品牌展示区 -->
    <div class="login-banner">
      <div class="banner-content">
        <div class="banner-logo">
          <span class="logo-dot"></span>
          <h1 class="banner-title">源点</h1>
          <p class="banner-desc">回到知识源头，记录技术思考</p>
          <p class="banner-tagline">深度 · 思考 · 分享</p>
        </div>
      </div>
      <!-- 装饰圆形 -->
      <div class="banner-decoration">
        <div class="circle circle-1"></div>
        <div class="circle circle-2"></div>
        <div class="circle circle-3"></div>
      </div>
    </div>

    <!-- 右侧表单区 -->
    <div class="login-form-area">
      <div class="form-wrapper">
        <!-- 表单标题 -->
        <div class="form-header">
          <h2>{{ isRegister ? '创建账号' : '欢迎回来' }}</h2>
          <p>{{ isRegister ? '注册一个新账号开始探索' : '登录你的账号继续探索' }}</p>
        </div>

        <!-- 登录/注册表单 -->
        <el-form
          ref="formRef"
          :model="form"
          :rules="currentRules"
          class="login-form"
          @keyup.enter="handleSubmit"
        >
          <!-- 用户名（登录和注册共用） -->
          <el-form-item prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入用户名"
              :prefix-icon="User"
              size="large"
              maxlength="50"
            />
          </el-form-item>

          <!-- 邮箱（仅注册模式，必填） -->
          <el-form-item v-if="isRegister" prop="email">
            <el-input
              v-model="form.email"
              placeholder="请输入邮箱"
              :prefix-icon="Message"
              size="large"
              maxlength="100"
            />
          </el-form-item>

          <!-- 邮箱验证码（仅注册模式，必填） -->
          <el-form-item v-if="isRegister" prop="captchaCode">
            <div style="display: flex; gap: 10px;">
              <el-input
                v-model="form.captchaCode"
                placeholder="请输入邮箱验证码"
                :prefix-icon="Lock"
                size="large"
                style="flex: 1;"
                maxlength="6"
              />
              <el-button
                size="large"
                :disabled="captchaDisabled"
                @click="handleSendCode"
                style="min-width: 130px;"
              >
                {{ captchaText }}
              </el-button>
            </div>
          </el-form-item>

          <!-- 昵称（仅注册模式，选填） -->
          <el-form-item v-if="isRegister" prop="nickname">
            <el-input
              v-model="form.nickname"
              placeholder="昵称（选填，不填则默认为用户名）"
              :prefix-icon="User"
              size="large"
              maxlength="50"
            />
          </el-form-item>

          <!-- 手机号（仅注册模式，选填） -->
          <el-form-item v-if="isRegister" prop="phone">
            <el-input
              v-model="form.phone"
              placeholder="手机号（选填）"
              :prefix-icon="Iphone"
              size="large"
              maxlength="20"
            />
          </el-form-item>

          <!-- 性别（仅注册模式，选填） -->
          <el-form-item v-if="isRegister" label="性别">
            <el-radio-group v-model="form.gender" size="large">
              <el-radio :value="0">未知</el-radio>
              <el-radio :value="1">男</el-radio>
              <el-radio :value="2">女</el-radio>
            </el-radio-group>
          </el-form-item>

          <!-- 生日（仅注册模式，选填） -->
          <el-form-item v-if="isRegister" label="生日">
            <el-date-picker
              v-model="form.birthday"
              type="date"
              placeholder="选择生日（选填）"
              value-format="YYYY-MM-DD"
              size="large"
              style="width: 100%;"
            />
          </el-form-item>

          <!-- 密码 -->
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              :placeholder="isRegister ? '请输入密码（至少4位）' : '请输入密码'"
              :prefix-icon="Lock"
              size="large"
              maxlength="100"
            />
          </el-form-item>

          <!-- 确认密码（仅注册模式） -->
          <el-form-item v-if="isRegister" prop="confirmPassword">
            <el-input
              v-model="form.confirmPassword"
              type="password"
              show-password
              placeholder="请再次输入密码"
              :prefix-icon="Lock"
              size="large"
              maxlength="100"
            />
          </el-form-item>

          <!-- 图片验证码（登录模式，失败 ≥3 次后显示） -->
          <el-form-item v-if="!isRegister && showImageCaptcha" prop="captchaCode">
            <div style="display: flex; gap: 10px; align-items: center;">
              <el-input
                v-model="form.captchaCode"
                placeholder="请输入验证码"
                :prefix-icon="Lock"
                size="large"
                style="flex: 1;"
                maxlength="4"
              />
              <div style="min-width: 130px; height: 40px; cursor: pointer;" @click="loadCaptcha">
                <img
                  v-if="captchaImgSrc"
                  :src="captchaImgSrc"
                  alt="验证码"
                  style="height: 40px; width: 130px; border-radius: 6px; border: 1px solid #dcdfe6;"
                  title="点击刷新验证码"
                />
                <div v-else style="height: 40px; width: 130px; border-radius: 6px; background: var(--bg-secondary); display: flex; align-items: center; justify-content: center; color: #909399; font-size: 12px;">
                  点击加载
                </div>
              </div>
            </div>
          </el-form-item>

          <!-- 提交按钮 -->
          <el-form-item>
            <el-button
              type="primary"
              size="large"
              class="login-btn"
              :loading="loading"
              @click="handleSubmit"
              round
            >
              {{ loading ? (isRegister ? '注册中...' : '登录中...') : (isRegister ? '注 册' : '登 录') }}
            </el-button>
          </el-form-item>

          <!-- 底部链接 -->
          <div class="form-footer">
            <span class="toggle-link" @click="toggleMode">
              {{ isRegister ? '已有账号？去登录' : '没有账号？去注册' }}
            </span>
            <span class="home-link" @click="goHome">← 返回首页</span>
          </div>
        </el-form>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* ========== 页面整体布局 ========== */
.login-page {
  height: 100vh;
  display: flex;
  background: var(--bg-card);
  overflow: hidden;
}

/* ========== 左侧品牌展示区 ========== */
.login-banner {
  flex: 1;
  background: linear-gradient(135deg, #1e80ff 0%, #1866cc 50%, #0d3b7a 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
  padding: 60px;
}

.banner-content {
  position: relative;
  z-index: 2;
  max-width: 420px;
}

.banner-logo {
  margin-bottom: 32px;
}

.logo-dot {
  display: block;
  width: 56px;
  height: 56px;
  margin: 0 auto 16px;
  border-radius: 50%;
  background: linear-gradient(135deg, #1e80ff, #5fa6ff);
  position: relative;
}
.logo-dot::after {
  content: '';
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: var(--bg-card);
}

.banner-title {
  font-size: 32px;
  font-weight: 700;
  color: #fff;
  margin: 0 0 12px;
}

.banner-desc {
  font-size: 15px;
  color: rgba(255, 255, 255, 0.7);
  line-height: 1.6;
  margin: 0 0 16px;
}
.banner-tagline {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.45);
  letter-spacing: 6px;
  margin: 0;
}

.banner-features {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.feature-tag {
  background: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.85);
  font-size: 13px;
  padding: 6px 16px;
  border-radius: 20px;
  border: 1px solid rgba(255, 255, 255, 0.15);
}

/* 装饰圆形 */
.banner-decoration {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.circle {
  position: absolute;
  border-radius: 50%;
  opacity: 0.08;
}

.circle-1 {
  width: 400px;
  height: 400px;
  background: #1e80ff;
  top: -100px;
  right: -100px;
}

.circle-2 {
  width: 200px;
  height: 200px;
  background: #67c23a;
  bottom: 50px;
  left: -50px;
}

.circle-3 {
  width: 150px;
  height: 150px;
  background: #e6a23c;
  top: 50%;
  right: 30%;
}

/* ========== 右侧登录表单区 ========== */
.login-form-area {
  width: 480px;
  min-width: 480px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 60px;
}

.form-wrapper {
  width: 100%;
  max-width: 360px;
}

/* ---- 表单标题 ---- */
.form-header {
  text-align: center;
  margin-bottom: 36px;
}

.form-header h2 {
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 8px;
}

.form-header p {
  font-size: 14px;
  color: #909399;
  margin: 0;
}

/* ---- 表单 ---- */
.login-form :deep(.el-input--large) {
  font-size: 15px;
}

.login-form :deep(.el-input__wrapper) {
  border-radius: 10px;
}

.login-btn {
  width: 100%;
  font-size: 16px;
  letter-spacing: 4px;
  height: 46px;
}

/* ---- 底部链接 ---- */
.form-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
}

.toggle-link {
  font-size: 13px;
  color: #1e80ff;
  cursor: pointer;
  transition: opacity 0.2s;
}

.toggle-link:hover {
  opacity: 0.8;
}

.home-link {
  font-size: 13px;
  color: #909399;
  cursor: pointer;
  transition: color 0.2s;
}

.home-link:hover {
  color: #1e80ff;
}
</style>