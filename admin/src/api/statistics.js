import request from './request'

// 访问统计接口
export function getAccessStats() {
  return request({
    url: '/statistics/access',
    method: 'get',
  })
}
