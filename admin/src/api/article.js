import request from './request'

// 分页查询文章
export function getArticlePage(params) {
  return request({
    url: '/article/page',
    method: 'get',
    params
  })
}

// 获取文章详情
export function getArticleDetail(id) {
  return request({
    url: `/article/${id}`,
    method: 'get'
  })
}

// 新增文章
export function addArticle(data) {
  return request({
    url: '/article',
    method: 'post',
    data
  })
}

// 更新文章
export function updateArticle(data, reason) {
  return request({
    url: '/my_article',
    method: 'put',
    data,
    params: reason ? { reason } : {}
  })
}

// 删除文章
export function deleteArticle(id) {
  return request({
    url: `/article/${id}`,
    method: 'delete'
  })
}

export function likeArticle(id) {
  return request({
    url: `/article/like/${id}`,
    method: 'post'
  })
}



