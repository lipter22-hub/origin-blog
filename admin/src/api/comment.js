import request from './request'

/**
 * 获取文章评论树（嵌套结构）
 * @param {number} articleId - 文章ID
 */
export function getCommentTree(articleId) {
  return request({
    url: `/comment/article/${articleId}`,
    method: 'get'
  })
}

/**
 * 发表评论或回复
 * @param {Object} data - { articleId, content, parentId?, replyToUserId? }
 */
export function createComment(data) {
  return request({
    url: '/comment',
    method: 'post',
    data
  })
}

/**
 * 管理端分页查询评论
 * @param {Object} params - { pageNum, pageSize, articleId?, status? }
 */
export function getCommentPage(params) {
  return request({
    url: '/comment/page',
    method: 'get',
    params
  })
}

export function toggleCommentStatus(id, reason) {
  return request({
    url: `/comment/status/${id}`,
    method: 'put',
    params: { reason }
  })
}

// 删除评论（逻辑删除，需审核原因）
export function deleteComment(id, reason) {
  return request({
    url: `/comment/${id}`,
    method: 'delete',
    params: { reason }
  })
}