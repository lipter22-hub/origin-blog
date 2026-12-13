// ============================================================
// k6 压测脚本（阶段 0.7）
//
// 为什么要换成 k6，而不用 tools/load-test.ps1：
//   PowerShell 那个版本是单进程 + 每轮 WaitAll 再同步处理上万条响应体，
//   实测吞吐卡在 4~5k req/s 且 pool 从 10 调到 30 反而更慢 ——
//   说明瓶颈很可能在压测工具自己身上，那样的数字不能用来判断服务端能力。
//   k6 是 Go 写的、多协程、按恒定速率发压，本身开销极小。
//
// 用法（在项目根目录）：
//   docker run --rm -i --add-host=host.docker.internal:host-gateway ^
//     -v "%CD%\tools:/scripts:ro" grafana/k6 run /scripts/k6-load.js
//
// 覆盖参数：
//   -e URL=http://host.docker.internal:8081/public/comments/article/7
//   -e VUS=200 -e DURATION=60s
// ============================================================

import http from 'k6/http';
import { check } from 'k6';

const URL = __ENV.URL || 'http://host.docker.internal:8081/public/comments/article/7';
const VUS = Number(__ENV.VUS || 100);
const DURATION = __ENV.DURATION || '60s';

export const options = {
  scenarios: {
    steady: {
      executor: 'constant-vus',
      vus: VUS,
      duration: DURATION,
    },
  },
  // 不要一有问题就中断，先把整轮数据跑完
  thresholds: {},
};

export default function () {
  const res = http.get(URL);

  // 关键：本项目全局异常处理器把业务异常也包成 HTTP 200
  // （例如限流返回 {"code":500,"msg":"操作过于频繁，请稍后再试"}）。
  // 所以必须同时校验 HTTP 状态【和】body 里的业务 code，
  // 否则会把"被限流拒绝"统计成功。
  check(res, {
    'HTTP 200': (r) => r.status === 200,
    '业务code=200': (r) => typeof r.body === 'string' && r.body.includes('"code":200'),
  });
}
