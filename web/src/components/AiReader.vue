<script setup>
/**
 * AI 阅读助手 — 文章详情页右侧浮动面板
 * <p>
 * 选中文字 → 点击"解释"或"总结" → AI 返回结果。
 * 也可以直接在底部输入框向 AI 提问文章相关内容。
 * </p>
 */
import { ref, watch, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/api/request'
import { askRag } from '@/api/public'

const props = defineProps({
  /** 文章全文纯文本（去 HTML 标签） */
  articleText: { type: String, default: '' },
})

/** 当前选中的文本 */
const selectedText = ref('')
/** 面板是否展开 */
const expanded = ref(false)
/** AI 返回结果 */
const result = ref('')
/** 加载中 */
const loading = ref(false)
/** 操作类型 */
const actionType = ref('')
/** 提问输入 */
const question = ref('')

/** 监听全局文本选中 */
function onTextSelected() {
  const sel = window.getSelection()
  const text = sel ? sel.toString().trim() : ''
  if (text && text.length >= 2 && text.length <= 1000) {
    selectedText.value = text
  }
}

/** 点击"解释" */
async function handleExplain() {
  if (!selectedText.value) return
  await callAi('explain_term', selectedText.value)
}

/** 点击"总结" */
async function handleSummarize() {
  if (!selectedText.value) return
  await callAi('summarize_chapter', selectedText.value)
}

/** 提问（RAG 知识库检索） */
async function handleAsk() {
  const q = question.value.trim()
  if (!q) return
  loading.value = true
  actionType.value = '回答'
  result.value = ''
  try {
    const res = await askRag(q)
    if (res.data?.answer) result.value = res.data.answer
    else if (res.data) result.value = res.data
  } catch {
    result.value = 'AI 服务繁忙，请稍后重试'
  } finally {
    loading.value = false
    question.value = ''
  }
}

/** 通用 AI 调用 */
async function callAi(action, content) {
  loading.value = true
  actionType.value = action === 'explain_term' ? '解释' : '总结'
  result.value = ''
  try {
    const res = await request({ url: '/public/ai/write', method: 'post', data: { action, content } })
    if (res.data?.result) result.value = res.data.result
    else if (res.data) result.value = res.data
  } catch {
    result.value = 'AI 服务繁忙，请稍后重试'
  } finally { loading.value = false }
}

/** 关闭面板 */
function close() {
  expanded.value = false
  selectedText.value = ''
  result.value = ''
}

// 监听选中文字变化
onMounted(() => {
  document.addEventListener('mouseup', onTextSelected)
  document.addEventListener('keyup', onTextSelected)
})

onBeforeUnmount(() => {
  document.removeEventListener('mouseup', onTextSelected)
  document.removeEventListener('keyup', onTextSelected)
})
</script>

<template>
  <!-- 折叠态：浮动圆形按钮 -->
  <div v-if="!expanded && selectedText" class="ai-reader-float" @click="expanded = true">
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
      <path d="M12 2a4 4 0 014 4c0 2-2 3-4 6-2-3-4-4-4-6a4 4 0 014-4z"/>
      <path d="M8 14c-2 1-4 2-4 3 0 2 4 3 8 3s8-1 8-3c0-1-2-2-4-3"/>
    </svg>
    <span class="ai-float-text">AI 阅读</span>
  </div>

  <!-- 展开态：面板 -->
  <div v-if="expanded" class="ai-reader-panel">
    <div class="arp-header">
      <span class="arp-title">🤖 AI 阅读助手</span>
      <button class="arp-close" @click="close">✕</button>
    </div>

    <!-- 选中文本预览 -->
    <div v-if="selectedText" class="arp-selected">
      <div class="arp-selected-label">已选中：</div>
      <div class="arp-selected-text">{{ selectedText.substring(0, 80) }}{{ selectedText.length > 80 ? '...' : '' }}</div>
    </div>

    <!-- 操作按钮 -->
    <div class="arp-actions" v-if="selectedText">
      <el-button size="small" @click="handleExplain" :loading="loading && actionType === '解释'">解释术语</el-button>
      <el-button size="small" @click="handleSummarize" :loading="loading && actionType === '总结'">总结要点</el-button>
    </div>

    <!-- 结果 -->
    <div v-if="result" class="arp-result">
      <div class="arp-result-label">{{ actionType }}结果：</div>
      <div class="arp-result-text">{{ result }}</div>
    </div>

    <!-- 加载 -->
    <div v-if="loading" style="text-align:center;padding:20px;color:var(--text-secondary)">
      AI 正在分析...
    </div>

    <!-- 提问区 -->
    <div class="arp-ask">
      <el-input
        v-model="question"
        placeholder="向 AI 提问文章相关内容..."
        size="small"
        @keyup.enter="handleAsk"
      >
        <template #append>
          <el-button :icon="null" @click="handleAsk" :loading="loading && actionType === '回答'" size="small">提问</el-button>
        </template>
      </el-input>
    </div>
  </div>
</template>

<style scoped>
/* 浮动按钮 */
.ai-reader-float {
  position:fixed; right:24px; bottom:120px; z-index:900;
  display:flex; align-items:center; gap:6px;
  background:linear-gradient(135deg, #8b5cf6, #6d28d9); color:#fff;
  padding:12px 18px; border-radius:24px; cursor:pointer;
  box-shadow:0 4px 16px rgba(139,92,246,0.35); transition:all 0.2s;
  font-size:14px; font-weight:500
}
.ai-reader-float:hover { transform:translateY(-2px); box-shadow:0 6px 20px rgba(139,92,246,0.45) }
.ai-float-text { font-size:13px }

/* 展开面板 */
.ai-reader-panel {
  position:fixed; right:24px; bottom:80px; z-index:901;
  width:320px; max-height:480px; overflow-y:auto;
  background:var(--bg-card); border-radius:16px;
  box-shadow:0 8px 32px rgba(0,0,0,0.12); padding:20px;
  border:1px solid var(--border-card)
}
.arp-header { display:flex; justify-content:space-between; align-items:center; margin-bottom:14px }
.arp-title { font-size:16px; font-weight:700; color:var(--text-primary) }
.arp-close { background:none; border:none; font-size:18px; cursor:pointer; color:var(--text-secondary); padding:4px }
.arp-close:hover { color:var(--text-primary) }
.arp-selected { margin-bottom:12px }
.arp-selected-label { font-size:12px; color:var(--text-secondary); margin-bottom:4px }
.arp-selected-text { font-size:13px; color:var(--text-primary); background:var(--bg-secondary); padding:8px 12px; border-radius:8px; line-height:1.5 }
.arp-actions { display:flex; gap:8px; margin-bottom:12px }
.arp-result { margin-bottom:12px }
.arp-result-label { font-size:12px; color:#8b5cf6; font-weight:600; margin-bottom:4px }
.arp-result-text { font-size:14px; color:var(--text-primary); line-height:1.7; background:rgba(139,92,246,0.04); padding:10px 12px; border-radius:8px; border-left:3px solid #8b5cf6 }
.arp-ask { margin-top:8px; padding-top:12px; border-top:1px solid var(--border-light) }
</style>
