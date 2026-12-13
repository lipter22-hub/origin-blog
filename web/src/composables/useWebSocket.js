/**
 * WebSocket 实时通知 composable
 * <p>
 * 通过 SockJS + STOMP 连接后端 /ws 端点，订阅个人通知队列。
 * 收到新通知时自动更新 Pinia 未读数并弹出 ElNotification 提示。
 * </p>
 * <p>
 * 使用方式：在 Layout.vue 的 onMounted 中调用 connect()，onBeforeUnmount 中调用 disconnect()
 * </p>
 */
import { ref, onBeforeUnmount } from 'vue'
import { useUserStore } from '@/stores/user'
import { ElNotification } from 'element-plus'
import SockJS from 'sockjs-client'
import { Client } from '@stomp/stompjs'

let stompClient = null
let subscribed = false
const connected = ref(false)

/** 通知类型映射 */
const typeLabels = {
  1: '系统消息',
  2: '评论回复',
  3: '文章点赞',
  4: '文章下架',
  5: '评论禁用',
  6: '评论删除',
  7: '新的关注',
}

/** 连接到 WebSocket 并订阅通知 */
export function useWebSocket() {
  const userStore = useUserStore()

  function connect() {
    if (!userStore.isLoggedIn || !userStore.user?.id) return
    if (stompClient && stompClient.connected) return

    const socket = new SockJS('/ws')
    stompClient = new Client({
      webSocketFactory: () => socket,
      reconnectDelay: 5000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        connected.value = true
        if (subscribed) return
        // 订阅个人通知队列
        stompClient.subscribe('/user/queue/notifications', (message) => {
          try {
            const payload = JSON.parse(message.body)
            handleNotification(payload)
          } catch { /* ignore parse errors */ }
        })
        subscribed = true
      },
      onDisconnect: () => {
        connected.value = false
        subscribed = false
      },
      onStompError: () => {
        connected.value = false
      },
    })
    stompClient.activate()
  }

  function handleNotification(payload) {
    // 更新未读数
    userStore.setUnreadCount(userStore.unreadCount + 1)
    // 弹出通知
    ElNotification({
      title: payload.title || typeLabels[payload.type] || '新通知',
      message: payload.content || '',
      type: 'info',
      duration: 4000,
      position: 'bottom-right',
      onClick: () => {
        window.location.href = '/profile'
      },
    })
  }

  function disconnect() {
    if (stompClient) {
      stompClient.deactivate()
      stompClient = null
      subscribed = false
      connected.value = false
    }
  }

  onBeforeUnmount(() => {
    disconnect()
  })

  return { connect, disconnect, connected }
}
