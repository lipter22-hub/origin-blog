// 5.4 熔断 A/B 用故障注入器：模拟 ai-service “慢失败”
//
// 为什么不用直接停 ai-service：
//   停进程后 Feign 得到的是 connection refused，失败只要几毫秒，
//   熔断省下的等待时间几乎看不见，P95 对比没有意义。
//   这里让每个请求先挂 DELAY_MS，再返回 503，Feign 会抛 FeignException，
//   主站侧表现为“每次真实调用都要等 2 秒才失败”，熔断的价值才可测量。
//
// 启动（项目根目录）：
//   node tools/54/fake-ai-service.js
// 然后 admin 用 AI_SERVICE_URL=http://127.0.0.1:18085 启动（见 HANDOFF 5.4）。
//
// 环境变量：PORT（默认 18085）、DELAY_MS（默认 2000）、STATUS（默认 503）。

const http = require('http');

const PORT = Number(process.env.PORT || 18085);
const DELAY_MS = Number(process.env.DELAY_MS || 2000);
const STATUS = Number(process.env.STATUS || 503);

const server = http.createServer((req, res) => {
  // 把请求体读完，避免客户端收到 RST；内容本身不用解析
  req.on('data', () => {});
  req.on('end', () => {
    setTimeout(() => {
      res.writeHead(STATUS, { 'Content-Type': 'application/json; charset=utf-8' });
      // 200 模式返回 AiClient 期望的原始 Map（{answer: ...}），
      // 用于验证 HALF_OPEN -> CLOSED 的恢复；非 200 模式只模拟失败。
      res.end(JSON.stringify(STATUS === 200
        ? { answer: 'fake ai-service ok' }
        : { code: STATUS, msg: 'fake ai-service failure for 5.4 A/B' }));
    }, DELAY_MS);
  });
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`[fake-ai] listening on http://127.0.0.1:${PORT}, delay=${DELAY_MS}ms, status=${STATUS}`);
});

function shutdown(signal) {
  console.log(`[fake-ai] ${signal}, shutting down`);
  server.close(() => process.exit(0));
}
process.on('SIGINT', () => shutdown('SIGINT'));
process.on('SIGTERM', () => shutdown('SIGTERM'));
