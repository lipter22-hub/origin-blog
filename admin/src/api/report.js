import request from './request'

/**
 * 管理端举报管理 API
 */

/** 分页查询举报列表 */
export function getReportPage(params) {
  return request({ url: '/report/page', method: 'get', params })
}

/** 处理举报（已处理/驳回） */
export function handleReport(id, data) {
  return request({ url: `/report/${id}/handle`, method: 'put', data })
}
