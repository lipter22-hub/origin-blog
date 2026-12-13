import request from './request'

export function getAnnouncementPage(params) {
  return request({
    url: '/announcement/page',
    method: 'get',
    params,
  })
}

export function getAnnouncementDetail(id) {
  return request({
    url: `/announcement/${id}`,
    method: 'get',
  })
}

export function addAnnouncement(data) {
  return request({
    url: '/announcement',
    method: 'post',
    data,
  })
}

export function updateAnnouncement(data) {
  return request({
    url: '/announcement',
    method: 'put',
    data,
  })
}

export function deleteAnnouncement(id) {
  return request({
    url: `/announcement/${id}`,
    method: 'delete',
  })
}

// 推送公告给所有用户
export function pushAnnouncementToAll(id) {
  return request({
    url: `/announcement/push/${id}`,
    method: 'post'
  })
}

// 切换公告置顶状态
export function toggleAnnouncementTop(id) {
  return request({
    url: `/announcement/top/${id}`,
    method: 'put'
  })
}
