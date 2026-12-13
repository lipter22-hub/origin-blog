<script setup>
/**
 * 版本历史对话框 — 时间线展示 + 内容预览 + 一键回滚
 */
import { ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getVersions, getVersionDetail, rollbackVersion } from '@/api/public'

const props = defineProps({
  /** 对话框可见性 */
  visible: Boolean,
  /** 文章ID */
  articleId: Number,
})

const emit = defineEmits(['update:visible', 'rollback'])

/** 版本列表 */
const versions = ref([])
/** 加载中 */
const loading = ref(false)
/** 当前预览的版本 */
const previewingVersion = ref(null)
const previewLoading = ref(false)
/** 回滚中 */
const rollingBack = ref(false)

watch(() => props.visible, async (val) => {
  if (val && props.articleId) {
    loading.value = true
    try {
      const res = await getVersions(props.articleId)
      if (res.data) versions.value = res.data
    } catch { /* */ } finally { loading.value = false }
  }
})

/** 预览版本内容 */
async function handlePreview(version) {
  previewLoading.value = true
  try {
    const res = await getVersionDetail(version.id)
    if (res.data) previewingVersion.value = res.data
  } catch { /* */ } finally { previewLoading.value = false }
}

/** 关闭预览 */
function closePreview() {
  previewingVersion.value = null
}

/** 回滚到当前预览版本 */
async function handleRollback() {
  if (!previewingVersion.value) return
  try {
    await ElMessageBox.confirm(
      `确定要回滚到版本 v${previewingVersion.value.version} 吗？当前内容会保存为快照后再回滚。`,
      '确认回滚',
      { confirmButtonText: '回滚', cancelButtonText: '取消', type: 'warning' }
    )
  } catch { return }

  rollingBack.value = true
  try {
    await rollbackVersion(props.articleId, previewingVersion.value.id)
    ElMessage.success('回滚成功')
    emit('rollback')
    emit('update:visible', false)
  } catch (e) {
    console.error('回滚失败', e)
    ElMessage.error('回滚失败，请稍后重试')
  } finally { rollingBack.value = false }
}

function formatTime(t) {
  if (!t) return ''
  return t.replace('T', ' ').substring(0, 16)
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="emit('update:visible', $event)"
    title="版本历史"
    width="800px"
    :close-on-click-modal="false"
    destroy-on-close
  >
    <div class="version-dialog">
      <!-- 左侧版本列表 -->
      <div class="version-list" v-loading="loading">
        <div v-if="versions.length === 0 && !loading" class="empty-hint">暂无版本记录，保存文章后自动生成</div>
        <div
          v-for="v in versions"
          :key="v.id"
          class="version-item"
          :class="{ active: previewingVersion?.id === v.id }"
          @click="handlePreview(v)"
        >
          <div class="vi-header">
            <span class="vi-version">v{{ v.version }}</span>
            <span class="vi-note">{{ v.changeNote }}</span>
          </div>
          <div class="vi-meta">
            <span>{{ v.title }}</span>
            <span class="vi-time">{{ formatTime(v.createTime) }}</span>
          </div>
        </div>
      </div>

      <!-- 右侧版本预览 -->
      <div class="version-preview" v-loading="previewLoading">
        <template v-if="previewingVersion">
          <div class="vp-header">
            <span class="vp-title">v{{ previewingVersion.version }} · {{ previewingVersion.changeNote }}</span>
            <el-button type="primary" size="small" :loading="rollingBack" @click="handleRollback">回滚到此版本</el-button>
          </div>
          <div class="vp-content" v-html="previewingVersion.content || previewingVersion.contentMarkdown || '<p style=color:#999>无内容</p>'"></div>
        </template>
        <el-empty v-else description="点击左侧版本查看详情" :image-size="60" />
      </div>
    </div>
  </el-dialog>
</template>

<style scoped>
.version-dialog { display:flex; gap:16px; min-height:400px }
.version-list { width:220px; flex-shrink:0; border-right:1px solid var(--border-light); padding-right:8px; overflow-y:auto; max-height:500px }
.version-item { padding:10px 12px; border-radius:8px; cursor:pointer; margin-bottom:6px; transition:all 0.2s }
.version-item:hover { background:var(--bg-hover) }
.version-item.active { background:rgba(30,128,255,0.08); border:1px solid rgba(30,128,255,0.2) }
.vi-header { display:flex; align-items:center; gap:6px; margin-bottom:4px }
.vi-version { font-size:13px; font-weight:700; color:#1e80ff }
.vi-note { font-size:11px; color:var(--text-secondary); background:var(--bg-secondary); padding:1px 6px; border-radius:4px }
.vi-meta { font-size:12px; color:var(--text-secondary); overflow:hidden; text-overflow:ellipsis; white-space:nowrap }
.vi-time { display:block; margin-top:2px; font-size:11px; color:var(--text-placeholder) }
.version-preview { flex:1; min-width:0 }
.vp-header { display:flex; align-items:center; justify-content:space-between; margin-bottom:12px }
.vp-title { font-size:14px; font-weight:600; color:var(--text-primary) }
.vp-content { max-height:420px; overflow-y:auto; padding:12px; background:var(--bg-secondary); border-radius:8px; font-size:14px; line-height:1.6 }
.vp-content :deep(img) { max-width:100% }
.empty-hint { text-align:center; padding:20px; color:var(--text-placeholder); font-size:13px }
</style>
