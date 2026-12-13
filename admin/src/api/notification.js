import request from './request'

// 查询未读通知
export function getUnreadNotifications(params) {
  return request({
    url: '/notification/unread',
    method: 'get',
    params,
  })
}

// 查询全部通知
export function getAllNotifications(params) {
  return request({
    url: '/notification/all',
    method: 'get',
    params,
  })
}

/**
 * 标记通知为已读（支持单条或全部）
 * @param {Object} data - 请求体
 * @param {number} data.id - 通知ID（单条标记时传）
 * @param {boolean} data.all - 是否标记全部为已读
 */
export function markAsRead(data) {
  return request({
    url: '/notification/mark-read',
    method: 'put',
    data,
  })
}

/**
 * 删除通知
 * @param {number} id - 通知ID
 */
export function deleteNotification(id) {
  return request({
    url: `/notification/${id}`,
    method: 'delete',
  })
}

/**
 * 获取未读通知数量
 */
export function getUnreadCount() {
  return request({
    url: '/notification/unread-count',
    method: 'get',
  })
}
