<script setup>
/**
 * 递归评论组件（用户端）
 * <p>
 * 借鉴管理端 CommentItem 设计——两层折叠机制：
 * 1. 深度折叠（depth≥2 时折叠，避免无限嵌套阶梯）
 * 2. 数量折叠（子评论超过2条时只显示前2条 + "展开更多"）
 * </p>
 */
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { ChatLineSquare, CaretRight, Star, MagicStick } from '@element-plus/icons-vue'
import { postComment, likeComment } from '@/api/public'
import { useUserStore } from '@/stores/user'
import request from '@/api/request'
import ReportDialog from '@/components/ReportDialog.vue'

const userStore = useUserStore()

const props = defineProps({
  comment: { type: Object, required: true },
  depth: { type: Number, default: 0 },
  foldDisabled: { type: Boolean, default: false },
})

const emit = defineEmits(['comment-submitted'])

/** 举报弹窗状态 */
const reportVisible = ref(false)

// ========== 深度折叠（depth≥2 时折叠） ==========
const MAX_DEPTH = 2
const depthFold = computed(() => props.depth >= MAX_DEPTH)
const isExpanded = ref(false)
function expand() { isExpanded.value = true }
function collapse() { isExpanded.value = false }

// ========== 数量折叠（超过2条只显示前2条） ==========
const INITIAL = 2
const STEP = 10
const displayCount = ref(INITIAL)
const visibleChildren = computed(() =>
  props.comment.children ? props.comment.children.slice(0, displayCount.value) : []
)
const remaining = computed(() => {
  if (!props.comment.children) return 0
  return Math.max(0, props.comment.children.length - displayCount.value)
})
const countFold = computed(() => remaining.value > 0)
/** 数量折叠是否已展开（显示超过初始条数） */
const isCountExpanded = computed(() => displayCount.value > INITIAL)
function expandMore() {
  if (!props.comment.children) return
  displayCount.value = Math.min(displayCount.value + STEP, props.comment.children.length)
}
/** 收起数量折叠（回到初始显示条数） */
function collapseCount() {
  displayCount.value = INITIAL
}

// ========== AI 回复 ==========
const aiReplyLoading = ref(false)

/** 调用 AI 生成回复建议 */
async function handleAiReply() {
  aiReplyLoading.value = true
  try {
    const res = await request({
      url: '/public/ai/write',
      method: 'post',
      data: {
        action: 'polish',
        content: `你是一位文章作者，需要回复读者的评论。请根据以下评论，生成一条友好、真诚、专业的回复（50字以内）：\n\n"${props.comment.content}"`,
        options: 'professional',
      },
    })
    if (res.data && res.data.result) {
      replyContent.value = res.data.result
      isReplying.value = true
    }
  } catch { /* */ } finally {
    aiReplyLoading.value = false
  }
}

// ========== 回复编辑器 ==========
const isReplying = ref(false)
const replyContent = ref('')
const replySubmitting = ref(false)
function toggleReply() { isReplying.value = !isReplying.value; if (!isReplying.value) replyContent.value = '' }
function cancelReply() { isReplying.value = false; replyContent.value = '' }

async function handleSubmitReply() {
  const content = replyContent.value.trim()
  if (!content) { ElMessage.warning('请输入回复内容'); return }
  replySubmitting.value = true
  try {
    const res = await postComment({
      articleId: props.comment.articleId, content,
      parentId: props.comment.id, replyToUserId: props.comment.userId,
    })
    if (res.code === 200) { ElMessage.success('回复成功'); cancelReply(); emit('comment-submitted') }
    else ElMessage.error(res.msg || '回复失败')
  } catch { /* axios 拦截器处理 */ } finally { replySubmitting.value = false }
}

// ========== 点赞 ==========
const liked = ref(false)
const likeCount = ref(props.comment.likeCount || 0)
const likeLoading = ref(false)
async function handleLike() {
  likeLoading.value = true
  try {
    const res = await likeComment(props.comment.id)
    if (res.code === 200 && res.data) { liked.value = res.data.liked; likeCount.value = res.data.count }
  } catch { /* */ } finally { likeLoading.value = false }
}

function onChildSubmitted() { emit('comment-submitted') }
function formatTime(s) { return s ? s.replace('T', ' ').substring(0, 16) : '' }
</script>

<template>
  <div class="comment-item" :class="{ child: depth > 0 }">
    <div class="comment-main">
      <div class="comment-avatar">
        <el-avatar :size="depth > 0 ? 28 : 36" :src="comment.userAvatar">
          {{ comment.userNickname?.charAt(0) }}
        </el-avatar>
      </div>
      <div class="comment-body">
        <div class="comment-user-info">
          <span class="comment-nickname">{{ comment.userNickname }}</span>
          <span v-if="comment.replyToUserNickname" class="reply-to">
            <el-icon><CaretRight /></el-icon>
            {{ comment.replyToUserNickname }}
          </span>
          <span class="comment-time">{{ formatTime(comment.createTime) }}</span>
        </div>
        <div class="comment-content">{{ comment.content }}</div>
        <div class="comment-actions">
          <el-button text size="small" :class="{ 'is-liked': liked }" :loading="likeLoading" @click="handleLike">
            <el-icon><Star /></el-icon>
            {{ likeCount > 0 ? likeCount : '赞' }}
          </el-button>
          <el-button text size="small" @click="toggleReply">
            <el-icon><ChatLineSquare /></el-icon> 回复
          </el-button>
          <el-button text size="small" class="ai-reply-btn" :loading="aiReplyLoading"
            @click="handleAiReply" v-if="userStore.isLoggedIn">
            <el-icon><MagicStick /></el-icon> AI 回复
          </el-button>
          <el-button text size="small" class="report-btn" @click="reportVisible = true">
            举报
          </el-button>
        </div>
      </div>
    </div>

    <!-- 回复编辑器 -->
    <div v-if="isReplying" class="reply-editor" :style="{ marginLeft: depth > 0 ? '44px' : '0' }">
      <el-input v-model="replyContent" type="textarea" :rows="2"
        :placeholder="`回复 @${comment.userNickname}：`" maxlength="200" show-word-limit />
      <div class="reply-editor-actions">
        <el-button size="small" @click="cancelReply">取消</el-button>
        <el-button size="small" type="primary" :loading="replySubmitting" @click="handleSubmitReply">回复</el-button>
      </div>
    </div>

    <!-- ===== 子评论区域 ===== -->
    <template v-if="comment.children && comment.children.length">
      <!-- 深度折叠（depth≥2）+ 未被禁用 → 折叠/展开 -->
      <template v-if="depthFold && !foldDisabled">
        <template v-if="isExpanded">
          <CommentItem v-for="child in visibleChildren" :key="child.id"
            :comment="child" :depth="depth + 1" :fold-disabled="true"
            @comment-submitted="onChildSubmitted" />
          <div v-if="countFold" class="fold-line" @click="expandMore">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">展开更多回复（剩余 {{ remaining }} 条）</span>
          </div>
          <div class="fold-line" @click="collapse">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">收起回复</span>
          </div>
        </template>
        <div v-else class="fold-line" @click="expand">
          <span class="fold-line-bar"></span>
          <span class="fold-line-text">展开 {{ comment.children.length }} 条回复</span>
        </div>
      </template>

      <!-- 正常渲染：depth=0 → 灰底容器；depth≥1 → 直接平铺 -->
      <template v-else>
        <div v-if="depth === 0" class="comment-children">
          <CommentItem v-for="child in visibleChildren" :key="child.id"
            :comment="child" :depth="depth + 1"
            @comment-submitted="onChildSubmitted" />
          <!-- 数量折叠：未展开 → 展开按钮；已展开 → 收起按钮 -->
          <div v-if="countFold && !isCountExpanded" class="fold-line" @click="expandMore">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">展开更多回复（剩余 {{ remaining }} 条）</span>
          </div>
          <div v-if="isCountExpanded && displayCount > INITIAL" class="fold-line" @click="collapseCount">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">收起回复</span>
          </div>
        </div>
        <template v-else>
          <CommentItem v-for="child in visibleChildren" :key="child.id"
            :comment="child" :depth="depth + 1"
            @comment-submitted="onChildSubmitted" />
          <div v-if="countFold && !isCountExpanded" class="fold-line" @click="expandMore">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">展开更多回复（剩余 {{ remaining }} 条）</span>
          </div>
          <div v-if="isCountExpanded && displayCount > INITIAL" class="fold-line" @click="collapseCount">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">收起回复</span>
          </div>
        </template>
      </template>
    </template>
  </div>

  <!-- 举报弹窗 -->
  <ReportDialog
    v-model:visible="reportVisible"
    target-type="COMMENT"
    :target-id="comment.id"
  />
</template>

<style scoped>
.comment-item { padding: 12px 0; }
.comment-item:not(.child) { border-bottom: 1px solid var(--border-card); }
.comment-item.child:last-child { border-bottom: none; }

.comment-main { display: flex; gap: 10px; }
.comment-avatar { flex-shrink: 0; padding-top: 2px; }
.comment-body { flex: 1; min-width: 0; }
.comment-user-info { display: flex; align-items: center; gap: 8px; margin-bottom: 4px; flex-wrap: wrap; }
.comment-nickname { font-size: 13px; font-weight: 500; color: #1e80ff; }
.reply-to { font-size: 12px; color: var(--text-secondary); display: inline-flex; align-items: center; gap: 2px; }
.comment-time { font-size: 12px; color: #c2c8d1; }
.comment-content { font-size: 14px; color: var(--text-primary); line-height: 1.6; word-break: break-word; }
.comment-actions { margin-top: 4px; display: flex; align-items: center; gap: 4px; }
.report-btn { color: var(--text-placeholder); margin-left: auto; }
.report-btn:hover { color: #e6a23c; }
.is-liked { color: #1e80ff !important; }

/* 子评论灰底容器（仅 depth=0 时使用，阻止阶梯嵌套） */
.comment-children {
  margin-left: 44px; margin-top: 4px;
  padding: 8px 12px; background: var(--bg-secondary); border-radius: 8px;
}
.comment-children .comment-item { padding: 8px 0; }
.comment-children .comment-item:not(:last-child) { border-bottom: 1px solid var(--border-light); }

/* 折叠线 */
.fold-line { display: flex; align-items: center; gap: 8px; padding: 8px 0 4px; cursor: pointer; user-select: none; transition: opacity 0.2s; margin-left: 44px; }
.fold-line:hover { opacity: 0.7; }
.fold-line-bar { width: 2px; height: 16px; background: #1e80ff; border-radius: 1px; flex-shrink: 0; }
.fold-line-text { font-size: 13px; color: #1e80ff; }

/* 回复编辑器 */
.reply-editor { margin-top: 8px; margin-bottom: 8px; }
.reply-editor-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 8px; }
</style>
