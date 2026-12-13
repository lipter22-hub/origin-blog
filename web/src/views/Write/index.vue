<script setup>
/**
 * 用户端写作页 — 掘金风格简洁编辑器
 * 支持富文本（Quill）和 Markdown（md-editor-v3）双模式切换：
 * - 手动保存草稿 + 发布
 * - 30s 自动保存（仅当内容有变化且标题不为空时触发）
 * - 离开页面未保存提醒
 * - 编辑已有草稿（通过 ?edit=id 参数）
 */
import { ref, watch, onMounted, onBeforeUnmount, computed, nextTick } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { getCategories, createDraft, updateDraft, publishDraft, getAuthorSeries, addArticleToSeries, createSeries, getAllTags } from '@/api/public'
import request from '@/api/request'
import { QuillEditor } from '@vueup/vue-quill'
import '@vueup/vue-quill/dist/vue-quill.snow.css'
import { MdEditor } from 'md-editor-v3'
import 'md-editor-v3/lib/style.css'
import { marked } from 'marked'
import AiPanel from '@/components/AiPanel.vue'
import VersionHistory from '@/components/VersionHistory.vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

// 未登录 → 跳登录
if (!userStore.isLoggedIn) {
  router.replace({ path: '/login', query: { redirect: '/write' } })
}

/** 文章标题 */
const title = ref('')
/** 文章正文（HTML，富文本模式使用） */
const content = ref('')
/** Markdown 原文（Markdown 模式使用） */
const contentMarkdown = ref('')
/** 编辑模式：'richtext' | 'markdown' */
const editMode = ref('richtext')
/** 分类列表 */
const categories = ref([])
/** 选中的分类ID */
const categoryId = ref(null)
/** 封面图URL */
const cover = ref('')
/** 摘要 */
const summary = ref('')
/** 提交中（手动保存/发布时 loading） */
const submitting = ref(false)

// ========== 封面上传 ==========
/** 封面上传中标记 */
const coverUploading = ref(false)
/** 封面文件选择 input 引用 */
const coverFileInput = ref(null)
/** 是否显示 URL 输入框 */
const showCoverUrlInput = ref(false)

/** 处理封面图片上传 */
async function handleCoverUpload(e) {
  const file = e.target.files?.[0]
  if (!file) return
  // 仅允许图片
  if (!file.type.startsWith('image/')) {
    ElMessage.warning('请选择图片文件')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('图片大小不能超过 5MB')
    return
  }
  coverUploading.value = true
  try {
    const formData = new FormData()
    formData.append('file', file)
    const res = await request({ url: '/upload/attachment', method: 'post', data: formData, headers: { 'Content-Type': 'multipart/form-data' } })
    if (res.data?.url) {
      cover.value = res.data.url
      isDirty.value = true
      ElMessage.success('封面上传成功')
    }
  } catch {
    ElMessage.error('上传失败，请重试')
  } finally {
    coverUploading.value = false
    // 重置 input 以支持重复上传同一文件
    if (coverFileInput.value) coverFileInput.value.value = ''
  }
}

// ========== 系列相关 ==========
/** 当前用户的系列列表 */
const seriesList = ref([])
/** 选中的系列ID（null = 不归属任何系列） */
const selectedSeriesId = ref(null)

/** 定时发布时间（null = 立即发布） */
const scheduledPublishTime = ref(null)

/** 版本历史对话框 */
const showVersionHistory = ref(false)

/** Markdown 编辑器容器 ref（粘贴图片上传） */
const mdEditorRef = ref(null)

// ========== Markdown 图片粘贴上传 ==========

/**
 * 监听 Markdown 编辑器区域的 paste 事件
 * <p>
 * 检测剪贴板中的图片 → 上传 OSS → 插入 ![](url) 到光标位置。
 * 仅在 Markdown 模式下生效，富文本模式下 Quill 已有自己的图片粘贴逻辑。
 * </p>
 */
async function handleMdPaste(e) {
  if (editMode.value !== 'markdown') return
  const items = e.clipboardData?.items
  if (!items) return

  for (const item of items) {
    if (item.type.startsWith('image/')) {
      e.preventDefault()
      const file = item.getAsFile()
      if (!file || file.size > 10 * 1024 * 1024) {
        ElMessage.warning('图片大小不能超过 10MB')
        return
      }
      try {
        const formData = new FormData()
        formData.append('file', file)
        const res = await request({ url: '/upload/attachment', method: 'post', data: formData, headers: { 'Content-Type': 'multipart/form-data' } })
        if (res.data?.url) {
          const mdImg = `![](${res.data.url})`
          // 尝试插入到光标位置，失败则追加到末尾
          insertAtCursor(mdImg)
          isDirty.value = true
          ElMessage.success('图片已插入')
        }
      } catch {
        ElMessage.error('图片上传失败')
      }
      return // 一次粘贴只处理一张图片
    }
  }
}

/**
 * 在编辑器光标位置插入文本，或追加到末尾
 * <p>
 * md-editor-v3 基于 CodeMirror，其隐藏 textarea 的 selectionStart/selectionEnd 反映光标位置。
 * 如果无法获取光标位置（如编辑器未聚焦），则追加到 contentMarkdown 末尾。
 * </p>
 */
function insertAtCursor(text) {
  // 尝试通过 CodeMirror 实例插入（如果编辑器已聚焦）
  const textarea = document.querySelector('.md-editor textarea, .cm-editor textarea')
  if (textarea && document.activeElement && (document.activeElement === textarea || textarea.contains(document.activeElement) || document.activeElement.closest('.md-editor'))) {
    // CodeMirror 使用自己的 selection，直接操作 v-model 即可
    // 追加到末尾是最稳妥的方式
    contentMarkdown.value += '\n' + text
  } else {
    contentMarkdown.value += '\n' + text
  }
}

/** 注册/注销粘贴监听器 */
function setupMdPasteListener() {
  nextTick(() => {
    // 先移除旧监听器，避免重复注册
    const el = document.querySelector('.write-editor-md')
    if (el) {
      el.removeEventListener('paste', handleMdPaste)
      el.addEventListener('paste', handleMdPaste)
    }
  })
}

function tearDownMdPasteListener() {
  const el = document.querySelector('.write-editor-md')
  if (el) {
    el.removeEventListener('paste', handleMdPaste)
  }
}

// ========== 系列创建弹窗 ==========
/** 是否显示新建系列弹窗 */
const showSeriesDialog = ref(false)
/** 新建系列表单 */
const newSeriesForm = ref({ title: '', description: '' })
/** 新建系列提交中 */
const seriesSaving = ref(false)

/** 打开新建系列弹窗 */
function openSeriesDialog() {
  newSeriesForm.value = { title: '', description: '' }
  showSeriesDialog.value = true
}

/** 提交新建系列 */
async function handleCreateSeries() {
  if (!newSeriesForm.value.title.trim()) {
    ElMessage.warning('请输入系列名称')
    return
  }
  seriesSaving.value = true
  try {
    const res = await createSeries({
      title: newSeriesForm.value.title.trim(),
      description: newSeriesForm.value.description.trim() || null
    })
    if (res.data) {
      // 刷新系列列表
      if (userStore.user?.id) {
        const sRes = await getAuthorSeries(userStore.user.id)
        if (sRes.data) seriesList.value = sRes.data
      }
      // 自动选中刚创建的系列
      selectedSeriesId.value = res.data.id
      ElMessage.success('系列创建成功')
      showSeriesDialog.value = false
    }
  } catch { /* */ } finally {
    seriesSaving.value = false
  }
}

// ========== 标签相关 ==========
/** 全部可用标签列表 */
const allTags = ref([])
/** 已选中的标签ID列表 */
const selectedTagIds = ref([])

// ========== 自动保存相关状态 ==========
/** 当前草稿 ID（null = 还没保存过，首次自动/手动保存后获得） */
const draftId = ref(null)
/** 内容是否有未保存的修改 */
const isDirty = ref(false)
/** 上次保存时间文本（"HH:MM"），null 表示还没保存过 */
const lastSavedTime = ref(null)
/** 自动保存定时器句柄 */
let autoSaveTimer = null
/** 自动保存进行中标记，防止并发 */
const autoSaving = ref(false)

// ========== AI 面板相关 ==========
/** 编辑器中当前选中的文本 */
const selectedText = ref('')
/** 纯文本全文（AI 面板用，去除 HTML 标签，含标题） */
const fullContentPlain = computed(() => {
  const raw = editMode.value === 'markdown' ? contentMarkdown.value : content.value
  const plain = raw ? raw.replace(/<[^>]*>/g, '').replace(/&nbsp;/g, ' ').replace(/\s+/g, ' ').trim() : ''
  // 如果有标题，前置标题让 AI 更好理解上下文
  if (title.value.trim()) {
    return '标题：' + title.value.trim() + (plain ? '\n\n正文：' + plain : '')
  }
  return plain
})

/** 监听编辑器内文本选中事件 */
function onSelectionChange() {
  const sel = window.getSelection()
  if (sel && sel.toString().trim()) {
    selectedText.value = sel.toString().trim()
  } else {
    // 失去选中时不清空，保留上次选中内容（用户可能点击了 AI 面板按钮）
  }
}

/**
 * AI 面板 → 替换/插入文本到编辑器
 * <p>
 * 根据操作类型决定行为：
 * - polish/condense/tone/expand → 替换选中的那部分文本（而非全文）
 * - continue → 追加到末尾
 * - title_suggest → 由 setTitle 事件处理，不进此方法
 * </p>
 */
function handleAiInsert(text, action) {
  if (!text) return
  const isAppend = action === 'continue'
  const isPrepend = action === 'outline'  // 大纲放在文章开头
  if (editMode.value === 'markdown') {
    if (isPrepend) {
      // 大纲放在文章开头
      contentMarkdown.value = text + '\n\n' + contentMarkdown.value
    } else if (isAppend) {
      contentMarkdown.value += '\n\n' + text
    } else if (selectedText.value) {
      // 仅替换选中的部分
      contentMarkdown.value = contentMarkdown.value.replace(selectedText.value, text)
    } else {
      contentMarkdown.value = text
    }
  } else {
    if (isPrepend) {
      // 大纲放在文章开头
      content.value = '<p>' + text.replace(/\n/g, '</p><p>') + '</p>' + content.value
    } else if (isAppend) {
      content.value += '<p>' + text.replace(/\n/g, '</p><p>') + '</p>'
    } else if (selectedText.value) {
      // 仅替换选中的部分
      content.value = content.value.replace(selectedText.value, text)
    } else {
      content.value = text
    }
  }
  isDirty.value = true
}

/** AI 面板 → 设置标题 */
function handleAiSetTitle(newTitle) {
  if (!newTitle) return
  title.value = newTitle
  isDirty.value = true
}

/** AI 面板 → 设置分类（智能标签推荐） */
function handleAiSetCategory(catName) {
  if (!catName) return
  // 在分类列表中模糊匹配
  const match = categories.value.find(c => c.name.includes(catName) || catName.includes(c.name))
  if (match) {
    categoryId.value = match.id
    isDirty.value = true
  }
}

/** 版本回滚后重新加载编辑内容 */
async function handleVersionRollback() {
  if (!draftId.value) return
  try {
    const res = await request({ url: `/public/user/articles/${draftId.value}/edit`, method: 'get' })
    if (res.data) {
      title.value = res.data.title || ''
      if (res.data.contentMarkdown) {
        contentMarkdown.value = res.data.contentMarkdown
        editMode.value = 'markdown'
      } else {
        content.value = res.data.content || ''
        editMode.value = 'richtext'
      }
      isDirty.value = false
    }
  } catch (e) {
    console.error('回滚后加载失败', e)
    ElMessage.error('回滚后加载内容失败，请手动刷新页面')
  }
}

/** AI 面板 → 设置标签（智能标签推荐） */
function handleAiSetTags(tagNames) {
  if (!tagNames || !tagNames.length) return
  // 在现有标签库中模糊匹配
  const matchedIds = []
  tagNames.forEach(name => {
    const match = allTags.value.find(t => t.name.includes(name) || name.includes(t.name))
    if (match) matchedIds.push(match.id)
  })
  if (matchedIds.length) {
    selectedTagIds.value = matchedIds
    isDirty.value = true
  }
}

/** 富文本编辑器工具栏 */
const editorOptions = {
  modules: {
    toolbar: [
      ['bold', 'italic', 'underline', 'strike'],
      ['blockquote', 'code-block'],
      [{ header: 1 }, { header: 2 }],
      [{ list: 'ordered' }, { list: 'bullet' }],
      [{ indent: '-1' }, { indent: '+1' }],
      ['link', 'image'],
      ['clean']
    ]
  },
  placeholder: '开始写文章...',
  theme: 'snow'
}

/**
 * 将 Markdown 转换为 HTML
 * 使用 marked 库渲染，发布/保存时写入 content 字段供详情页展示
 */
function mdToHtml(md) {
  if (!md) return ''
  return marked.parse(md, { breaks: true, gfm: true })
}

/**
 * 构建要保存的 payload
 * Markdown 模式：content = 渲染后的 HTML，contentMarkdown = 原始 Markdown 文本
 * 富文本模式：content = 富文本 HTML，contentMarkdown = null
 */
function buildPayload() {
  const payload = {
    title: title.value.trim(),
    cover: cover.value || null,
    categoryId: categoryId.value || null,
    summary: summary.value.trim() || null,
    seriesId: selectedSeriesId.value || null,
    tagIds: selectedTagIds.value,
  }

  if (editMode.value === 'markdown') {
    payload.content = mdToHtml(contentMarkdown.value)
    payload.contentMarkdown = contentMarkdown.value
  } else {
    payload.content = content.value
    payload.contentMarkdown = null
  }

  // 定时发布时间（el-date-picker value-format="yyyy-MM-dd HH:mm:ss" 直接返回正确格式）
  if (scheduledPublishTime.value) {
    payload.scheduledPublishTime = scheduledPublishTime.value
  }

  return payload
}

/**
 * 执行自动保存（由定时器触发）
 * 仅在有 draftId + isDirty + 标题非空时执行
 */
async function handleAutoSave() {
  if (!isDirty.value || !title.value.trim() || autoSaving.value) return
  autoSaving.value = true
  try {
    if (draftId.value) {
      await updateDraft(draftId.value, buildPayload())
    } else {
      const res = await createDraft(buildPayload())
      if (res.data) draftId.value = res.data.id
    }
    isDirty.value = false
    lastSavedTime.value = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  } catch { /* 静默失败，下次定时器再试 */ } finally {
    autoSaving.value = false
  }
}

/** 脏状态追踪：任一编辑字段变化即标记未保存 */
watch([title, content, contentMarkdown, cover, categoryId, summary, selectedSeriesId, selectedTagIds], () => {
  isDirty.value = true
}, { deep: false })

// ========== 生命周期 ==========
onMounted(async () => {
  // 加载分类列表
  try {
    const res = await getCategories()
    if (res.data) categories.value = res.data
  } catch { /* */ }

  // 加载全部标签
  try {
    const res = await getAllTags()
    if (res.data) allTags.value = res.data
  } catch { /* */ }

  // 加载当前用户的系列列表
  if (userStore.user?.id) {
    try {
      const res = await getAuthorSeries(userStore.user.id)
      if (res.data) seriesList.value = res.data
    } catch { /* */ }
  }

  // 编辑模式：如果带 edit 参数，加载已有草稿/文章
  const editId = route.query.edit
  if (editId) {
    try {
      const res = await request({ url: `/public/user/articles/${editId}/edit`, method: 'get' })
      if (res.data) {
        draftId.value = Number(editId)
        title.value = res.data.title || ''
        cover.value = res.data.cover || ''
        summary.value = res.data.summary || ''
        categoryId.value = res.data.categoryId
        selectedTagIds.value = res.data.tagIds || []
        // 如果文章有 Markdown 原文 → 默认 Markdown 模式，否则富文本模式
        if (res.data.contentMarkdown) {
          editMode.value = 'markdown'
          contentMarkdown.value = res.data.contentMarkdown
        } else {
          editMode.value = 'richtext'
          content.value = res.data.content || ''
        }
        isDirty.value = false
      }
    } catch { /* */ }
  }

  // 监听文本选中事件（AI 面板用）
  document.addEventListener('mouseup', onSelectionChange)
  document.addEventListener('keyup', onSelectionChange)

  // 启动 30 秒自动保存定时器
  autoSaveTimer = setInterval(() => {
    if (isDirty.value && title.value.trim()) {
      handleAutoSave()
    }
  }, 30000)

  // 离开页面提醒
  window.addEventListener('beforeunload', beforeUnloadHandler)

  // Markdown 粘贴图片上传监听器
  setupMdPasteListener()
})

onBeforeUnmount(() => {
  if (autoSaveTimer) clearInterval(autoSaveTimer)
  document.removeEventListener('mouseup', onSelectionChange)
  document.removeEventListener('keyup', onSelectionChange)
  window.removeEventListener('beforeunload', beforeUnloadHandler)
  tearDownMdPasteListener()
})

/** beforeunload 处理器 */
function beforeUnloadHandler(e) {
  if (isDirty.value) {
    e.preventDefault()
    e.returnValue = '您有未保存的内容，确定离开吗？'
  }
}

/**
 * 切换编辑模式（带确认）
 * <p>
 * 两种模式的编辑器各自独立保存内容，切换不会自动转换格式。
 * 如果当前模式有未保存内容，弹出确认框提醒用户先保存。
 * </p>
 */
async function switchMode(mode) {
  if (editMode.value === mode) return

  // 检查当前模式是否有内容
  const hasContent = editMode.value === 'markdown'
    ? contentMarkdown.value.trim()
    : content.value.trim()

  if (hasContent) {
    try {
      await ElMessageBox.confirm(
        '切换编辑模式后当前的内容不会自动转换，建议先保存草稿再切换。确定要切换吗？',
        '切换编辑模式',
        { confirmButtonText: '切换', cancelButtonText: '取消', type: 'warning' }
      )
    } catch {
      return // 用户取消
    }
  }

  // 切换到新模式，保留另一模式的内容（用户切回来时还在）
  editMode.value = mode
  // 切换模式后重新注册粘贴监听器（Markdown 模式才生效）
  nextTick(() => setupMdPasteListener())
  // 如果之前没保存过，标记为脏（新模式下需保存）
  if (isDirty.value) {
    // 不清除 dirty 状态，用户需要保存
  }
}

// ========== 手动保存 ==========

/**
 * 手动保存草稿 / 发布文章
 * @param {boolean} publish - true=发布，false=保存草稿
 */
async function handleSave(publish = false) {
  if (!title.value.trim()) { ElMessage.warning('请输入文章标题'); return }

  // Markdown 模式下检查是否有内容
  if (editMode.value === 'markdown' && !contentMarkdown.value.trim()) {
    ElMessage.warning('请输入文章内容'); return
  }

  submitting.value = true
  try {
    const payload = buildPayload()

    if (publish) {
      if (!draftId.value) {
        const res = await createDraft(payload)
        if (res.data) draftId.value = res.data.id
      } else {
        await updateDraft(draftId.value, payload)
      }
      // 传递定时发布时间（后端判断：未来时间→保持草稿，null/过去→即时发布）
      await publishDraft(draftId.value, scheduledPublishTime.value || null)
      // 发布成功后，如果选择了系列，将文章加入系列
      if (selectedSeriesId.value && draftId.value) {
        try {
          await addArticleToSeries(selectedSeriesId.value, draftId.value)
        } catch { /* 静默失败 */ }
      }
      ElMessage.success('发布成功')
      isDirty.value = false
      router.push('/')
    } else {
      if (draftId.value) {
        await updateDraft(draftId.value, payload)
      } else {
        const res = await createDraft(payload)
        if (res.data) draftId.value = res.data.id
      }
      isDirty.value = false
      lastSavedTime.value = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
      ElMessage.success('草稿已保存')
    }
  } catch { /* 错误已在 request 拦截器中统一提示 */ } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="write-page">
    <!-- 顶部工具栏 -->
    <div class="write-toolbar">
      <span class="wt-back" @click="router.back()">← 返回</span>
      <span class="wt-title-hint">发布文章</span>

      <!-- 编辑模式切换 -->
      <div class="wt-mode-switch">
        <button
          class="mode-btn"
          :class="{ active: editMode === 'richtext' }"
          @click="switchMode('richtext')"
        >富文本</button>
        <button
          class="mode-btn"
          :class="{ active: editMode === 'markdown' }"
          @click="switchMode('markdown')"
        >Markdown</button>
      </div>

      <span v-if="lastSavedTime" class="wt-auto-save">已自动保存 {{ lastSavedTime }}</span>
      <span v-else-if="isDirty && draftId" class="wt-auto-save unsaved">未保存</span>
      <div class="wt-actions">
        <el-button v-if="draftId" size="small" @click="showVersionHistory = true" round>版本历史</el-button>
        <el-button @click="handleSave(false)" :loading="submitting" round>保存草稿</el-button>
        <el-button type="primary" @click="handleSave(true)" :loading="submitting" round>发布</el-button>
      </div>
    </div>

    <!-- 编辑区 -->
    <div class="write-container">
      <!-- 标题 -->
      <input
        v-model="title"
        class="write-title-input"
        placeholder="输入文章标题..."
        maxlength="100"
      />

      <!-- 元信息：两行布局 -->
      <div class="write-meta">
        <!-- 第一行：分类 / 标签 / 系列 / 封面 -->
        <div class="meta-row meta-row-primary">
          <div class="meta-item">
            <span class="meta-label">分类</span>
            <el-select v-model="categoryId" placeholder="选择分类" clearable size="small">
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </div>
          <div class="meta-item meta-tags">
            <span class="meta-label">标签</span>
            <el-select v-model="selectedTagIds" placeholder="文章标签" multiple clearable size="small">
              <el-option v-for="t in allTags" :key="t.id" :label="t.name" :value="t.id" />
            </el-select>
          </div>
          <div class="meta-item">
            <span class="meta-label">系列</span>
            <el-select v-model="selectedSeriesId" placeholder="归入系列" clearable size="small">
              <el-option v-for="s in seriesList" :key="s.id" :label="s.title" :value="s.id" />
            </el-select>
            <el-button size="small" circle class="meta-plus" @click="openSeriesDialog" title="新建系列">+</el-button>
          </div>
          <div class="meta-item meta-schedule">
            <span class="meta-label">定时</span>
            <el-date-picker
              v-model="scheduledPublishTime"
              type="datetime"
              placeholder="选发布时间（空则立即发布）"
              size="small"
              value-format="yyyy-MM-dd HH:mm:ss"
              :clearable="true"
            />
          </div>
          <div class="meta-item meta-cover">
            <span class="meta-label">封面</span>
            <input ref="coverFileInput" type="file" accept="image/*" style="display:none" @change="handleCoverUpload" />
            <div v-if="cover" class="cover-preview" @click="coverFileInput.click()">
              <img :src="cover" alt="封面预览" />
              <span class="cover-remove" @click.stop="cover=''">✕</span>
            </div>
            <div v-else class="cover-actions">
              <el-button size="small" :loading="coverUploading" @click="coverFileInput.click()">上传图片</el-button>
              <span class="cover-url-tip" @click="showCoverUrlInput = !showCoverUrlInput">或填 URL</span>
            </div>
          </div>
        </div>
        <el-input v-if="showCoverUrlInput" v-model="cover" placeholder="封面图URL" size="small" style="width:100%;margin-bottom:8px" clearable />
        <!-- 第二行：摘要 -->
        <div class="meta-row">
          <el-input v-model="summary" placeholder="写个摘要吸引读者…（可选，留空则发布时自动生成）" size="small" clearable />
        </div>
      </div>

      <!-- 富文本编辑器 -->
      <div v-if="editMode === 'richtext'" class="write-editor">
        <QuillEditor
          v-model:content="content"
          :options="editorOptions"
          contentType="html"
          style="min-height:500px"
        />
      </div>

      <!-- Markdown 编辑器 -->
      <div v-else class="write-editor write-editor-md">
        <MdEditor
          v-model="contentMarkdown"
          language="en-US"
          :toolbars="['bold', 'italic', 'strikethrough', 'title', '-', 'quote', 'code', 'unorderedList', 'orderedList', '-', 'link', 'image', 'table', '-', 'preview', 'fullscreen']"
          style="min-height:500px"
        />
      </div>
    </div>

    <!-- AI 写作工作台 -->
    <AiPanel
      :selected-text="selectedText"
      :full-content="fullContentPlain"
      @insert="handleAiInsert"
      @set-title="handleAiSetTitle"
      @set-category="handleAiSetCategory"
      @set-tags="handleAiSetTags"
    />

    <!-- 新建系列弹窗 -->
    <el-dialog v-model="showSeriesDialog" title="新建系列" width="420px" :close-on-click-modal="false">
      <el-form label-width="80px">
        <el-form-item label="系列名称" required>
          <el-input v-model="newSeriesForm.title" placeholder="例如：Spring Boot 实战" maxlength="50" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="newSeriesForm.description" type="textarea" :rows="3" placeholder="简单描述这个系列（可选）" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showSeriesDialog = false">取消</el-button>
        <el-button type="primary" :loading="seriesSaving" @click="handleCreateSeries">创建</el-button>
      </template>
    </el-dialog>

    <!-- 版本历史对话框 -->
    <VersionHistory
      v-model:visible="showVersionHistory"
      :article-id="draftId || 0"
      @rollback="handleVersionRollback"
    />
  </div>
</template>

<style scoped>
.write-page {
  min-height: 100vh;
  background: var(--bg-page);
}

.write-toolbar {
  position: sticky; top: 0; z-index: 100;
  display: flex; align-items: center; justify-content: space-between;
  height: 56px; padding: 0 24px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border-light);
}
.wt-back { font-size:14px; color:var(--text-secondary); cursor:pointer; }
.wt-back:hover { color:#1e80ff; }
.wt-title-hint { font-size:15px; font-weight:600; color:var(--text-primary); }
.wt-auto-save { font-size:12px; color:#67c23a; }
.wt-auto-save.unsaved { color:#e6a23c; }
.wt-actions { display:flex; gap:10px; }

/* 编辑模式切换按钮 */
.wt-mode-switch {
  display: flex;
  background: var(--bg-secondary);
  border-radius: 20px;
  padding: 3px;
  gap: 0;
}
.mode-btn {
  padding: 5px 16px;
  border: none;
  border-radius: 18px;
  background: transparent;
  cursor: pointer;
  font-size: 13px;
  font-weight: 500;
  color: var(--text-secondary);
  transition: all 0.2s;
}
.mode-btn.active {
  background: #1e80ff;
  color: #fff;
  box-shadow: 0 1px 4px rgba(30,128,255,0.3);
}
.mode-btn:hover:not(.active) {
  color: var(--text-primary);
}

.write-container {
  max-width: 900px; margin: 0 auto; padding: 32px 24px;
}

.write-title-input {
  width: 100%; border: none; outline: none;
  font-size: 32px; font-weight: 800; color: var(--text-primary);
  background: transparent;
  padding: 0 0 20px;
  letter-spacing: -0.02em;
  line-height: 1.3;
}
.write-title-input::placeholder { color: var(--text-placeholder); }

.write-meta {
  padding-bottom: 20px; margin-bottom: 20px;
  border-bottom: 1px solid var(--border-card);
}
.meta-row {
  display: flex; gap: 16px; align-items: center; flex-wrap: wrap;
}
.meta-row-primary {
  margin-bottom: 10px;
}
.meta-item {
  display: flex; align-items: center; gap: 6px;
}
.meta-label {
  font-size: 13px; color: var(--text-secondary);
  white-space: nowrap; user-select: none;
}
.meta-item .el-select { width: 130px; }
.meta-tags .el-select { width: 180px; }
.meta-plus {
  width: 22px; height: 22px; font-size: 13px;
  padding: 0; border-radius: 50%;
}

/* ---- 封面上传 ---- */
.meta-cover .cover-preview {
  position: relative; width: 52px; height: 52px;
  border-radius: 6px; overflow: hidden; cursor: pointer;
  border: 2px dashed var(--border-light); flex-shrink: 0;
}
.meta-cover .cover-preview img {
  width: 100%; height: 100%; object-fit: cover;
}
.cover-actions {
  display: flex; align-items: center; gap: 8px;
}
.cover-remove {
  position: absolute; top: 0; right: 0;
  width: 18px; height: 18px; line-height: 18px; text-align: center;
  background: rgba(0,0,0,0.55); color: #fff; font-size: 11px;
  border-radius: 0 0 0 6px; cursor: pointer;
}
.cover-remove:hover { background: #e74c3c; }
.cover-url-tip {
  font-size: 11px; color: var(--text-placeholder);
  cursor: pointer; white-space: nowrap;
}
.cover-url-tip:hover { color: #1e80ff; }

.write-editor {
  background: var(--bg-card);
  border-radius: 8px;
  overflow: hidden;
}
.write-editor :deep(.ql-toolbar) {
  border: 1px solid var(--border-light) !important;
  border-radius: 8px 8px 0 0;
  background: var(--bg-secondary);
}
.write-editor :deep(.ql-container) {
  border: 1px solid var(--border-light) !important;
  border-top: none !important;
  border-radius: 0 0 8px 8px;
  font-size: 17px;
  color: var(--text-primary);
  min-height: 500px;
}
.write-editor :deep(.ql-editor) {
  min-height: 500px;
  line-height: 2;
}
.write-editor :deep(.ql-editor.ql-blank::before) {
  color: var(--text-placeholder);
  font-style: normal;
}

/* Markdown 编辑器样式微调 */
.write-editor-md {
  border-radius: 8px;
}
.write-editor-md :deep(.md-editor) {
  border-radius: 8px;
  border: 1px solid var(--border-light);
}
.write-editor-md :deep(.md-editor-toolbar) {
  border-radius: 8px 8px 0 0;
}
</style>
