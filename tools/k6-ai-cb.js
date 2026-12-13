// ============================================================
// 5.4 熔断 A/B 压测（AI 接口 + 主站可用性）
//
// 与 tools/k6-load.js 的区别：
//   · 这个脚本发 POST /public/ai/ask（k6-load.js 只支持 GET）；
//   · 同时跑一个低频 /public/articles 场景，观察 AI 故障期间主站是否仍可用；
//   · 用独立的 Trend/Rate/Counter 指标，最后输出一行 JSON 方便 PowerShell 解析。
//
// 用法（项目根目录，需先启动网关和 admin，admin 指向慢失败注入器）：
//   docker run --rm -i --add-host=host.docker.internal:host-gateway ^
//     -v "%CD%\tools:/scripts:ro" grafana/k6 run /scripts/k6-ai-cb.js ^
//     -e AI_VUS=10 -e DURATION=30s
//
// 覆盖参数：
//   BASE_URL   默认 http://host.docker.internal:8080（走网关）
//   AI_VUS     AI 场景并发（默认 10）
//   SITE_RATE  主站探测场景的恒定到达率/秒（默认 1，避免 /public/articles 限流）
//   DURATION   两个场景的持续时间（默认 30s）
//   QUESTION   AI 问题（默认 ASCII，避免 header/编码问题）
// ============================================================

import http from 'k6/http';
import { Trend, Rate, Counter } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://host.docker.internal:8080';
const AI_VUS = Number(__ENV.AI_VUS || 10);
const SITE_RATE = Number(__ENV.SITE_RATE || 1);
const DURATION = __ENV.DURATION || '30s';
const QUESTION = __ENV.QUESTION || 'capital of France? answer one word';

export const options = {
  scenarios: {
    ai: {
      executor: 'constant-vus',
      exec: 'aiFlow',
      vus: AI_VUS,
      duration: DURATION,
    },
    site: {
      executor: 'constant-arrival-rate',
      exec: 'siteFlow',
      rate: SITE_RATE,
      timeUnit: '1s',
      duration: DURATION,
      preAllocatedVUs: 2,
      maxVUs: 5,
    },
  },
  // k6 默认 summary 只给 p95；显式要求输出中位数和 p99 用于对比表。
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
  thresholds: {},
};

// 自定义指标：每个场景单独统计，避免被另一个场景的请求混进平均值。
//
// 指标语义（5.4 实测后明确）：
//   ai_real_ok  = 真正拿到 AI 原始回答（非降级文案）
//   ai_fallback = 命中熔断/降级，HTTP 200 且 body code=200，但 answer 是降级文案
//   ai_failed   = HTTP 非 200 或 body code!=200（如熔断关闭时 FeignException 透传）
// 所以 CB 打开后 failed 会是 0、fallback 会暴涨；判断熔断是否生效看 real_ok/fallback，
// 不要只看 k6 built-in 的 http_req_failed（降级响应也是 HTTP 200）。
const aiDuration = new Trend('ai_duration', true);
const aiBusinessOk = new Rate('ai_business_ok');
const aiRequests = new Counter('ai_requests');
const aiRealOk = new Counter('ai_real_ok');
const aiFallback = new Counter('ai_fallback');
const aiFailed = new Counter('ai_failed');
const siteDuration = new Trend('site_duration', true);
const siteOk = new Rate('site_ok');
const siteRequests = new Counter('site_requests');

function parseJson(text) {
  try {
    return JSON.parse(text);
  } catch (e) {
    return null;
  }
}

export function aiFlow() {
  const res = http.post(
    `${BASE_URL}/public/ai/ask`,
    JSON.stringify({ question: QUESTION }),
    {
      headers: { 'Content-Type': 'application/json' },
      tags: { name: 'ai-ask' },
      timeout: '20s',
    },
  );

  const body = parseJson(res.body);
  const code = body && body.code;
  const answer = body && body.data && body.data.answer;
  const businessOk = res.status === 200 && code === 200;
  const isFallback = typeof answer === 'string'
    && answer.indexOf('AI 服务暂时不可用') !== -1;

  aiRequests.add(1);
  aiDuration.add(res.timings.duration);
  aiBusinessOk.add(businessOk);
  if (!businessOk) {
    aiFailed.add(1);
  } else if (isFallback) {
    aiFallback.add(1);
  } else {
    aiRealOk.add(1);
  }
}

export function siteFlow() {
  const res = http.get(`${BASE_URL}/public/articles?page=1&size=1`, {
    tags: { name: 'site-articles' },
    timeout: '10s',
  });
  const body = parseJson(res.body);
  const ok = res.status === 200 && body && body.code === 200;

  siteRequests.add(1);
  siteDuration.add(res.timings.duration);
  siteOk.add(Boolean(ok));
}

function metricValue(metric, key, fallback) {
  if (metric && metric.values && metric.values[key] !== undefined) {
    return metric.values[key];
  }
  return fallback === undefined ? null : fallback;
}

export function handleSummary(data) {
  const out = {
    duration_ms: Math.round(data.state.testRunDurationMs),
    ai: {
      requests: metricValue(data.metrics.ai_requests, 'count'),
      avg_ms: metricValue(data.metrics.ai_duration, 'avg'),
      p50_ms: metricValue(data.metrics.ai_duration, 'med'),
      p95_ms: metricValue(data.metrics.ai_duration, 'p(95)'),
      p99_ms: metricValue(data.metrics.ai_duration, 'p(99)'),
      business_ok_rate: metricValue(data.metrics.ai_business_ok, 'rate'),
      real_ok: metricValue(data.metrics.ai_real_ok, 'count', 0),
      fallback: metricValue(data.metrics.ai_fallback, 'count', 0),
      failed: metricValue(data.metrics.ai_failed, 'count', 0),
    },
    site: {
      requests: metricValue(data.metrics.site_requests, 'count'),
      avg_ms: metricValue(data.metrics.site_duration, 'avg'),
      p95_ms: metricValue(data.metrics.site_duration, 'p(95)'),
      ok_rate: metricValue(data.metrics.site_ok, 'rate'),
    },
  };

  // 覆盖 k6 默认 summary，只输出一行机器可读结果，方便 PowerShell 直接截取。
  // 需要完整默认报告时删掉 handleSummary 即可。
  return {
    stdout: `\nK6_RESULT ${JSON.stringify(out)}\n`,
  };
}
