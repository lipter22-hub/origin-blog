import { createRouter, createWebHistory } from 'vue-router'
import Layout from '@/components/Layout.vue'
import { getToken, removeToken } from '@/utils/token'
import { useUserStore } from '@/stores/user'
import { addDynamicRoutes } from './dynamic'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', requiresAuth: false },
  },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '仪表盘', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      {
        path: 'users',
        name: 'UserManage',
        component: () => import('@/views/user/index.vue'),
        meta: { title: '用户管理', requiresAuth: true, roles: ['admin'] },
      },
      {
        path: 'menus',
        name: 'MenuManage',
        component: () => import('@/views/menu/index.vue'),
        meta: { title: '菜单管理', requiresAuth: true, roles: ['admin'] },
      },
      {
        path: 'logs',
        name: 'LogManage',
        component: () => import('@/views/log/index.vue'),
        meta: { title: '操作日志', requiresAuth: true, roles: ['admin'] },
      },
      {
        path: 'articles',
        name: 'ArticleManage',
        component: () => import('@/views/article/index.vue'),
        meta: { title: '文章管理', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      {
        path: 'article/:id',
        name: 'ArticleDetail',
        component: () => import('@/views/article/detail.vue'),
        meta: { title: '文章详情', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      {
        path: 'categories',
        name: 'CategoryManage',
        component: () => import('@/views/category/index.vue'),
        meta: { title: '分类管理', requiresAuth: true, roles: ['admin'] },
      },
      // 页面管理
      {
        path: 'pages',
        name: 'PageManage',
        component: () => import('@/views/page/index.vue'),
        meta: { title: '页面管理', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      // 附件管理
      {
        path: 'attachments',
        name: 'AttachmentManage',
        component: () => import('@/views/attachment/index.vue'),
        meta: { title: '附件管理', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      // 个人中心
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/Profile/index.vue'),
        meta: { title: '个人中心', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      // 修改密码
      {
        path: 'password',
        name: 'Password',
        component: () => import('@/views/password/index.vue'),
        meta: { title: '修改密码', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      // 通知管理
      {
        path: 'notifications',
        name: 'NotificationManage',
        component: () => import('@/views/notification/index.vue'),
        meta: { title: '通知管理', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      // 公告管理
      {
        path: 'announcement',
        name: 'Announcement',
        component: () => import('@/views/announcement/index.vue'),
        meta: { title: '公告管理', requiresAuth: true, roles: ['admin'] },
      },
      // 评论管理
      {
        path: 'comments',
        name: 'CommentManage',
        component: () => import('@/views/comment/index.vue'),
        meta: { title: '评论管理', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      // 举报管理
      {
        path: 'reports',
        name: 'ReportManage',
        component: () => import('@/views/report/index.vue'),
        meta: { title: '举报管理', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      // 系列管理
      {
        path: 'series',
        name: 'SeriesManage',
        component: () => import('@/views/series/index.vue'),
        meta: { title: '系列管理', requiresAuth: true, roles: ['admin'] },
      },
      // 内容分析
      {
        path: 'contents',
        name: 'Contents',
        component: () => import('@/views/contents/index.vue'),
        meta: { title: '内容分析', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      {
        path: 'statistics',
        name: 'AccessStatistics',
        component: () => import('@/views/statistics/index.vue'),
        meta: { title: '访问统计', requiresAuth: true, roles: ['admin', 'editor'] },
      },
      {
        path: 'my-article',
        name: 'MyArticle',
        component: () => import('@/views/my-article/index.vue'),
        meta: { title: '我的文章', requiresAuth: true, roles: ['editor', 'admin'] },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to, from, next) => {
  const token = getToken()
  const userStore = useUserStore()

  if (to.meta.requiresAuth !== false && !token) {
    next('/login')
    return
  }

  if (token && !userStore.user) {
    try {
      await userStore.fetchUserInfo()
      await addDynamicRoutes(userStore.menus)
      next({ ...to, replace: true })
    } catch (error) {
      removeToken()
      userStore.clearUser()
      next('/login')
    }
    return
  }

  // 角色校验
  if (to.meta.roles && !to.meta.roles.includes(userStore.user?.role)) {
    next('/403') // 确保有 403 页面或重定向到首页
    return
  }

  next()
})

export default router
