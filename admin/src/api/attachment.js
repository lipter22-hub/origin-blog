import request from './request'

// 分页查询附件
export function getAttachmentPage(params) {
  return request({
    url: '/attachment/page',
    method: 'get',
    params,
  })
}

// 删除附件
export function deleteAttachment(id) {
  return request({
    url: `/attachment/${id}`,
    method: 'delete',
  })
}
