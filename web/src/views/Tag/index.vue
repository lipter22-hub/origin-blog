<script setup>
import { ref, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { View, Star, ChatDotSquare } from '@element-plus/icons-vue'
import { getTagArticles } from '@/api/public'
import { useInfiniteScroll } from '@/composables/useInfiniteScroll'

const router = useRouter()
const route = useRoute()
const articles = ref([])

async function loadArticles(page) {
  const tagId = Number(route.params.tagId)
  if (!tagId) return { pages: 0 }
  const res = await getTagArticles(tagId, { pageNum: page, pageSize: 10 })
  if (res.data) {
    const recs = res.data.records || []
    if (page === 1) articles.value = recs
    else articles.value.push(...recs)
    return { pages: res.data.pages || 0 }
  }
  return { pages: 0 }
}

const { sentinelRef, loading, noMore, initialized, reset } = useInfiniteScroll(loadArticles)

function goArticle(id) { router.push(`/article/${id}`) }
function goCategoryStop(e, categoryId) { e.stopPropagation(); router.push(`/category/${categoryId}`) }
function goTagStop(e, tagId) { e.stopPropagation(); router.push(`/tag/${tagId}`) }
function formatDate(d) { if(!d) return ''; const dt=new Date(d), diff=Date.now()-dt; const days=Math.floor(diff/86400000); if(days===0) return '今天'; if(days===1) return '昨天'; if(days<30) return `${days}天`; return d.substring(0,10) }
function formatCount(n) { if(!n) return '0'; if(n>=1000) return (n/1000).toFixed(1)+'k'; return String(n) }
function truncateSummary(t,m=100) { return t?t.length>m?t.substring(0,m)+'...':t:'' }

watch(() => route.params.tagId, () => { reset() })
</script>

<template>
  <div class="tag-page">
    <div class="tag-header">
      <span class="back-link" @click="router.push('/')">← 返回首页</span>
      <h2 class="tag-title">#{{ route.query.name || '标签' }}</h2>
    </div>
    <div v-if="!initialized && articles.length===0" class="loading-area">
      <el-skeleton v-for="i in 3" :key="i" animated style="padding:16px 20px" />
    </div>
    <div v-else-if="articles.length>0" class="article-list">
      <div v-for="a in articles" :key="a.id" class="article-card" @click="goArticle(a.id)">
        <div class="card-inner">
          <div class="card-body">
            <h3 class="card-title">{{ a.title }}</h3>
            <p class="card-summary">{{ truncateSummary(a.summary) }}</p>
            <div class="card-footer">
              <div class="footer-left">
                <el-avatar :size="20" :src="a.authorAvatar">{{ a.authorName?.charAt(0) }}</el-avatar>
                <span class="footer-author">{{ a.authorName }}</span>
                <span class="footer-divider">·</span>
                <span class="footer-time">{{ formatDate(a.publishTime) }}</span>
              </div>
              <div class="footer-right">
                <span class="footer-stat"><el-icon><View /></el-icon> {{ formatCount(a.views) }}</span>
                <span class="footer-stat"><el-icon><ChatDotSquare /></el-icon> {{ a.commentCount||0 }}</span>
                <span class="footer-stat"><el-icon><Star /></el-icon> {{ formatCount(a.likes) }}</span>
                <!-- 内容标签 -->
                <el-tag v-for="(tn, ti) in a.tags" :key="a.tagIds?.[ti]||ti" size="small" class="card-tag content-tag"
                  @click="a.tagIds?.[ti] && goTagStop($event, a.tagIds[ti])">{{ tn }}</el-tag>
                <el-tag v-if="a.categoryName" size="small" type="info" class="card-tag"
                  @click="goCategoryStop($event, a.categoryId)">{{ a.categoryName }}</el-tag>
              </div>
            </div>
          </div>
          <div v-if="a.cover" class="card-cover">
            <img :src="a.cover" :alt="a.title" class="cover-img" loading="lazy" />
          </div>
        </div>
      </div>
      <div ref="sentinelRef" class="scroll-sentinel"><div v-if="loading">加载中...</div><div v-else-if="noMore">— 没有更多了 —</div></div>
    </div>
    <div v-else-if="initialized" class="empty"><el-empty description="该标签下暂无文章" /></div>
  </div>
</template>

<style scoped>
.tag-page { background:var(--bg-card); border-radius:8px; box-shadow:0 1px 2px rgba(0,0,0,0.04); overflow:hidden; }
.tag-header { display:flex; align-items:center; gap:12px; padding:16px 20px; border-bottom:1px solid var(--border-light); }
.back-link { font-size:13px; color:#1e80ff; cursor:pointer; }
.tag-title { font-size:20px; font-weight:600; color:var(--text-primary); margin:0; }
.loading-area,.empty { padding:40px 20px; text-align:center; }
.article-list { display:flex; flex-direction:column; }
.article-card { padding:16px 20px; cursor:pointer; border-bottom:1px solid var(--border-card); transition:background 0.15s; }
.article-card:hover { background:var(--bg-hover); }
.card-inner { display:flex; gap:20px; }
.card-body { flex:1; min-width:0; }
.card-title { font-size:16px; font-weight:600; color:var(--text-primary); margin:0 0 8px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.article-card:hover .card-title { color:#1e80ff; }
.card-summary { font-size:13px; color:var(--text-secondary); margin:0 0 10px; display:-webkit-box; -webkit-line-clamp:2; -webkit-box-orient:vertical; overflow:hidden; }
.card-footer { display:flex; align-items:center; justify-content:space-between; gap:8px; flex-wrap:wrap; }
.footer-left { display:flex; align-items:center; gap:6px; }
.footer-author { font-size:12px; color:var(--text-regular); }
.footer-divider { color:var(--text-placeholder); font-size:12px; }
.footer-time { font-size:12px; color:var(--text-secondary); }
.footer-right { display:flex; align-items:center; gap:14px; }
.footer-stat { display:inline-flex; align-items:center; gap:3px; font-size:12px; color:var(--text-secondary); }
.card-tag { cursor:pointer; font-size:11px; }
.content-tag { background:rgba(30,128,255,0.06)!important; border-color:rgba(30,128,255,0.2)!important; color:#1e80ff!important; }
.content-tag:hover { background:rgba(30,128,255,0.15)!important; }
.card-cover { width:120px; height:76px; flex-shrink:0; border-radius:6px; overflow:hidden; background:var(--bg-secondary); }
.cover-img { width:100%; height:100%; object-fit:cover; }
.article-card:last-of-type { border-bottom:none; }
.scroll-sentinel { text-align:center; padding:24px 0; font-size:13px; color:var(--text-secondary); }
</style>
