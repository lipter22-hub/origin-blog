import request from './request'
// 获取所有分类（用于下拉选择）
export function getCategoryList() {
  return request({
    url: '/category/list',
    method: 'get'
  })
}
// 获取分类树（用于列表展示和下拉选择）
export function getCategoryTree(params) {
  return request({
    url: '/category/tree',
    method: 'get',
    params
  })
}

// 获取分类详情
export function getCategoryDetail(id) {
  return request({
    url: `/category/${id}`,
    method: 'get'
  })
}

// 新增分类
export function addCategory(data) {
  return request({
    url: '/category',
    method: 'post',
    data
  })
}

// 更新分类
export function updateCategory(data) {
  return request({
    url: '/category',
    method: 'put',
    data
  })
}

// 删除分类
export function deleteCategory(id) {
  return request({
    url: `/category/${id}`,
    method: 'delete'
  })
}
