import request from './request'

export function getContentStats() {
  return request({
    url: '/contents/content',
    method: 'get',
  })
}
