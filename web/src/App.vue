<script setup>
// 用户端根组件，使用 router-view 渲染当前路由页面
</script>

<template>
  <router-view />
</template>

<style>
body { margin: 0; }

/* ========== 浅色模式（默认） ========== */
:root {
  --el-color-primary: #1e80ff;
  --el-color-primary-light-3: #5fa6ff;
  --el-color-primary-light-5: #8fc0ff;
  --el-color-primary-light-7: #bfdcff;
  --el-color-primary-light-8: #d7e9ff;
  --el-color-primary-light-9: #eff5ff;
  --el-color-primary-dark-2: #1866cc;

  --bg-page: #f4f5f5;
  --bg-card: #fff;
  --bg-hover: #fafbfc;
  --bg-secondary: #f7f8fa;
  --text-primary: #1d2129;
  --text-regular: #4e5969;
  --text-secondary: #8a919f;
  --text-placeholder: #c2c8d1;
  --border-light: #e4e6eb;
  --border-card: #f0f0f0;

  --ai-accent: #7c3aed;
  --ai-accent-light: rgba(124,58,237,0.06);
  --ai-accent-border: #7c3aed;
  --ai-bubble-user: linear-gradient(135deg, #7c3aed, #6366f1);
  --ai-btn: linear-gradient(135deg, #7c3aed, #6366f1);
}

/* ========== 深色模式 ========== */
[data-theme="dark"] {
  --bg-page: #0d1117;
  --bg-card: #161b22;
  --bg-hover: #1c2129;
  --bg-secondary: #21262d;
  --text-primary: #e6edf3;
  --text-regular: #8b949e;
  --text-secondary: #6e7681;
  --text-placeholder: #484f58;
  --border-light: #30363d;
  --border-card: #21262d;

  --ai-accent: #a78bfa;
  --ai-accent-light: rgba(167,139,250,0.08);
  --ai-accent-border: #8b5cf6;
  --ai-bubble-user: linear-gradient(135deg, #8b5cf6, #6366f1);
  --ai-btn: linear-gradient(135deg, #7c3aed, #8b5cf6);

  color-scheme: dark;
}

/* 深色模式下覆盖 Element Plus 组件背景 */
[data-theme="dark"] .el-input__wrapper,
[data-theme="dark"] .el-textarea__inner,
[data-theme="dark"] .el-button--default,
[data-theme="dark"] .el-dropdown-menu,
[data-theme="dark"] .el-select-dropdown,
[data-theme="dark"] .el-popper {
  background: var(--bg-card) !important;
  border-color: var(--border-light) !important;
  color: var(--text-primary) !important;
}
[data-theme="dark"] .el-input__inner,
[data-theme="dark"] .el-textarea__inner {
  color: var(--text-primary) !important;
}
[data-theme="dark"] .el-dropdown-menu__item:not(.is-disabled):hover {
  background: var(--bg-hover) !important;
}
[data-theme="dark"] .el-drawer {
  background: var(--bg-card) !important;
}
[data-theme="dark"] .el-drawer__header {
  color: var(--text-primary) !important;
}
[data-theme="dark"] .el-drawer__body {
  color: var(--text-primary) !important;
}
[data-theme="dark"] .el-tag--default,
[data-theme="dark"] .el-tag--info {
  background: var(--bg-secondary) !important;
  border-color: var(--border-light) !important;
  color: var(--text-regular) !important;
}
</style>