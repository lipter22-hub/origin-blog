<template>
  <div class="content-analysis">
    <div class="page-header">
      <div>
        <h2>内容分析</h2>
        <p>{{ isAdmin ? '洞察文章内容数据与阅读趋势' : '我的文章数据总览' }}</p>
      </div>
    </div>

    <div class="stats-row">
      <div class="mini-stat" style="border-left-color: #409eff">
        <span class="mini-stat-val">{{ statsCards[0].value }}</span>
        <span class="mini-stat-label">文章总数</span>
      </div>
      <div class="mini-stat" style="border-left-color: #67c23a">
        <span class="mini-stat-val">{{ statsCards[1].value }}</span>
        <span class="mini-stat-label">总阅读量</span>
      </div>
      <div class="mini-stat" style="border-left-color: #e6a23c">
        <span class="mini-stat-val">{{ statsCards[2].value }}</span>
        <span class="mini-stat-label">平均阅读量</span>
      </div>
      <div class="mini-stat" style="border-left-color: #f56c6c">
        <span class="mini-stat-val">{{ statsCards[3].value }}</span>
        <span class="mini-stat-label">本月发布</span>
      </div>
      <div v-for="(item, idx) in statusData" :key="item.name" class="mini-stat" :style="{ borderLeftColor: statusColors[idx] }">
        <span class="mini-stat-val">{{ item.value }}</span>
        <span class="mini-stat-label">{{ item.name }}</span>
      </div>
    </div>

    <el-row :gutter="20">
      <el-col :span="24">
        <el-card class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>近 30 天文章发布趋势</span>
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
              <span>分类文章占比</span>
            </div>
          </template>
          <div ref="categoryChartRef" class="chart-container"></div>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12" class="chart-col">
        <el-card class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>分类平均阅读量</span>
            </div>
          </template>
          <div ref="avgChartRef" class="chart-container"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row>
      <el-col :span="24">
        <el-card class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>文章阅读量 TOP10</span>
              <el-tag size="small" effect="plain" type="warning">排行榜</el-tag>
            </div>
          </template>
          <el-table :data="topArticles" row-key="title" stripe v-loading="tableLoading" class="top-table">
            <el-table-column label="排名" width="70" align="center">
              <template #default="{ $index }">
                <span
                  class="rank-badge"
                  :class="{
                    'rank-1': $index === 0,
                    'rank-2': $index === 1,
                    'rank-3': $index === 2,
                  }"
                >{{ $index + 1 }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="title" label="文章标题" min-width="250" show-overflow-tooltip>
              <template #default="{ row }">
                <div class="article-title-cell">
                  <el-icon :size="16" color="#409eff"><Document /></el-icon>
                  <span>{{ row.title }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="views" label="阅读量" width="120" align="center" sortable>
              <template #default="{ row }">
                <span class="views-count">{{ row.views }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="categoryName" label="分类" width="130">
              <template #default="{ row }">
                <el-tag effect="light" round size="small">{{ row.categoryName || '-' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="authorName" label="作者" width="130">
              <template #default="{ row }">
                <span class="author-cell">
                  <el-icon :size="14"><User /></el-icon>
                  {{ row.authorName || '-' }}
                </span>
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
import { Document, User, TrendCharts } from '@element-plus/icons-vue'
import { getContentStats } from '@/api/contents'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const isAdmin = computed(() => userStore.user?.role === 'admin')

const statsCards = ref([
  { title: '文章总数', value: 0 },
  { title: '总阅读量', value: 0 },
  { title: '平均阅读量', value: 0 },
  { title: '发布文章数（本月）', value: 0 },
])

const statusData = ref([])
const statusColors = ['#67c23a', '#409eff', '#909399']

let trendChart = null
let categoryChart = null
let avgChart = null
const trendChartRef = ref(null)
const categoryChartRef = ref(null)
const avgChartRef = ref(null)

const topArticles = ref([])
const tableLoading = ref(false)

const loadStats = async () => {
  try {
    const res = await getContentStats()
    if (res.code === 200) {
      const data = res.data
      statsCards.value[0].value = data.totalArticles || 0
      statsCards.value[1].value = data.totalViews || 0
      statsCards.value[2].value = data.avgViews || 0
      statsCards.value[3].value = data.monthlyArticles || 0
      statusData.value = data.statusData || []
      renderTrendChart(data.trendData)
      renderCategoryChart(data.categoryData)
      renderAvgChart(data.categoryAvgData)
      topArticles.value = data.topArticles || []
    }
  } catch (error) {
    console.error('加载统计数据失败', error)
  }
}

const renderTrendChart = (trendData) => {
  if (!trendChartRef.value) return
  if (trendChart) trendChart.dispose()
  trendChart = echarts.init(trendChartRef.value)
  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
    },
    grid: { top: 20, right: 30, bottom: 30, left: 50 },
    xAxis: {
      type: 'category',
      data: trendData.dates || [],
      axisLine: { lineStyle: { color: '#dcdfe6' } },
      axisLabel: { color: '#909399' },
    },
    yAxis: {
      type: 'value',
      name: '文章数',
      splitLine: { lineStyle: { color: '#f0f0f0', type: 'dashed' } },
      axisLabel: { color: '#909399' },
    },
    series: [
      {
        data: trendData.counts || [],
        type: 'bar',
        barWidth: 16,
        itemStyle: {
          borderRadius: [6, 6, 0, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: '#409eff' },
            { offset: 1, color: '#79bbff' },
          ]),
        },
        emphasis: {
          itemStyle: { color: '#337ecc' },
        },
      },
    ],
  }
  trendChart.setOption(option)
}

const renderCategoryChart = (categoryData) => {
  if (!categoryChartRef.value) return
  if (categoryChart) categoryChart.dispose()
  categoryChart = echarts.init(categoryChartRef.value)
  const colors = ['#409eff', '#67c23a', '#e6a23c', '#f56c6c', '#909399', '#8e71c7', '#36cfc9', '#ff85c0']
  const total = (categoryData || []).reduce((sum, item) => sum + (item.value || 0), 0)
  const option = {
    tooltip: { trigger: 'item', formatter: '{b}: {c} 篇 ({d}%)' },
    legend: {
      orient: 'vertical',
      left: 0,
      top: 'center',
      textStyle: { color: '#606266' },
      formatter: (name) => {
        const item = (categoryData || []).find((d) => d.name === name)
        if (item && total > 0) {
          const pct = ((item.value / total) * 100).toFixed(1)
          return `${name}  ${pct}%`
        }
        return name
      },
    },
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
        data: (categoryData || []).map((item, i) => ({
          ...item,
          itemStyle: { color: colors[i % colors.length] },
        })),
      },
    ],
  }
  categoryChart.setOption(option)
}

const renderAvgChart = (avgData) => {
  if (!avgChartRef.value) return
  if (avgChart) avgChart.dispose()
  avgChart = echarts.init(avgChartRef.value)
  const sorted = [...(avgData || [])].sort((a, b) => b.value - a.value)
  const option = {
    tooltip: { trigger: 'axis', formatter: '{b}: {c} 次/篇' },
    grid: { top: 10, right: 30, bottom: 20, left: 10 },
    xAxis: {
      type: 'value',
      name: '阅读量',
      axisLabel: { color: '#909399' },
      splitLine: { lineStyle: { color: '#f0f0f0', type: 'dashed' } },
    },
    yAxis: {
      type: 'category',
      data: sorted.map((d) => d.name),
      axisLabel: { color: '#606266' },
      axisLine: { show: false },
      axisTick: { show: false },
    },
    series: [
      {
        type: 'bar',
        data: sorted.map((d, i) => ({
          value: d.value,
          itemStyle: {
            borderRadius: [0, 6, 6, 0],
            color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
              { offset: 0, color: '#409eff' },
              { offset: 1, color: '#79bbff' },
            ]),
          },
        })),
        barWidth: 18,
        label: {
          show: true,
          position: 'right',
          color: '#606266',
          fontSize: 12,
        },
      },
    ],
  }
  avgChart.setOption(option)
}

const handleResize = () => {
  trendChart?.resize()
  categoryChart?.resize()
  avgChart?.resize()
}

onMounted(() => {
  loadStats()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  categoryChart?.dispose()
  avgChart?.dispose()
})
</script>

<style scoped>
.content-analysis {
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
  display: flex;
  gap: 16px;
  margin-bottom: 20px;
}
.stats-row > .mini-stat {
  flex: 1;
  min-width: 0;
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

/* ========== TOP10 表格 ========== */
.top-table {
  border-radius: 8px;
  overflow: hidden;
}
.top-table :deep(.el-table__header th) {
  background: #fafafa;
  font-weight: 600;
  color: #606266;
  border-bottom: 2px solid #f0f0f0;
}
.top-table :deep(.el-table__body tr:hover > td) {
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

.article-title-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: #303133;
}

.views-count {
  font-weight: 600;
  color: #409eff;
  font-size: 15px;
}

.author-cell {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #606266;
  font-size: 14px;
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