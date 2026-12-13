import { ref, watchEffect } from 'vue'

const STORAGE_KEY = 'cms_theme'
const isDark = ref(localStorage.getItem(STORAGE_KEY) === 'dark')

function toggle() {
  isDark.value = !isDark.value
}

watchEffect(() => {
  document.documentElement.setAttribute('data-theme', isDark.value ? 'dark' : 'light')
  localStorage.setItem(STORAGE_KEY, isDark.value ? 'dark' : 'light')
})

export function useDarkMode() {
  return { isDark, toggle }
}
