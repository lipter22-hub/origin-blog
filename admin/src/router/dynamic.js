import router from './index'

// 记录已添加的路由路径，避免重复添加
const addedRoutes = new Set()

export function addDynamicRoutes(menus) {
  const addRoute = (menuList) => {
    menuList.forEach(menu => {
      // 只添加菜单类型（type=1）且尚未添加的路由
      if (menu.type === 1 && menu.component && !addedRoutes.has(menu.path)) {
        router.addRoute('Layout', {
          path: menu.path,
          name: menu.name,
          component: () => import(`@/views/${menu.component}`), // 直接使用模板字符串
          meta: { title: menu.name, permission: menu.permission }
        });
        addedRoutes.add(menu.path);
      }
      if (menu.children && menu.children.length) {
        addRoute(menu.children)
      }
    })
  }
  addRoute(menus)
}
