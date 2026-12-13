<script setup>
/**
 * 举报弹窗组件 — 文章详情和评论区共用
 * 通过 v-model:visible 控制显隐，传入 targetType 和 targetId
 */
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { submitReport } from '@/api/public'

const props = defineProps({
  visible: { type: Boolean, default: false },
  targetType: { type: String, required: true }, // 'ARTICLE' | 'COMMENT'
  targetId: { type: Number, required: true },
})

const emit = defineEmits(['update:visible'])

/** 举报原因预设 */
const reasonPresets = ['色情低俗', '政治敏感', '垃圾广告', '侵权内容', '人身攻击', '其他']

/** 选中的原因 */
const selectedReason = ref('')
/** 补充说明 */
const detail = ref('')
/** 提交中 */
const submitting = ref(false)
/** "其他"原因时补充说明变为必填 */
const isDetailRequired = computed(() => selectedReason.value === '其他')

/** 弹窗关闭时重置表单 */
watch(() => props.visible, (v) => {
  if (!v) { selectedReason.value = ''; detail.value = '' }
})

/** 提交举报 */
async function handleSubmit() {
  if (!selectedReason.value) { ElMessage.warning('请选择举报原因'); return }
  if (isDetailRequired.value && !detail.value.trim()) { ElMessage.warning('选择"其他"原因时请填写补充说明'); return }
  submitting.value = true
  try {
    const reason = detail.value ? `${selectedReason.value}：${detail.value}` : selectedReason.value
    await submitReport({ targetType: props.targetType, targetId: props.targetId, reason })
    ElMessage.success('举报已提交，感谢您的反馈')
    emit('update:visible', false)
  } catch { /* 错误已由拦截器处理 */ } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="emit('update:visible', $event)"
    title="举报内容"
    width="420px"
    :close-on-click-modal="false"
  >
    <div class="report-form">
      <p class="report-label">举报原因</p>
      <el-select v-model="selectedReason" placeholder="请选择举报原因" style="width:100%">
        <el-option v-for="r in reasonPresets" :key="r" :label="r" :value="r" />
      </el-select>
      <p class="report-label" style="margin-top:16px">
        补充说明<span v-if="!isDetailRequired">（选填）</span><span v-else style="color:#f56c6c">（必填）</span>
      </p>
      <el-input
        v-model="detail"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        :placeholder="isDetailRequired ? '请详细描述违规内容（必填）...' : '请详细描述违规内容...'"
      />
    </div>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" @click="handleSubmit" :loading="submitting">提交举报</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.report-label { font-size:13px; color:var(--text-secondary); margin:0 0 6px; }
</style>
