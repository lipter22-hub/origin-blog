<script setup>
/**
 * AI 助手侧边抽屉 — 右侧滑出，不遮挡阅读区域
 */
import { ref, nextTick, watch } from 'vue'
import { useAiChatStore } from '@/stores/aiChat'
import { getToken } from '@/utils/token'

const props = defineProps({ visible: Boolean })
const emit = defineEmits(['update:visible'])
const chat = useAiChatStore()

const { messages } = chat
const input = ref('')
const loading = ref(false)

const welcomeMsg = { role: 'assistant', content: '你好！我是 CMS AI 助手 👋\n\n可以帮你：\n• 查找/管理文章\n• 解释代码/术语\n• 操作管理后台\n\n试试对我说："帮我找最近的热门文章" 🚀' }

watch(() => props.visible, (v) => {
  if (v) nextTick(() => document.getElementById('ai-drawer-input')?.focus())
})

async function send() {
  const q = input.value.trim()
  if (!q || loading.value) return
  chat.addMessage({ role: 'user', content: q })
  input.value = ''
  loading.value = true
  // 滚动到用户消息
  nextTick(() => {
    const el = document.getElementById('ai-drawer-body')
    if (el) el.scrollTop = el.scrollHeight
  })

  const token = getToken()
  try {
    const res = await fetch('/api/public/ai/assistant', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify({ question: q }),
    })
    const data = await res.json()
    if (!res.ok || data.code !== 200) {
      if (res.status === 401) throw new Error('unauthorized')
      throw new Error(data.msg || 'server error')
    }
    chat.addMessage({ role: 'assistant', content: data.data?.answer || '处理完成' })
  } catch (e) {
    chat.addMessage({ role: 'assistant', content: e.message === 'unauthorized' ? '请先登录后使用 AI 助手' : '抱歉，AI 服务暂时不可用' })
  } finally {
    loading.value = false
    // 等 DOM 渲染完再滚（v-html 需要浏览器解析，nextTick 不够）
    setTimeout(() => {
      const el = document.getElementById('ai-drawer-body')
      if (el) { el.scrollTop = el.scrollHeight; el.scrollIntoView({ block: 'end' }) }
    }, 100)
    try { localStorage.setItem('ai_chat_messages', JSON.stringify(messages.slice(-100))) } catch {}
  }
}

/** 将用户输入/AI响应转为安全 HTML：先转义防 XSS，再应用允许的格式 */
function formatMsg(text) {
  // 1. 先转义所有 HTML 标签
  let safe = text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
  // 2. Markdown 链接 [文字](/article/123) → <a>（只允许 / 开头的相对路径，防钓鱼）
  safe = safe.replace(/\[([^\]]+)\]\((\/[^)]+)\)/g, '<a href="$2" style="color:#1e80ff;text-decoration:underline" target="_blank">$1</a>')
  // 3. 安全格式化（**粗体**、`代码`、换行）
  return safe
    .replace(/\*\*(.*?)\*\*/g, '<b>$1</b>')
    .replace(/`(.*?)`/g, '<code>$1</code>')
    .replace(/\n/g, '<br>')
}
</script>

<template>
  <el-drawer
    :model-value="visible"
    @update:model-value="emit('update:visible', $event)"
    direction="rtl"
    size="420px"
    :z-index="2000"
    title="AI 助手"
  >
    <div class="ai-drawer-container">
      <div class="ai-drawer-body" id="ai-drawer-body">
        <div v-if="messages.length === 0" class="ai-welcome" v-html="formatMsg(welcomeMsg.content)"></div>
        <div v-for="(m, i) in messages" :key="i" class="ai-msg" :class="m.role">
          <div class="ai-bubble" v-html="formatMsg(m.content)"></div>
        </div>
        <div v-if="loading" class="ai-msg assistant">
          <div class="ai-bubble loading-dots">...</div>
        </div>
      </div>
    </div>
    <template #footer>
      <div class="ai-input">
        <input id="ai-drawer-input" v-model="input" placeholder="输入问题（限500字）..." maxlength="500" @keyup.enter="send" :disabled="loading" />
        <button @click="send" :disabled="loading || !input.trim()">发送</button>
      </div>
    </template>
  </el-drawer>
</template>

<style scoped>
.ai-drawer-container { display:flex; flex-direction:column; height:calc(100vh - 160px) }
.ai-drawer-body { flex:1; overflow-y:auto; padding:8px 4px; display:flex; flex-direction:column; gap:10px }
.ai-welcome { font-size:13px; color:var(--text-secondary); line-height:1.8; background:var(--ai-accent-light); padding:16px; border-radius:12px; border-left:3px solid var(--ai-accent-border) }
.ai-msg { display:flex }
.ai-msg.user { justify-content:flex-end }
.ai-bubble { max-width:85%; padding:10px 14px; border-radius:14px; font-size:14px; line-height:1.65; white-space:pre-wrap; word-break:break-word }
.ai-msg.user .ai-bubble { background:var(--ai-bubble-user); color:#fff; border-bottom-right-radius:4px }
.ai-msg.assistant .ai-bubble { background:var(--bg-secondary); color:var(--text-primary); border-bottom-left-radius:4px }
.loading-dots { color:var(--text-placeholder); font-size:14px; letter-spacing:2px }
.ai-input { display:flex; gap:8px; width:100% }
.ai-input input { flex:1; border:1px solid var(--border-light); border-radius:20px; padding:8px 14px; font-size:14px; outline:none; background:var(--bg-secondary); color:var(--text-primary) }
.ai-input button { background:var(--ai-btn); color:#fff; border:none; border-radius:20px; padding:8px 18px; font-size:13px; cursor:pointer; white-space:nowrap }
.ai-input button:disabled { opacity:0.5; cursor:default }
</style>
