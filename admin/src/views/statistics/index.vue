<template>
  <div class="access-statistics">
    <div class="page-header">
      <div>
        <h2>{{ isAdmin ? '访问统计' : '我的文章统计' }}</h2>
        <p>{{ isAdmin ? '监控网站访问流量与用户行为数据' : '查看我的文章发布与阅读数据' }}</p>
      </div>
    </div>

    <el-row :gutter="16" class="stats-row">
      <el-col :xs="24" :sm="12" :md="6">
        <div class="mini-stat" style="border-left-color: #409eff">
          <span class="mini-stat-val">{{ statsCards[0].value }}</span>
          <span class="mini-stat-label">{{ cardLabels[0] }}</span>
        </div>
      </el-col>
      <el-col :xs="24" :sm="12" :md="6">
        <div class="mini-stat" style="border-left-color: #67c23a">
          <span class="mini-stat-val">{{ statsCards[1].value }}</span>
          <span class="mini-stat-label">{{ cardLabels[1] }}</span>
        </div>
      </el-col>
      <el-col :xs="24" :sm="12" :md="6">
        <div class="mini-stat" style="border-left-color: #e6a23c">
          <span class="mini-stat-val">{{ statsCards[2].value }}</span>
          <span class="mini-stat-label">{{ cardLabels[2] }}</span>
        </div>
      </el-col>
      <el-col :xs="24" :sm="12" :md="6">
        <div class="mini-stat" style="border-left-color: #f56c6c">
          <span class="mini-stat-val">{{ statsCards[3].value }}</span>
          <span class="mini-stat-label">{{ cardLabels[3] }}</span>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <el-col :span="24">
        <el-card class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>{{ isAdmin ? '近 7 天访问趋势' : '近 7 天发稿趋势' }}</span>
              <el-tag v-if="isAdmin" size="small" effect="plain">PV / UV</el-tag>
              <el-tag v-else size="small" effect="plain">文章发布数</el-tag>
            </div>
          </template>
          <div ref="trendChartRef" class="chart-container"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <el-col :xs="24" :lg="12" class="chart-col">
        <el-card class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>{{ isAdmin ? '访问来源分布' : '分类文章分布' }}</span>
            </div>
          </template>
          <div ref="sourceChartRef" class="chart-container"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="12" class="chart-col">
        <el-card class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>{{ isAdmin ? '热门页面 TOP10' : '我的热门文章 TOP10' }}</span>
            </div>
          </template>
          <el-table :data="hotPages" row-key="url" stripe v-loading="tableLoading" class="hot-table" max-height="350">
            <el-table-column label="排名" width="70" align="center">
              <template #default="{ $index }">
                <span
                  class="rank-badge"
                  :class="{
                    'rank-top': $index < 3,
                    'rank-1': $index === 0,
                    'rank-2': $index === 1,
                    'rank-3': $index === 2,
                  }"
                >{{ $index + 1 }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="title" :label="isAdmin ? '页面标题' : '文章标题'" min-width="200" show-overflow-tooltip />
            <el-table-column prop="views" :label="isAdmin ? '访问量' : '阅读量'" width="100" align="center" sortable>
              <template #default="{ row }">
                <span class="views-count">{{ row.views }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="url" :label="isAdmin ? 'URL' : '来源'" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="url-text">{{ row.url }}</span>
              </template>
            </el-table-column>
            <template #empty>
              <div class="empty-block">
                <el-icon :size="40"><TrendCharts /></el-icon>
                <p>暂无数据</p>
              </div>
            </template>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, computed } from 'vue'
import * as echarts from 'echarts'
import { TrendCharts } from '@element-plus/icons-vue'
import { getAccessStats } from '@/api/statistics'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const isAdmin = computed(() => userStore.user?.role === 'admin')

const cardLabels = computed(() =>
  isAdmin.value
    ? ['今日访问量 (PV)', '今日独立访客 (UV)', '总访问量 (PV)', '跳出率']
    : ['文章总数', '本月发布', '总阅读量', '跳出率']
)

const statsCards = ref([
  { value: 0 },
  { value: 0 },
  { value: 0 },
  { value: '0%' },
])

let trendChart = null
let sourceChart = null
const trendChartRef = ref(null)
const sourceChartRef = ref(null)

const hotPages = ref([])
const tableLoading = ref(false)

const loadStats = async () => {
  try {
    const res = await getAccessStats()
    if (res.code === 200) {
      const data = res.data
      statsCards.value[0].value = data.todayPV || 0
      statsCards.value[1].value = data.todayUV || 0
      statsCards.value[2].value = data.totalPV || 0
      statsCards.value[3].value = data.bounceRate ? `${data.bounceRate}%` : '0%'
      renderTrendChart(data.trendData)
      renderSourceChart(data.sourceData)
      hotPages.value = data.hotPages || []
    }
  } catch (error) {
    console.error('加载访问统计数据失败', error)
  }
}

const renderTrendChart = (trendData) => {
  if (!trendChartRef.value) return
  if (trendChart) trendChart.dispose()
  trendChart = echarts.init(trendChartRef.value)

  const legendData = isAdmin.value ? ['PV', 'UV'] : ['发布数']
  const series = [
    {
      name: isAdmin.value ? 'PV' : '发布数',
      type: 'line',
      data: trendData.pv || [],
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      lineStyle: { color: '#409eff', width: 3 },
      itemStyle: { color: '#409eff' },
      areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
        { offset: 0, color: 'rgba(64,158,255,0.3)' },
        { offset: 1, color: 'rgba(64,158,255,0.02)' },
      ]) },
    },
  ]
  if (isAdmin.value) {
    series.push({
      name: 'UV',
      type: 'line',
      data: trendData.uv || [],
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      lineStyle: { color: '#67c23a', width: 3 },
      itemStyle: { color: '#67c23a' },
      areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
        { offset: 0, color: 'rgba(103,194,58,0.3)' },
        { offset: 1, color: 'rgba(103,194,58,0.02)' },
      ]) },
    })
  }
  const option = {
    tooltip: { trigger: 'axis' },
    legend: { data: legendData, bottom: 0 },
    grid: { top: 20, right: 30, bottom: 40, left: 50 },
    xAxis: {
      type: 'category',
      data: trendData.dates || [],
      axisLine: { lineStyle: { color: '#dcdfe6' } },
      axisLabel: { color: '#909399' },
    },
    yAxis: {
      type: 'value',
      name: '数量',
      splitLine: { lineStyle: { color: '#f0f0f0', type: 'dashed' } },
      axisLabel: { color: '#909399' },
    },
    series,
  }
  trendChart.setOption(option)
}

const renderSourceChart = (sourceData) => {
  if (!sourceChartRef.value) return
  if (sourceChart) sourceChart.dispose()
  sourceChart = echarts.init(sourceChartRef.value)
  const colors = ['#409eff', '#67c23a', '#e6a23c', '#f56c6c', '#909399', '#8e71c7', '#36cfc9', '#ff85c0']
  const option = {
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { orient: 'vertical', left: 0, top: 'center', textStyle: { color: '#606266' } },
    series: [
      {
        type: 'pie',
        radius: ['45%', '72%'],
        center: ['62%', '50%'],
        avoidLabelOverlap: false,
        itemStyle: {
          borderRadius: 6,
          borderColor: '#fff',
          borderWidth: 3,
        },
        label: { show: false },
        emphasis: {
          label: { show: true, fontSize: 16, fontWeight: 'bold' },
          scaleSize: 8,
        },
        data: (sourceData || []).map((item, i) => ({
          ...item,
          itemStyle: { color: colors[i % colors.length] },
        })),
      },
    ],
  }
  sourceChart.setOption(option)
}

const handleResize = () => {
  trendChart?.resize()
  sourceChart?.resize()
}

onMounted(() => {
  loadStats()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  sourceChart?.dispose()
})
</script>

<style scoped>
.access-statistics {
  padding: 24px;
}

/* ========== 页头 ========== */
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 20px;
}
.page-header h2 {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
}
.page-header p {
  font-size: 13px;
  color: #909399;
}

/* ========== 统计卡片 ========== */
.stats-row {
  margin-bottom: 20px;
}

.mini-stat {
  background: #fff;
  border-radius: 10px;
  border-left: 3px solid #409eff;
  padding: 16px 20px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  box-shadow: 0 1px 8px rgba(0, 0, 0, 0.03);
  transition: box-shadow 0.2s;
}
.mini-stat:hover {
  box-shadow: 0 3px 16px rgba(0, 0, 0, 0.06);
}
.mini-stat-val {
  font-size: 24px;
  font-weight: 700;
  color: #303133;
}
.mini-stat-label {
  font-size: 12px;
  color: #909399;
}

/* ========== 图表卡片 ========== */
.chart-card {
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  margin-bottom: 20px;
}
.chart-card :deep(.el-card__header) {
  padding: 16px 20px;
  border-bottom: 1px solid #f0f0f0;
}
.chart-header {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.chart-container {
  width: 100%;
  height: 340px;
}

.chart-col {
  margin-bottom: 0;
}

/* ========== 热门页面表格 ========== */
.hot-table {
  border-radius: 8px;
  overflow: hidden;
}
.hot-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.hot-table :deep(.el-table__body tr:hover > td) {
  background-color: #f5f7fa !important;
}

.rank-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  font-size: 13px;
  font-weight: 700;
  background: #f5f7fa;
  color: #909399;
}
.rank-badge.rank-top {
  background: #f5f7fa;
  color: #303133;
}
.rank-badge.rank-1 {
  background: linear-gradient(135deg, #f56c6c, #e6a23c);
  color: #fff;
}
.rank-badge.rank-2 {
  background: linear-gradient(135deg, #909399, #b0b4bb);
  color: #fff;
}
.rank-badge.rank-3 {
  background: linear-gradient(135deg, #cd9a5b, #d4a76a);
  color: #fff;
}

.views-count {
  font-weight: 600;
  color: #409eff;
}

.url-text {
  font-size: 12px;
  color: #909399;
  font-family: 'Consolas', 'Courier New', monospace;
}

.empty-block {
  padding: 40px 20px;
  text-align: center;
  color: #c0c4cc;
}
.empty-block .el-icon {
  margin-bottom: 10px;
}
.empty-block p {
  font-size: 14px;
}
</style>