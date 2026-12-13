import request from './request'

// 分页查询操作日志
export function getLogPage(params) {
  return request({
    url: '/log/page',
    method: 'get',
    params
  })
}
