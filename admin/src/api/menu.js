import request from './request'

// 获取菜单树（用于列表展示）
export function getMenuTree(params) {
  // 过滤掉 undefined 和 null 的参数
  const filteredParams = Object.fromEntries(
    Object.entries(params || {}).filter(([_, v]) => v !== undefined && v !== null && v !== '')
  )
  return request({
    url: '/menu/tree',
    method: 'get',
    params          // 将参数对象传递给 axios，axios 会自动序列化为 query string
  })
}

// 获取单个菜单详情（编辑时回显）
export function getMenuDetail(id) {
  return request({
    url: `/menu/${id}`,
    method: 'get'
  })
}

// 新增菜单
export function addMenu(data) {
  return request({
    url: '/menu',
    method: 'post',
    data
  })
}

// 更新菜单
export function updateMenu(data) {
  return request({
    url: '/menu',
    method: 'put',
    data
  })
}

// 删除菜单
export function deleteMenu(id) {
  return request({
    url: `/menu/${id}`,
    method: 'delete'
  })
}
