// 接口级 E2E：覆盖公开读、登录态读、前台写 CRUD、互动（点赞/收藏/关注/评论）、SEO、AI
// 用法：node api-e2e.mjs
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const auth = JSON.parse(fs.readFileSync(path.join(__dirname, '.auth.json'), 'utf8'))
const BASE = 'http://localhost:8080'
const results = []
const cleanup = { articleIds: [], commentIds: [], categoryIds: [] }

async function req(label, method, url, { token, body, expectCode = 200, expectHttp = 200, silent = false } = {}) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  let http = 0, json = null, text = ''
  try {
    const resp = await fetch(BASE + url, { method, headers, body: body !== undefined ? JSON.stringify(body) : undefined })
    http = resp.status
    text = await resp.text()
    try { json = JSON.parse(text) } catch { /* 非 JSON */ }
  } catch (e) {
    text = String(e)
  }
  const code = json && typeof json.code === 'number' ? json.code : null
  const ok = http === expectHttp && (code === null || code === expectCode)
  const rec = { label, method, url, http, code, ok, msg: json?.msg, notes: [] }
  if (!ok) rec.notes.push((text || '').slice(0, 180))
  results.push(rec)
  if (!silent) console.log(`${ok ? 'PASS' : 'FAIL'} ${label.padEnd(30)} ${method} ${url}  http=${http} code=${code}${ok ? '' : '  ' + (json?.msg || '')}`)
  return { ok, http, code, json, text, resp: rec }
}

const A = auth.adminToken
const U = auth.userToken

// ---------- 公开读 ----------
await req('public.articles', 'GET', '/public/articles?page=1&size=2')
await req('public.article.detail', 'GET', '/public/articles/1')
await req('public.article.hot', 'GET', '/public/articles/hot')
await req('public.article.search', 'GET', '/public/articles/search?keyword=Java')
await req('public.article.similar', 'GET', '/public/articles/1/similar')
await req('public.categories', 'GET', '/public/categories')
await req('public.tags.all', 'GET', '/public/tags/all')
await req('public.tags.hot', 'GET', '/public/tags/hot')
await req('public.tag.articles', 'GET', '/public/tags/1/articles')
await req('public.series.author', 'GET', '/public/series/author/1')
await req('public.authors.top', 'GET', '/public/authors/top')
await req('public.comments.tree', 'GET', '/public/comments/article/1')
await req('public.captcha', 'GET', '/public/auth/captcha', { silent: true })
await req('seo.sitemap', 'GET', '/sitemap.xml')
await req('seo.robots', 'GET', '/robots.txt')
// 未登录访问受保护接口应 200+401（业务码）
await req('public.user.profile.anon', 'GET', '/public/user/profile', { expectCode: 401, silent: true })  // 修复后应为 401

// ---------- 登录态读 ----------
await req('user.info.admin', 'GET', '/user/info', { token: A })
await req('user.info.editor', 'GET', '/user/info', { token: U })
await req('public.user.profile', 'GET', '/public/user/profile', { token: U })
await req('public.user.articles', 'GET', '/public/user/articles?page=1&size=2', { token: U })
await req('public.user.drafts', 'GET', '/public/user/drafts?page=1&size=2', { token: U })
await req('public.user.favorites', 'GET', '/public/user/favorites?page=1&size=2', { token: U })
await req('public.user.following', 'GET', '/public/user/following', { token: U })
await req('public.user.followers', 'GET', '/public/user/followers', { token: U })
await req('public.user.readhistory', 'GET', '/public/user/read-history?page=1&size=2', { token: U })
await req('public.notifications', 'GET', '/public/notifications?page=1&size=2', { token: U })
await req('public.notifications.unread', 'GET', '/public/notifications/unread', { token: U })
await req('public.follow.check', 'GET', '/public/follow/check/1', { token: U })

// ---------- 管理端读 ----------
for (const [label, url] of [
  ['admin.article.page', '/article/page?pageNum=1&pageSize=2'],
  ['admin.article.detail', '/article/1'],
  ['admin.my_article.my', '/my_article/my?pageNum=1&pageSize=2'],
  ['admin.category.list', '/category/list'],
  ['admin.category.tree', '/category/tree'],
  ['admin.series.page', '/series/page?pageNum=1&pageSize=2'],
  ['admin.page.page', '/page/page?pageNum=1&pageSize=2'],
  ['admin.attachment.page', '/attachment/page?pageNum=1&pageSize=2'],
  ['admin.contents.content', '/contents/content'],
  ['admin.dashboard.stats', '/dashboard/stats'],
  ['admin.statistics.access', '/statistics/access'],
  ['admin.comment.page', '/comment/page?pageNum=1&pageSize=2'],
  ['admin.user.page', '/user/page?pageNum=1&pageSize=2'],
  ['admin.menu.tree', '/menu/tree'],
  ['admin.dept.list', '/dept/list'],
  ['admin.log.page', '/log/page?pageNum=1&pageSize=2'],
  ['admin.notification.page', '/notification/all?pageNum=1&pageSize=2'],
  ['admin.announcement.page', '/announcement/page?pageNum=1&pageSize=2'],
  ['admin.report.page', '/report/page?pageNum=1&pageSize=2'],
]) await req(label, 'GET', url, { token: A })

// ---------- 管理端写：分类 CRUD ----------
{
  const created = await req('admin.category.create', 'POST', '/category', { token: A, body: { name: 'E2E测试分类', description: 'e2e', sort: 999 } })
  const cid = created.json?.data?.id ?? created.json?.data
  if (created.ok && cid) {
    cleanup.categoryIds.push(cid)
    await req('admin.category.update', 'PUT', '/category', { token: A, body: { id: cid, name: 'E2E测试分类改', description: 'e2e', sort: 999 } })
    await req('admin.category.delete', 'DELETE', `/category/${cid}`, { token: A })
  }
}

// ---------- 前台写：草稿 → 发布 → 下线 → 删除 ----------
let newArticleId = null
{
  const c = await req('web.draft.create', 'POST', '/public/user/drafts', { token: U, body: { title: 'E2E 接口测试文章', content: '<p>e2e</p>', categoryId: 1, summary: 'e2e' } })
  newArticleId = c.json?.data?.id
  if (newArticleId) {
    cleanup.articleIds.push(newArticleId)
    await req('web.draft.update', 'PUT', `/public/user/drafts/${newArticleId}`, { token: U, body: { title: 'E2E 接口测试文章(改)', content: '<p>e2e2</p>', categoryId: 1, summary: 'e2e' } })
    await req('web.draft.publish', 'PUT', `/public/user/drafts/${newArticleId}/publish`, { token: U })
    await req('web.article.edit', 'GET', `/public/user/articles/${newArticleId}/edit`, { token: U })
    await req('web.article.versions', 'GET', `/public/user/articles/${newArticleId}/versions`, { token: U })
    await req('web.article.offline', 'PUT', `/public/user/articles/${newArticleId}/offline`, { token: U })
  }
}

// ---------- 互动：点赞 / 收藏 / 关注（各 toggle 两次，恢复原状） ----------
await req('web.like.on', 'POST', '/public/articles/1/like', { token: U })
await req('web.like.off', 'POST', '/public/articles/1/like', { token: U })
await req('web.favorite.on', 'POST', '/public/articles/1/favorite', { token: U })
await req('web.favorite.off', 'POST', '/public/articles/1/favorite', { token: U })
await req('web.follow.toggle1', 'POST', '/public/follow/toggle/1', { token: U })
await req('web.follow.toggle2', 'POST', '/public/follow/toggle/1', { token: U })

// ---------- 评论：创建 → 回复 → 点赞 → 管理端删除 ----------
let commentId = null
{
  const c = await req('web.comment.create', 'POST', '/public/comments', { token: U, body: { articleId: 1, content: 'E2E 接口测试评论' } })
  commentId = c.json?.data?.id
  if (commentId) {
    cleanup.commentIds.push(commentId)
    await req('web.comment.reply', 'POST', '/public/comments', { token: U, body: { articleId: 1, content: 'E2E 回复', parentId: commentId } })
    await req('web.comment.like', 'POST', `/public/comments/${commentId}/like`, { token: U })
    await req('admin.comment.delete', 'DELETE', `/comment/${commentId}`, { token: A })
  }
}

// ---------- 用户资料读 + 通知已读 ----------
await req('web.notification.readall', 'PUT', '/public/notifications/read-all', { token: U })
// ---------- AI（可能较慢，超时视为告警不计入失败） ----------
{
  const c = await req('ai.ask', 'POST', '/public/ai/ask', { token: U, body: { question: '1+1=?' } })
  if (!c.ok && c.http === 0) results[results.length - 1].notes.push('AI 接口超时（LLM 或网络），单独评估')
}
// ---------- SEO sitemap 内容 ----------
{
  const s = await fetch(BASE + '/sitemap.xml')
  const t = await s.text()
  results.push({ label: 'seo.sitemap.content', http: s.status, ok: s.status === 200 && t.includes('<urlset'), notes: [] })
  console.log(`${s.status === 200 && t.includes('<urlset') ? 'PASS' : 'FAIL'} seo.sitemap.content`)
}

// ---------- 删除测试文章 ----------
if (newArticleId) await req('web.article.delete', 'DELETE', `/public/user/articles/${newArticleId}`, { token: U })

// ---------- 汇总 ----------
const failed = results.filter((r) => !r.ok)
const summary = { total: results.length, passed: results.length - failed.length, failed: failed.length, cleanup, failures: failed.map((r) => `${r.label}: http=${r.http} code=${r.code} ${r.msg || ''} ${r.notes.join(' ')}`.trim()) }
fs.writeFileSync(path.join(__dirname, 'api-result.json'), JSON.stringify({ summary, results }, null, 2))
console.log('\n========== 汇总 ==========')
console.log(`接口/用例: ${summary.total}  通过: ${summary.passed}  失败: ${summary.failed}`)
if (failed.length) { console.log('\n失败明细:'); failed.forEach((f) => console.log('  -', f.label, 'http=' + f.http, 'code=' + f.code, f.msg || '', f.notes.join(' ').slice(0, 160))) }
console.log('\n待清理 ID:', JSON.stringify(cleanup))
process.exit(failed.length ? 1 : 0)
