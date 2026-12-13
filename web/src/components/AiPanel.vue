<script setup>
/**
 * AI 写作工作台 — 可复用侧边面板
 * <p>
 * 挂在 Write 页面右侧，提供标题建议、润色、扩写、缩写、改语气、智能续写等功能。
 * 通过 props 接收当前选中文本和全文内容，emit insert 事件将 AI 结果回传给父组件。
 * </p>
 */
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { EditPen, MagicStick, SortUp, SortDown, Switch, DArrowRight, Loading, List, PriceTag } from '@element-plus/icons-vue'
import request from '@/api/request'

const props = defineProps({
  /** 当前选中的文本（或光标附近文本） */
  selectedText: { type: String, default: '' },
  /** 文章全文（标题建议和智能续写需要更大上下文） */
  fullContent: { type: String, default: '' },
})
const emit = defineEmits(['insert', 'setTitle', 'setCategory', 'setTags'])

/** 面板是否展开 */
const visible = ref(false)
/** AI 返回结果 */
const result = ref('')
/** 加载中 */
const loading = ref(false)
/** 当前执行的操作类型 */
const currentAction = ref('')
/** 语气选项 */
const toneType = ref('professional')

/** 功能按钮配置 */
const actions = [
  { key: 'title_suggest', label: '标题建议', icon: EditPen, tips: '根据全文推荐 5 个标题', needFull: true },
  { key: 'polish', label: '润色', icon: MagicStick, tips: '优化表达，不改原意', needFull: false },
  { key: 'expand', label: '扩写', icon: SortUp, tips: '扩展细节，2~3 倍长度', needFull: false },
  { key: 'condense', label: '缩写', icon: SortDown, tips: '精简核心要点', needFull: false },
  { key: 'tone', label: '改语气', icon: Switch, tips: '调整文字风格', needFull: false },
  { key: 'continue', label: '智能续写', icon: DArrowRight, tips: '从末尾接着写', needFull: true },
  { key: 'outline', label: '大纲生成', icon: List, tips: '根据标题和正文生成大纲', needFull: true },
  { key: 'auto_tag', label: '智能标签', icon: PriceTag, tips: '根据全文推荐标签和分类', needFull: true },
]

/**
 * 调用 AI 写作 API
 */
async function callAi(action, content) {
  loading.value = true
  currentAction.value = action
  result.value = ''
  try {
    const options = action === 'tone' ? toneType.value : null
    const res = await request({
      url: '/public/ai/write',
      method: 'post',
      data: { action, content, options },
    })
    if (res.data && res.data.result) {
      result.value = res.data.result
    } else {
      result.value = 'AI 未返回内容，请重试。'
    }
  } catch (e) {
    result.value = '请求失败，请检查网络后重试。'
  } finally {
    loading.value = false
  }
}

/**
 * 点击功能按钮
 */
function handleAction(action) {
  // 根据不同 action 决定使用选中文本还是全文
  let content
  if (action.needFull) {
    content = props.fullContent || props.selectedText
    if (!content.trim()) {
      ElMessage.warning('请先输入文章内容')
      return
    }
  } else {
    content = props.selectedText
    if (!content.trim()) {
      ElMessage.warning('请先在编辑器中选中一段文字')
      return
    }
  }
  callAi(action.key, content)
}

/**
 * 解析 auto_tag 返回结果，提取分类名
 */
function parseCategory(result) {
  const match = result.match(/分类[：:]\s*(.+)/)
  return match ? match[1].trim() : null
}

/**
 * 解析 auto_tag 返回结果，提取标签列表
 */
function parseTags(result) {
  const match = result.match(/标签[：:]\s*(.+)/)
  return match ? match[1].split(/[,，]/).map(t => t.trim()).filter(Boolean) : []
}

/** 应用 AI 推荐的分类 */
function handleApplyCategory() {
  const cat = parseCategory(result.value)
  if (cat) {
    emit('setCategory', cat)
    ElMessage.success(`分类已设为「${cat}」`)
  }
}

/** 应用 AI 推荐的标签 */
function handleApplyTags() {
  const tags = parseTags(result.value)
  if (tags.length) {
    emit('setTags', tags)
    ElMessage.success(`已匹配 ${tags.length} 个标签`)
  }
}

/**
 * 将结果替换/插入到编辑器
 * <p>
 * 标题建议 → emit setTitle 事件，其余 → emit insert 事件（含 action 类型供父组件区分替换/追加）
 * </p>
 */
function handleInsert() {
  if (!result.value) return
  if (currentAction.value === 'title_suggest') {
    const firstLine = result.value.split('\n')[0].replace(/^\d+[\.\)、]\s*/, '').trim()
    emit('setTitle', firstLine)
  } else {
    emit('insert', result.value, currentAction.value)
  }
  ElMessage.success('已插入')
  // 插入后清空结果，防止重复点击重复插入
  result.value = ''
  currentAction.value = ''
}

/** 切换面板 */
function toggle() {
  visible.value = !visible.value
}
</script>

<template>
  <!-- 浮动触发按钮 -->
  <div class="ai-trigger" :class="{ active: visible }" @click="toggle">
    <el-icon :size="20"><MagicStick /></el-icon>
    <span class="ai-trigger-text">AI</span>
  </div>

  <!-- 侧边面板 -->
  <Transition name="slide">
    <div v-if="visible" class="ai-panel">
      <div class="ai-panel-header">
        <h3>✨ 源点·灵感</h3>
        <span class="ai-panel-close" @click="visible = false">✕</span>
      </div>

      <!-- 功能按钮区 -->
      <div class="ai-actions">
        <button
          v-for="act in actions"
          :key="act.key"
          class="ai-action-btn"
          :class="{ active: currentAction === act.key }"
          :disabled="loading"
          @click="handleAction(act)"
          :title="act.tips"
        >
          <el-icon><component :is="act.icon" /></el-icon>
          <span>{{ act.label }}</span>
        </button>
      </div>

      <!-- 语气选择（仅改语气时显示） -->
      <div v-if="currentAction === 'tone'" class="ai-tone-select">
        <span class="tone-label">语气：</span>
        <el-radio-group v-model="toneType" size="small">
          <el-radio-button value="professional">专业</el-radio-button>
          <el-radio-button value="casual">轻松</el-radio-button>
          <el-radio-button value="inspirational">激昂</el-radio-button>
        </el-radio-group>
      </div>

      <!-- 结果展示区 -->
      <div class="ai-result" v-if="result || loading">
        <div class="ai-result-header">
          <span class="result-label">AI 生成结果</span>
          <el-button v-if="result && !loading && currentAction !== 'auto_tag'" type="primary" size="small" round @click="handleInsert">
            {{ currentAction === 'title_suggest' ? '应用标题' : currentAction === 'outline' ? '插入大纲' : currentAction === 'continue' ? '插入末尾' : '替换原文' }}
          </el-button>
        </div>
        <div class="ai-result-content" v-if="!loading">
          <div v-if="currentAction === 'title_suggest'" v-for="(line, i) in result.split('\n').filter(l => l.trim())" :key="i"
            class="title-suggest-item" @click="emit('setTitle', line.replace(/^\d+[\.\)、]\s*/, '').trim())">
            <span class="title-index">{{ i + 1 }}</span>
            <span>{{ line.replace(/^\d+[\.\)、]\s*/, '').trim() }}</span>
          </div>
          <div v-else-if="currentAction === 'auto_tag'" class="auto-tag-result">
            <div class="tag-result-tags" v-if="parseTags(result).length">
              <span class="tag-result-label">🏷 推荐标签：</span>
              <el-tag v-for="t in parseTags(result)" :key="t" size="small" effect="plain" round>{{ t }}</el-tag>
              <el-button size="small" type="primary" plain round @click="handleApplyTags">应用标签</el-button>
            </div>
            <div class="tag-result-cat" v-if="parseCategory(result)">
              <span class="tag-result-label">📁 推荐分类：</span>
              <el-tag type="success" size="small" effect="plain" round>{{ parseCategory(result) }}</el-tag>
              <el-button size="small" type="primary" plain round @click="handleApplyCategory">应用分类</el-button>
            </div>
          </div>
          <pre v-else>{{ result }}</pre>
        </div>
        <div class="ai-loading" v-else>
          <el-icon class="is-loading"><Loading /></el-icon>
          <span>AI 正在生成中...</span>
        </div>
      </div>

      <!-- 空状态提示 -->
      <div class="ai-empty" v-else>
        <p>选中编辑器中的文字，</p>
        <p>然后点击上方的功能按钮开始。</p>
      </div>
    </div>
  </Transition>
</template>

<style scoped>
/* ===== 浮动触发按钮 ===== */
.ai-trigger {
  position: fixed;
  right: 24px;
  top: 50%;
  transform: translateY(-50%);
  z-index: 200;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: 0 4px 15px rgba(102, 126, 234, 0.4);
  transition: all 0.3s;
  gap: 0;
}
.ai-trigger:hover {
  transform: translateY(-50%) scale(1.08);
  box-shadow: 0 6px 20px rgba(102, 126, 234, 0.5);
}
.ai-trigger.active {
  right: 340px;
}
.ai-trigger-text {
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 1px;
  margin-top: -2px;
}

/* ===== 侧边面板 ===== */
.ai-panel {
  position: fixed;
  right: 0;
  top: 0;
  bottom: 0;
  width: 320px;
  background: var(--bg-card);
  box-shadow: -2px 0 20px rgba(0, 0, 0, 0.1);
  z-index: 190;
  display: flex;
  flex-direction: column;
  overflow-y: auto;
}
.ai-panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 20px;
  border-bottom: 1px solid var(--border-light);
  flex-shrink: 0;
}
.ai-panel-header h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}
.ai-panel-close {
  font-size: 18px;
  color: var(--text-secondary);
  cursor: pointer;
  padding: 4px;
}
.ai-panel-close:hover { color: var(--text-primary); }

/* ===== 功能按钮 ===== */
.ai-actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  padding: 16px 20px;
  flex-shrink: 0;
}
.ai-action-btn {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 10px 12px;
  border: 1px solid var(--border-light);
  border-radius: 10px;
  background: var(--bg-card);
  cursor: pointer;
  font-size: 13px;
  color: var(--text-primary);
  transition: all 0.15s;
}
.ai-action-btn:hover:not(:disabled) {
  border-color: #667eea;
  background: rgba(102, 126, 234, 0.06);
  color: #667eea;
}
.ai-action-btn.active {
  border-color: #667eea;
  background: rgba(102, 126, 234, 0.1);
  color: #667eea;
  font-weight: 600;
}
.ai-action-btn:disabled {
  opacity: 0.5;
  cursor: default;
}

/* ===== 语气选择 ===== */
.ai-tone-select {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 20px 12px;
  flex-shrink: 0;
}
.tone-label {
  font-size: 13px;
  color: var(--text-secondary);
}

/* ===== 结果区 ===== */
.ai-result {
  flex: 1;
  padding: 0 20px 20px;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.ai-result-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  flex-shrink: 0;
}
.result-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-secondary);
}
.ai-result-content {
  flex: 1;
  overflow-y: auto;
  background: var(--bg-secondary);
  border-radius: 10px;
  padding: 14px 16px;
}
.ai-result-content pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 14px;
  line-height: 1.8;
  color: var(--text-primary);
}
.title-suggest-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 8px 0;
  border-bottom: 1px solid var(--border-card);
  cursor: pointer;
  transition: color 0.15s;
  font-size: 14px;
  line-height: 1.6;
}
.title-suggest-item:last-child { border-bottom: none; }
.title-suggest-item:hover { color: #667eea; }
.auto-tag-result .tag-hint {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--text-secondary);
  text-align: center;
}
.title-index {
  flex-shrink: 0;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: linear-gradient(135deg, #667eea, #764ba2);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-top: 1px;
}

/* ===== 加载 ===== */
.ai-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 40px 0;
  color: var(--text-secondary);
  font-size: 14px;
}

/* ===== 空状态 ===== */
.ai-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--text-placeholder);
  font-size: 14px;
  text-align: center;
  padding: 20px;
}
.ai-empty p { margin: 4px 0; }

/* ===== 过渡动画 ===== */
.slide-enter-active, .slide-leave-active {
  transition: transform 0.3s ease;
}
.slide-enter-from, .slide-leave-to {
  transform: translateX(100%);
}
</style>
