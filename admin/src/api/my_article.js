import request from './request'

// 获取我的文章列表
export function getMyArticles(params) {
  return request({
    url: '/my_article/my',
    method: 'get',
    params,
  })
}

// 新增我的文章
export function addMyArticle(data) {
  return request({
    url: '/my_article/write',
    method: 'post',
    data,
  })
}

// 删除我的文章
export function deleteMyArticle(id) {
  return request({
    url: `/my_article/${id}`,
    method: 'delete',
  })
}

// 更新我的文章
export function updateMyArticle(data) {
  return request({
    url: '/my_article',
    method: 'put',
    data,
  })
}

// 切换个人置顶
export function toggleUserTop(id) {
  return request({
    url: `/my_article/user-top/${id}`,
    method: 'put'
  })
}
