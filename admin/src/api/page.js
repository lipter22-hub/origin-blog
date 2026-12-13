import request from './request'

// 分页查询页面
export function getPagePage(params) {
  return request({
    url: '/page/page',
    method: 'get',
    params,
  })
}

// 获取页面详情
export function getPageDetail(id) {
  return request({
    url: `/page/${id}`,
    method: 'get',
  })
}

// 新增页面
export function addPage(data) {
  return request({
    url: '/page',
    method: 'post',
    data,
  })
}

// 更新页面
export function updatePage(data) {
  return request({
    url: '/page',
    method: 'put',
    data,
  })
}

// 删除页面
export function deletePage(id) {
  return request({
    url: `/page/${id}`,
    method: 'delete',
  })
}
