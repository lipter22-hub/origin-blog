import { defineStore } from 'pinia'

const STORAGE_KEY = 'ai_chat_messages'
const MAX_MSGS = 100

function loadFromStorage() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const msgs = JSON.parse(raw)
      if (Array.isArray(msgs)) return msgs.slice(-MAX_MSGS)
    }
  } catch {}
  return []
}

function saveToStorage(messages) {
  try {
    const tail = messages.slice(-MAX_MSGS)
    localStorage.setItem(STORAGE_KEY, JSON.stringify(tail))
  } catch {}
}

/** AI 助手对话历史 store — 持久化到 localStorage，跨路由、跨刷新均不丢失 */
export const useAiChatStore = defineStore('aiChat', {
  state: () => ({ messages: loadFromStorage() }),
  actions: {
    addMessage(msg) {
      this.messages.push(msg)
      saveToStorage(this.messages)
    },
    clear() {
      this.messages = []
      localStorage.removeItem(STORAGE_KEY)
    },
  },
})
