import { createRouter, createWebHistory } from 'vue-router'

/**
 * 用户端路由配置
 * Layout 组件包裹首页/详情/分类/搜索页面（含顶部导航栏），登录页独立不包裹
 */
const routes = [
  {
    path: '/',
    component: () => import('@/components/Layout.vue'),
    children: [
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/Home/index.vue'),
        meta: { title: '首页' },
      },
      {
        path: 'article/:id',
        name: 'ArticleDetail',
        component: () => import('@/views/Article/detail.vue'),
        meta: { title: '文章详情' },
      },
      {
        path: 'category/:id',
        name: 'Category',
        component: () => import('@/views/Category/index.vue'),
        meta: { title: '分类' },
      },
      {
        path: 'search',
        name: 'Search',
        component: () => import('@/views/Search/index.vue'),
        meta: { title: '搜索' },
      },
      {
        path: 'profile',
        name: 'MyProfile',
        component: () => import('@/views/Profile/index.vue'),
        meta: { title: '个人中心' },
      },
      {
        path: 'profile/:userId',
        name: 'UserProfile',
        component: () => import('@/views/Profile/index.vue'),
        meta: { title: '用户主页' },
      },
      {
        path: 'tag/:tagId',
        name: 'Tag',
        component: () => import('@/views/Tag/index.vue'),
        meta: { title: '标签' },
      },
    ],
  },
  {
    path: '/write',
    name: 'Write',
    component: () => import('@/views/Write/index.vue'),
    meta: { title: '写文章', requiresAuth: true },
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login/index.vue'),
    meta: { title: '登录' },
  },
  {
    path: '/settings',
    name: 'Settings',
    component: () => import('@/views/Settings/index.vue'),
    meta: { title: '账号设置', requiresAuth: true },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 路由守卫：设置页面标题
router.beforeEach((to, from, next) => {
  document.title = to.meta.title || '源点'
  next()
})

export default router