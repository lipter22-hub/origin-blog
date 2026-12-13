import { ref, onMounted, onBeforeUnmount } from 'vue'

/**
 * 无限滚动 composable
 * <p>
 * 使用 IntersectionObserver 监听页面底部的哨兵元素，进入视口时自动加载下一页。
 * 替换传统分页器，实现掘金风格的下拉自动加载体验
 * </p>
 *
 * @param {Function} loadFn — 加载函数，接收 page 参数，返回 Promise<{ pages: number }>
 * @returns {{ sentinelRef, loading, noMore, reset }}
 */
export function useInfiniteScroll(loadFn) {
  /** 底部哨兵元素（模板中用 ref 绑定） */
  const sentinelRef = ref(null)
  /** 是否正在加载 */
  const loading = ref(false)
  /** 是否没有更多数据 */
  const noMore = ref(false)
  /** 是否已完成首次加载 */
  const initialized = ref(false)

  let currentPage = 1
  let observer = null

  /**
   * 执行加载：调用 loadFn，成功后页码 +1，失败或无更多数据时停观察器
   */
  async function loadNextPage() {
    if (loading.value || noMore.value) return
    loading.value = true
    try {
      const result = await loadFn(currentPage)
      const totalPages = result?.pages || 0
      if (currentPage >= totalPages) {
        noMore.value = true
        stopObserving()
      } else {
        currentPage++
      }
      initialized.value = true
    } catch {
      // 加载失败不阻塞，用户滚动到底部会重试
    } finally {
      loading.value = false
    }
  }

  /** 启动 IntersectionObserver，监听哨兵元素 */
  function startObserving() {
    if (!sentinelRef.value) return
    observer = new IntersectionObserver(
      (entries) => {
        if (entries[0].isIntersecting) {
          loadNextPage()
        }
      },
      { rootMargin: '200px' }, // 提前 200px 触发，滚动体验更流畅
    )
    observer.observe(sentinelRef.value)
  }

  /** 停止观察 */
  function stopObserving() {
    if (observer) {
      observer.disconnect()
      observer = null
    }
  }

  /**
   * 重置并重新加载（Tab 切换 / 分类切换时调用）
   * <p>先发起首次加载，加载完成后哨兵元素出现在 DOM 中，再挂载观察器</p>
   */
  async function reset() {
    stopObserving()
    currentPage = 1
    noMore.value = false
    initialized.value = false
    await loadNextPage()
    setTimeout(() => startObserving(), 50)
  }

  onMounted(async () => {
    // 立即执行首次加载（哨兵在列表内部，必须先有数据才会渲染）
    await loadNextPage()
    // 首次加载完成后哨兵已出现在 DOM 中，启动观察器监听后续翻页
    setTimeout(() => startObserving(), 50)
  })

  onBeforeUnmount(() => {
    stopObserving()
  })

  return { sentinelRef, loading, noMore, initialized, reset }
}
