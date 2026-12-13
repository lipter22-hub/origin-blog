<template>
  <div class="comment-item" :class="{ child: depth > 0 }">
    <div class="comment-main">
      <div class="comment-avatar">
        <el-avatar :size="depth > 0 ? 28 : 36" :src="comment.userAvatar" />
      </div>
      <div class="comment-body">
        <div class="comment-user-info">
          <span class="comment-nickname">{{ comment.userNickname }}</span>
          <span v-if="comment.replyToUserNickname" class="reply-to">
            <el-icon><CaretRight /></el-icon>
            {{ comment.replyToUserNickname }}
          </span>
          <span class="comment-time">{{ comment.createTime }}</span>
        </div>
        <div class="comment-content">{{ comment.content }}</div>
        <div class="comment-actions">
          <el-button text size="small" @click="toggleReply">
            <el-icon><ChatLineSquare /></el-icon>
            回复
          </el-button>
        </div>
      </div>
    </div>

    <!-- 回复编辑器 -->
    <div v-if="isReplying" class="reply-editor" :style="{ marginLeft: depth > 0 ? '44px' : '0' }">
      <el-input
        v-model="replyContent"
        type="textarea"
        :rows="2"
        :placeholder="`回复 @${comment.userNickname}：`"
        maxlength="200"
        show-word-limit
      />
      <div class="reply-editor-actions">
        <el-button size="small" @click="cancelReply">取消</el-button>
        <el-button size="small" type="primary" :loading="replySubmitting" @click="handleSubmitReply">
          回复
        </el-button>
      </div>
    </div>

    <!--
      子评论折叠展开
      - depthFold：深度超限时折叠（仅最外层深度超限节点生效，子节点折叠由父节点收起统一管理）
      - countFold：同一层超过阈值时折叠前几条
    -->
    <template v-if="comment.children && comment.children.length">
      <!-- 深度超限 + 未被禁用（foldDisabled=false）→ 显示折叠线 -->
      <template v-if="depthFold && !foldDisabled">
        <template v-if="isExpanded">
          <!-- 已展开：渲染子评论（子节点 foldDisabled=true 防止重复折叠）+ 收起线 -->
          <CommentItem
            v-for="child in visibleChildren"
            :key="child.id"
            :comment="child"
            :depth="depth + 1"
            :fold-disabled="true"
            @comment-submitted="onChildSubmitted"
          />
          <div v-if="countFold" class="fold-line" @click="expandMore">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">展开更多回复（剩余 {{ remainingCount }} 条）</span>
          </div>
          <div class="fold-line depth-fold" @click="collapse">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">收起回复</span>
          </div>
        </template>
        <div v-else class="fold-line depth-fold" @click="expand">
          <span class="fold-line-bar"></span>
          <span class="fold-line-text">展开 {{ comment.children.length }} 条回复</span>
        </div>
      </template>

      <!-- 正常渲染：深度未超限 / foldDisabled → 不带深度折叠 -->
      <template v-else>
        <div v-if="depth === 0" class="comment-children">
          <CommentItem
            v-for="child in visibleChildren"
            :key="child.id"
            :comment="child"
            :depth="depth + 1"
            @comment-submitted="onChildSubmitted"
          />
          <div v-if="countFold" class="fold-line" @click="expandMore">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">展开更多回复（剩余 {{ remainingCount }} 条）</span>
          </div>
        </div>
        <template v-else>
          <CommentItem
            v-for="child in visibleChildren"
            :key="child.id"
            :comment="child"
            :depth="depth + 1"
            @comment-submitted="onChildSubmitted"
          />
          <div v-if="countFold" class="fold-line" @click="expandMore">
            <span class="fold-line-bar"></span>
            <span class="fold-line-text">展开更多回复（剩余 {{ remainingCount }} 条）</span>
          </div>
        </template>
      </template>
    </template>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { ChatLineSquare, CaretRight } from '@element-plus/icons-vue'
import { createComment } from '@/api/comment'

/**
 * 递归评论组件
 * <p>
 * 每个 CommentItem 渲染一条评论及其子评论，通过嵌套自身实现无限层级的评论树。
 * 每条评论自带独立的回复编辑器（replyContent / isReplying），
 * 可同时展开多条评论的回复框。
 * </p>
 */
const props = defineProps({
  comment: { type: Object, required: true },
  depth: { type: Number, default: 0 },
  /**
   * 父节点已在深度折叠展开状态时，子节点禁用自身的深度折叠，
   * 由父节点收起按钮统一管理，避免出现多条「收起回复」
   */
  foldDisabled: { type: Boolean, default: false }
})

const emit = defineEmits(['comment-submitted'])

/**
 * 深度折叠：回复嵌套超过 MAX_VISIBLE_DEPTH 层时触发
 */
const MAX_VISIBLE_DEPTH = 2

/** 是否达到深度折叠阈值 */
const depthFold = computed(() => props.depth >= MAX_VISIBLE_DEPTH)

/** 是否触发数量折叠（同一层子评论超阈值） */
const countFold = computed(() => remainingCount.value > 0)

const isExpanded = ref(false)

/**
 * 展开当前节点的子评论（深度折叠用）
 */
const expand = () => {
  isExpanded.value = true
}

/**
 * 收起当前节点的子评论，恢复到折叠状态（深度折叠用）
 */
const collapse = () => {
  isExpanded.value = false
}

/**
 * 数量折叠：同一层子评论超过 INITIAL_DISPLAY 条时只显示前几条
 */
const INITIAL_DISPLAY = 2 // 初始显示条数
const EXPAND_STEP = 10 // 每次点击展开的条数

const displayCount = ref(INITIAL_DISPLAY) // 当前可见条数上限

// 根据 displayCount 截取可见的子评论列表
const visibleChildren = computed(() => {
  if (!props.comment.children) return []
  return props.comment.children.slice(0, displayCount.value)
})

// 剩余未展示的子评论数量
const remainingCount = computed(() => {
  if (!props.comment.children) return 0
  const total = props.comment.children.length
  return Math.max(0, total - displayCount.value)
})

/**
 * 点击展开更多：每次增加 EXPAND_STEP 条，直至全部展开
 */
const expandMore = () => {
  const total = props.comment.children ? props.comment.children.length : 0
  displayCount.value = Math.min(displayCount.value + EXPAND_STEP, total)
}

// 当前评论的回复状态（每条评论独立）
const isReplying = ref(false)
const replyContent = ref('')
const replySubmitting = ref(false)

const toggleReply = () => {
  isReplying.value = !isReplying.value
  if (!isReplying.value) {
    replyContent.value = ''
  }
}

const cancelReply = () => {
  isReplying.value = false
  replyContent.value = ''
}

/**
 * 提交对当前评论的回复
 * <p>
 * 调用 createComment API，parentId 设为当前评论的 id，
 * 成功后关闭编辑器并向上冒泡通知父组件刷新评论列表
 * </p>
 */
const handleSubmitReply = async () => {
  const content = replyContent.value.trim()
  if (!content) {
    ElMessage.warning('请输入回复内容')
    return
  }
  replySubmitting.value = true
  try {
    const res = await createComment({
      articleId: props.comment.articleId,
      content,
      parentId: props.comment.id,
      replyToUserId: props.comment.userId
    })
    if (res.code === 200) {
      ElMessage.success('回复成功')
      cancelReply()
      emit('comment-submitted')
    } else {
      ElMessage.error(res.msg || '回复失败')
    }
  } catch {
    ElMessage.error('请求失败')
  } finally {
    replySubmitting.value = false
  }
}

/**
 * 子评论提交后，向上冒泡事件
 */
const onChildSubmitted = () => {
  emit('comment-submitted')
}
</script>

<style scoped>
.comment-item {
  padding: 12px 0;
}
.comment-item:not(.child) {
  border-bottom: 1px solid #f0f0f0;
}
.comment-item.child:last-child {
  border-bottom: none;
}
.comment-main {
  display: flex;
  gap: 12px;
}
.comment-avatar {
  flex-shrink: 0;
}
.comment-body {
  flex: 1;
  min-width: 0;
}
.comment-user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}
.comment-nickname {
  font-size: 13px;
  font-weight: 600;
  color: #409eff;
}
.comment-time {
  font-size: 12px;
  color: #c0c4cc;
}
.reply-to {
  font-size: 12px;
  color: #909399;
  display: inline-flex;
  align-items: center;
  gap: 2px;
}
.comment-content {
  font-size: 14px;
  color: #303133;
  line-height: 1.6;
  word-break: break-word;
}
.comment-actions {
  margin-top: 4px;
}

/* 子评论区域 */
.comment-children {
  margin-left: 44px;
  margin-top: 4px;
  padding: 8px 12px;
  background: #f9fafb;
  border-radius: 8px;
}
.comment-children .comment-item {
  padding: 8px 0;
}
.comment-children .comment-item:not(:last-child) {
  border-bottom: 1px solid #f0f0f0;
}

/*
 * 折叠展开线 —— 模仿抖音评论区样式
 * 左侧蓝色竖线 + "展开更多回复" 文字，
 * 整块可点击，hover 时颜色加深
 */
.fold-line {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 0 4px;
  cursor: pointer;
  user-select: none;
  transition: opacity 0.2s;
}
.fold-line:hover {
  opacity: 0.7;
}
.fold-line-bar {
  width: 2px;
  height: 16px;
  background: #409eff;
  border-radius: 1px;
  flex-shrink: 0;
}
.fold-line-text {
  font-size: 13px;
  color: #409eff;
}

/* 深度折叠的折叠线增加左侧缩进，嵌套越深缩进越多 */
.fold-line.depth-fold {
  margin-left: 44px;
  padding-left: 12px;
}

/* 回复编辑器 */
.reply-editor {
  margin-top: 8px;
  margin-bottom: 8px;
}
.reply-editor-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 8px;
}
</style>