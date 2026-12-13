<template>
  <div class="dashboard">
    <div class="page-header">
      <h2>仪表盘</h2>
      <p>欢迎回来，{{ userStore.user?.nickname || '管理员' }}！</p>
    </div>

    <el-row :gutter="20" class="stats-cards">
      <el-col :xs="24" :sm="12" :md="6" v-for="(card, idx) in statsCards" :key="idx">
        <div class="stat-card" :style="{ borderTopColor: card.color }">
          <div class="stat-body">
            <div class="stat-title">{{ card.title }}</div>
            <div class="stat-value">{{ card.value }}</div>
          </div>
          <div class="stat-icon-box" :style="{ backgroundColor: card.color + '1a', color: card.color }">
            <el-icon :size="28"><component :is="card.icon" /></el-icon>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <el-col :xs="24" :lg="12" class="chart-col">
        <el-card class="panel-card">
          <template #header>
            <div class="panel-header">
              <span>{{ userStore.user?.role === 'admin' ? '近7天访问趋势' : '我的文章访问趋势' }}</span>
            </div>
          </template>
          <div ref="visitChartRef" class="chart-container"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="12" class="chart-col">
        <el-card class="panel-card">
          <template #header>
            <div class="panel-header">
              <span>文章发布趋势</span>
            </div>
          </template>
          <div ref="articleChartRef" class="chart-container"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row>
      <el-col :span="24">
        <el-card class="panel-card">
          <template #header>
            <div class="panel-header">
              <span>常用功能</span>
            </div>
          </template>
          <div class="quick-links">
            <el-button type="primary" @click="goTo('/articles')">写文章</el-button>
            <el-button type="success" @click="goTo('/users')">管理用户</el-button>
            <el-button type="warning" @click="goTo('/statistics')">访问统计</el-button>
            <el-button type="info" @click="goTo('/contents')">内容分析</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { useUserStore } from '@/stores/user'
import { getDashboardStats } from '@/api/dashboard'

const router = useRouter()
const userStore = useUserStore()

// 统计卡片数据（标题根据角色动态设置）
const statsCards = ref([
  { title: '', value: 0, icon: 'Document', color: '#409eff' },
  { title: '', value: 0, icon: 'User', color: '#67c23a' },
  { title: '', value: 0, icon: 'View', color: '#e6a23c' },
  { title: '未读通知', value: 0, icon: 'Bell', color: '#f56c6c' },
])

// 图表实例
let visitChart = null
let articleChart = null
const visitChartRef = ref(null)
const articleChartRef = ref(null)

// 根据角色设置卡片标题
const setCardTitles = () => {
  const isAdmin = userStore.user?.role === 'admin'
  statsCards.value[0].title = isAdmin ? '文章总数' : '我的文章数'
  statsCards.value[1].title = isAdmin ? '用户总数' : '我的访客量'
  statsCards.value[2].title = isAdmin ? '今日访问量' : '我的今日访问'
  // 第四个卡片标题固定为'未读通知'
}

// 加载仪表盘数据
const loadDashboardData = async () => {
  try {
    const res = await getDashboardStats()
    if (res.code === 200) {
      const data = res.data
      statsCards.value[0].value = data.totalArticles
      statsCards.value[1].value = data.totalUsers
      statsCards.value[2].value = data.todayPV
      statsCards.value[3].value = data.unreadNotifications
      // 渲染图表
      if (data.visitTrend && data.visitTrend.dates) {
        renderVisitChart({ dates: data.visitTrend.dates, pv: data.visitTrend.values })
      }
      if (data.articleTrend && data.articleTrend.dates) {
        renderArticleChart({ dates: data.articleTrend.dates, counts: data.articleTrend.values })
      }
    }
  } catch (error) {
    console.error('加载仪表盘数据失败', error)
    useMockData()
  }
}

// 模拟数据（用于测试）
const useMockData = () => {
  statsCards.value[0].value = 128
  statsCards.value[1].value = 56
  statsCards.value[2].value = 342
  statsCards.value[3].value = 8
  renderVisitChart({
    dates: ['04-14', '04-15', '04-16', '04-17', '04-18', '04-19', '04-20'],
    pv: [120, 135, 148, 170, 190, 210, 245],
  })
  renderArticleChart({
    dates: ['04-14', '04-15', '04-16', '04-17', '04-18', '04-19', '04-20'],
    counts: [2, 3, 1, 5, 4, 6, 3],
  })
}

// 渲染访问趋势折线图
const renderVisitChart = (trendData) => {
  if (!visitChartRef.value) return
  if (visitChart) visitChart.dispose()
  visitChart = echarts.init(visitChartRef.value)
  const option = {
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: trendData.dates, name: '日期' },
    yAxis: { type: 'value', name: '访问量' },
    series: [
      {
        data: trendData.pv,
        type: 'line',
        smooth: true,
        areaStyle: { opacity: 0.3 },
        lineStyle: { color: '#409eff', width: 2 },
      },
    ],
  }
  visitChart.setOption(option)
}

// 渲染文章发布趋势柱状图
const renderArticleChart = (trendData) => {
  if (!articleChartRef.value) return
  if (articleChart) articleChart.dispose()
  articleChart = echarts.init(articleChartRef.value)
  const option = {
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: trendData.dates, name: '日期' },
    yAxis: { type: 'value', name: '发布数' },
    series: [
      {
        data: trendData.counts,
        type: 'bar',
        itemStyle: { color: '#67c23a', borderRadius: [4, 4, 0, 0] },
      },
    ],
  }
  articleChart.setOption(option)
}

// 页面跳转
const goTo = (path) => {
  router.push(path)
}

// 窗口自适应
const handleResize = () => {
  visitChart?.resize()
  articleChart?.resize()
}

onMounted(() => {
  setCardTitles()
  loadDashboardData()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  visitChart?.dispose()
  articleChart?.dispose()
})
</script>

<style scoped>
.dashboard {
  padding: 24px;
}

.page-header {
  margin-bottom: 24px;
}
.page-header h2 {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 6px;
}
.page-header p {
  color: #909399;
  font-size: 14px;
}

.stats-cards {
  margin-bottom: 24px;
}

.stat-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20px 24px;
  background: #fff;
  border-radius: 12px;
  border-top: 3px solid #409eff;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  transition: box-shadow 0.3s;
}
.stat-card:hover {
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.08);
}

.stat-body {
  flex: 1;
}

.stat-title {
  font-size: 13px;
  color: #909399;
  margin-bottom: 6px;
}

.stat-value {
  font-size: 28px;
  font-weight: 700;
  color: #303133;
}

.stat-icon-box {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.chart-col {
  margin-bottom: 24px;
}

.panel-card {
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}
.panel-card :deep(.el-card__header) {
  padding: 16px 20px;
  border-bottom: 1px solid #f0f0f0;
}
.panel-header {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.chart-container {
  width: 100%;
  height: 320px;
}

.quick-links {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  padding: 8px 0;
}
.quick-links .el-button {
  border-radius: 8px;
  padding: 10px 24px;
}
</style>
