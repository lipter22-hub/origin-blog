import request from './request'

/**
 * 系列管理 API
 */

/** 分页查询系列列表 */
export function getSeriesPage(params) {
  return request({ url: '/series/page', method: 'get', params })
}

/** 获取系列详情（含文章列表） */
export function getSeriesDetail(id) {
  return request({ url: `/series/${id}`, method: 'get' })
}

/** 创建系列 */
export function createSeries(data) {
  return request({ url: '/series', method: 'post', data })
}

/** 更新系列 */
export function updateSeries(id, data) {
  return request({ url: `/series/${id}`, method: 'put', data })
}

/** 删除系列 */
export function deleteSeries(id) {
  return request({ url: `/series/${id}`, method: 'delete' })
}

/** 添加文章到系列 */
export function addArticleToSeries(seriesId, articleId) {
  return request({ url: `/series/${seriesId}/articles/${articleId}`, method: 'post' })
}

/** 从系列中移除文章 */
export function removeArticleFromSeries(seriesId, articleId) {
  return request({ url: `/series/${seriesId}/articles/${articleId}`, method: 'delete' })
}

/** 重排序系列中的文章 */
export function reorderSeriesArticles(seriesId, articleIds) {
  return request({ url: `/series/${seriesId}/articles/reorder`, method: 'put', data: articleIds })
}
