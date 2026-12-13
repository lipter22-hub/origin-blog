// 前端 E2E 冒烟：用系统 Edge（playwright-core）渲染真实页面，采集接口失败、控制台错误、页面异常
// 用法：node frontend-smoke.mjs
import { chromium } from 'playwright-core'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const auth = JSON.parse(fs.readFileSync(path.join(__dirname, '.auth.json'), 'utf8'))
const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'
const ADMIN = 'http://localhost:5173'
const WEB = 'http://localhost:5174'
const SHOTS = path.join(__dirname, 'screenshots')
fs.mkdirSync(SHOTS, { recursive: true })

const results = []
const IGNORE_URL = [
  /\.(png|jpg|jpeg|webp|gif|svg|ico|woff2?|ttf)(\?|$)/i,
  /aliyuncs\.com/i,
  /\/actuator\//,
  /\/auth\/captcha/,
  /localhost:9411/,
]
const CODE_FAIL = [] // 业务 code != 200 的响应（排除轮询类）

function isIgnored(url) { return IGNORE_URL.some((r) => r.test(url)) }

async function newAuthContext(browser, token, user) {
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  if (token) {
    await ctx.addInitScript(({ token, user }) => {
      localStorage.setItem('cms_token', token)
      if (user) localStorage.setItem('cms_user', JSON.stringify(user))
    }, { token, user })
  }
  return ctx
}

async function visit(page, label, url, shotName) {
  const issues = { api: [], console: [], pageerror: [], bodyHints: [] }
  const handler = () => {}
  const onResponse = async (resp) => {
    const u = resp.url()
    if (isIgnored(u)) return
    const status = resp.status()
    if (status >= 400) { issues.api.push(`${status} ${u.replace(/^https?:\/\/[^/]+/, '')}`); return }
    const ctype = resp.headers()['content-type'] || ''
    if (ctype.includes('application/json')) {
      try {
        const body = await resp.json()
        if (body && typeof body.code === 'number' && body.code !== 200) {
          issues.api.push(`code=${body.code} ${u.replace(/^https?:\/\/[^/]+/, '')}`)
        }
      } catch { /* 非 JSON 或已消费 */ }
    }
  }
  page.on('response', onResponse)
  page.on('console', (msg) => { if (msg.type() === 'error') issues.console.push(msg.text().slice(0, 200)) })
  page.on('pageerror', (err) => issues.pageerror.push(String(err).slice(0, 300)))
  const t0 = Date.now()
  let httpError = null
  try {
    const resp = await page.goto(url, { waitUntil: 'domcontentloaded', timeout: 30000 })
    if (resp && resp.status() >= 400) httpError = `HTTP ${resp.status()}`
  } catch (e) { httpError = String(e).slice(0, 200) }
  await page.waitForTimeout(4500)
  const bodyText = (await page.locator('body').innerText().catch(() => '') || '')
  for (const hint of ['系统内部错误', '请求失败', '加载失败', '404', 'Cannot read properties']) {
    if (bodyText.includes(hint)) issues.bodyHints.push(hint)
  }
  await page.screenshot({ path: path.join(SHOTS, `${shotName}.png`), fullPage: false }).catch(() => {})
  const urlAfter = page.url().replace(/^https?:\/\/[^/]+/, '')
  const ok = !httpError && issues.console.length === 0 && issues.pageerror.length === 0 && issues.bodyHints.length === 0
  results.push({ label, url, urlAfter, ms: Date.now() - t0, httpError, ok, ...issues })
  console.log(`${ok ? 'PASS' : 'FAIL'} ${label.padEnd(22)} ${urlAfter}  api=${issues.api.length} console=${issues.console.length} pageerror=${issues.pageerror.length} hints=${issues.bodyHints.join(',')}`)
  if (issues.api.length) issues.api.slice(0, 6).forEach((x) => console.log('       api:', x))
  if (issues.console.length) issues.console.slice(0, 4).forEach((x) => console.log('       console:', x))
  if (issues.pageerror.length) issues.pageerror.slice(0, 3).forEach((x) => console.log('       pageerror:', x))
  page.off('response', onResponse)
}

const browser = await chromium.launch({ executablePath: EDGE, headless: true, args: ['--disable-gpu', '--no-first-run'] })

// ---------- 管理端 ----------
const adminCtx = await newAuthContext(browser, auth.adminToken, auth.adminUser)
const adminPage = await adminCtx.newPage()
const adminPages = [
  ['dashboard', '/dashboard'],
  ['articles', '/articles'],
  ['article-detail', '/article/1'],
  ['my-article', '/my-article'],
  ['categories', '/categories'],
  ['series', '/series'],
  ['pages', '/pages'],
  ['attachments', '/attachments'],
  ['comments', '/comments'],
  ['users', '/users'],
  ['menus', '/menus'],
  ['logs', '/logs'],
  ['notifications', '/notifications'],
  ['announcement', '/announcement'],
  ['reports', '/reports'],
  ['contents', '/contents'],
  ['statistics', '/statistics'],
  ['profile', '/profile'],
  ['password', '/password'],
]
for (const [name, p] of adminPages) await visit(adminPage, `admin:${name}`, ADMIN + p, `admin-${name}`)

// 交互：用户管理搜索
try {
  const issuesBefore = results.length
  await adminPage.goto(ADMIN + '/users', { waitUntil: 'domcontentloaded', timeout: 30000 })
  await adminPage.waitForTimeout(3500)
  const userInput = adminPage.getByPlaceholder('请输入用户名')
  if (await userInput.count()) {
    await userInput.fill('admin')
    await adminPage.getByRole('button', { name: '搜索' }).first().click()
    await adminPage.waitForTimeout(2000)
    const rowText = await adminPage.locator('.el-table__body').innerText().catch(() => '')
    const ok = rowText.includes('admin')
    results.push({ label: 'admin:user-search', url: '/users', ok, api: [], console: [], pageerror: [], bodyHints: [] })
    console.log(`${ok ? 'PASS' : 'FAIL'} admin:user-search        结果包含 admin=${ok}`)
  } else {
    results.push({ label: 'admin:user-search', url: '/users', ok: false, api: ['未找到用户名输入框'], console: [], pageerror: [], bodyHints: [] })
    console.log('FAIL admin:user-search        未找到用户名输入框')
  }
} catch (e) {
  results.push({ label: 'admin:user-search', url: '/users', ok: false, api: [String(e).slice(0, 150)], console: [], pageerror: [], bodyHints: [] })
  console.log('FAIL admin:user-search', String(e).slice(0, 150))
}

// 交互：页面管理-编辑弹窗（回归：3G 后 /page/{id} 缺失会 500）
try {
  const apiIssues = []
  const onResp = async (resp) => {
    const u = resp.url()
    if (isIgnored(u)) return
    if (resp.status() >= 400) { apiIssues.push(`${resp.status()} ${u.replace(/^https?:\/\/[^/]+/, '')}`); return }
    const ctype = resp.headers()['content-type'] || ''
    if (ctype.includes('application/json')) {
      try { const b = await resp.json(); if (b && typeof b.code === 'number' && b.code !== 200) apiIssues.push(`code=${b.code} ${u.replace(/^https?:\/\/[^/]+/, '')}`) } catch { /* ignore */ }
    }
  }
  adminPage.on('response', onResp)
  await adminPage.goto(ADMIN + '/pages', { waitUntil: 'domcontentloaded', timeout: 30000 })
  await adminPage.waitForTimeout(3500)
  const editBtn = adminPage.getByRole('button', { name: '编辑' }).first()
  let ok = false
  let detail = ''
  if (await editBtn.count()) {
    await editBtn.click()
    await adminPage.waitForTimeout(2000)
    const dialog = adminPage.locator('.el-dialog').first()
    ok = await dialog.isVisible().catch(() => false)
    const titleInput = dialog.locator('input').first()
    detail = await titleInput.inputValue().catch(() => '')
    await adminPage.keyboard.press('Escape')
    await adminPage.waitForTimeout(500)
  } else {
    ok = false
    detail = '未找到编辑按钮'
  }
  const pageEditOk = ok && !apiIssues.length
  results.push({ label: 'admin:page-edit-dialog', url: '/pages', ok: pageEditOk, api: apiIssues, console: [], pageerror: [], bodyHints: [] })
  console.log(`${pageEditOk ? 'PASS' : 'FAIL'} admin:page-edit-dialog     弹窗=${ok} 标题="${detail}" api=${apiIssues.length}`)
  if (apiIssues.length) apiIssues.slice(0, 4).forEach((x) => console.log('       api:', x))
  adminPage.off('response', onResp)
} catch (e) {
  results.push({ label: 'admin:page-edit-dialog', url: '/pages', ok: false, api: [String(e).slice(0, 150)], console: [], pageerror: [], bodyHints: [] })
  console.log('FAIL admin:page-edit-dialog', String(e).slice(0, 150))
}

// 未登录登录页
const anonCtx = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const anonPage = await anonCtx.newPage()
await visit(anonPage, 'admin:login', ADMIN + '/login', 'admin-login')

// ---------- 用户端 ----------
const webCtx = await newAuthContext(browser, auth.userToken, auth.webUser)
const webPage = await webCtx.newPage()
const webPages = [
  ['home', '/'],
  ['article-detail', '/article/1'],
  ['search', '/search?keyword=Java'],
  ['category', '/category/1'],
  ['tag', '/tag/1'],
  ['write', '/write'],
  ['profile', '/profile'],
  ['user-profile', '/profile/1'],
  ['settings', '/settings'],
]
for (const [name, p] of webPages) await visit(webPage, `web:${name}`, WEB + p, `web-${name}`)

// 交互：搜索结果必须有内容
await webPage.goto(WEB + '/search?keyword=Java', { waitUntil: 'domcontentloaded', timeout: 30000 })
await webPage.waitForTimeout(4000)
const searchText = await webPage.locator('body').innerText().catch(() => '')
const searchOk = /Java|文章|结果/.test(searchText)
results.push({ label: 'web:search-result', url: '/search?keyword=Java', ok: searchOk, api: [], console: [], pageerror: [], bodyHints: [] })
console.log(`${searchOk ? 'PASS' : 'FAIL'} web:search-result          页面包含结果内容=${searchOk}`)

const anonWeb = await (await browser.newContext()).newPage()
await visit(anonWeb, 'web:login', WEB + '/login', 'web-login')

await browser.close()

// ---------- 汇总 ----------
const failed = results.filter((r) => !r.ok)
const summary = {
  tested: results.length,
  passed: results.length - failed.length,
  failed: failed.length,
  failures: failed.map((r) => ({ label: r.label, url: r.urlAfter || r.url, api: r.api, console: r.console, pageerror: r.pageerror, bodyHints: r.bodyHints })),
}
fs.writeFileSync(path.join(__dirname, 'result.json'), JSON.stringify({ summary, results }, null, 2))
console.log('\n========== 汇总 ==========')
console.log(`页面/用例: ${summary.tested}  通过: ${summary.passed}  失败: ${summary.failed}`)
process.exit(failed.length ? 1 : 0)
