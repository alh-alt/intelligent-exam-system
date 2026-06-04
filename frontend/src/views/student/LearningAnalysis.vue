<template>
  <div class="learning-analysis">
    <div class="page-header">
      <div>
        <h1 class="page-title">学习分析</h1>
        <p class="page-subtitle">数据驱动的学习洞察与 AI 深度分析</p>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-icon" style="background: rgba(6, 182, 212, 0.1); color: var(--student-500);">
          <el-icon :size="24"><Finished /></el-icon>
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ stats.totalExams }}</div>
          <div class="stat-label">总考试次数</div>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon" style="background: rgba(16, 185, 129, 0.1); color: var(--success);">
          <el-icon :size="24"><TrendCharts /></el-icon>
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ stats.avgScore }}</div>
          <div class="stat-label">平均分</div>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon" style="background: rgba(245, 158, 11, 0.1); color: var(--warning);">
          <el-icon :size="24"><Top /></el-icon>
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ stats.maxScore }}</div>
          <div class="stat-label">最高分</div>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon" style="background: rgba(239, 68, 68, 0.1); color: var(--danger);">
          <el-icon :size="24"><Warning /></el-icon>
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ stats.wrongCount }}</div>
          <div class="stat-label">错题数量</div>
        </div>
      </div>
    </div>

    <!-- 图表区域 -->
    <div class="chart-row">
      <div class="card chart-card">
        <div class="card-header">
          <span class="card-title">成绩趋势</span>
        </div>
        <div ref="trendChartRef" class="chart-container"></div>
      </div>
      <div class="card chart-card">
        <div class="card-header">
          <span class="card-title">成绩分布</span>
        </div>
        <div ref="distributionChartRef" class="chart-container"></div>
      </div>
    </div>

    <!-- AI 深度洞察 -->
    <div class="card ai-insights-card">
      <div class="card-header">
        <div class="card-title-group">
          <el-icon :size="18" color="#7c3aed"><MagicStick /></el-icon>
          <span class="card-title">AI 学习洞察</span>
          <el-tag size="small" type="warning" v-if="aiInsight">AI 生成</el-tag>
        </div>
        <el-button
          type="primary"
          size="small"
          :loading="insightLoading"
          @click="fetchAIInsight"
        >
          <el-icon><MagicStick /></el-icon>
          {{ aiInsight ? '刷新洞察' : '生成 AI 洞察' }}
        </el-button>
      </div>

      <div v-if="insightLoading" class="insight-loading">
        <el-icon class="is-loading" :size="20"><Loading /></el-icon>
        <span>AI 正在分析你的学习数据，发现隐藏的模式和趋势...</span>
      </div>

      <div v-else-if="aiInsight" class="insight-content markdown-body" v-html="renderMarkdown(aiInsight)"></div>

      <div v-else class="insight-empty">
        <p>点击「生成 AI 洞察」，让 AI 深度分析你的学习数据</p>
        <p class="insight-empty-hint">基于你的成绩趋势、错题分布和考试表现，AI 将给出个性化的深度洞察和提升建议</p>
      </div>
    </div>

    <!-- 最近考试列表 -->
    <div class="card recent-exams">
      <div class="card-header">
        <span class="card-title">最近考试</span>
      </div>
      <el-table :data="recentExams" stripe>
        <el-table-column type="index" width="60" label="#" />
        <el-table-column prop="paperTitle" label="试卷名称" min-width="200" />
        <el-table-column prop="score" label="得分" width="100">
          <template #default="{ row }">
            <span class="score-value">{{ row.score }}</span>
            <span class="total-score"> / {{ row.totalScore }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="scoreRate" label="得分率" width="120">
          <template #default="{ row }">
            <el-progress
              :percentage="Math.round(row.scoreRate * 100)"
              :color="getProgressColor(row.scoreRate)"
              :stroke-width="8"
            />
          </template>
        </el-table-column>
        <el-table-column prop="submitTime" label="提交时间" width="180">
          <template #default="{ row }">
            {{ formatDate(row.submitTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="analyzeExam(row.id)">
              <el-icon><MagicStick /></el-icon>
              AI 分析
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 考试分析弹窗 -->
    <el-dialog v-model="examDialogVisible" title="AI 考试深度分析" width="750px" :close-on-click-modal="false">
      <div v-if="examAnalysisLoading" class="insight-loading">
        <el-icon class="is-loading" :size="20"><Loading /></el-icon>
        <span>AI 正在分析这次考试...</span>
      </div>
      <div v-else-if="examAnalysis" class="markdown-body" v-html="renderMarkdown(examAnalysis)"></div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import * as echarts from 'echarts'
import { Finished, TrendCharts, Top, Warning, MagicStick, Loading } from '@element-plus/icons-vue'
import { marked } from 'marked'
import { getStudentDashboard } from '@/api/dashboard'
import { aiKnowledgeAnalysis, aiExamAnalysis } from '@/api/common'
import request from '@/utils/request'

marked.setOptions({ breaks: true, gfm: true })

const trendChartRef = ref(null)
const distributionChartRef = ref(null)

let trendChart = null
let distributionChart = null

const stats = reactive({
  totalExams: 0,
  avgScore: 0,
  maxScore: 0,
  wrongCount: 0,
})

const recentExams = ref([])
const allScores = ref([])
const aiInsight = ref(null)
const insightLoading = ref(false)

// 考试分析弹窗
const examDialogVisible = ref(false)
const examAnalysis = ref(null)
const examAnalysisLoading = ref(false)

const fetchData = async () => {
  try {
    const [scoresRes, wrongRes] = await Promise.all([
      request.get('/student/scores', { params: { size: 100 } }),
      request.get('/wrong-questions/count'),
    ])

    const scores = scoresRes.data?.records || []
    allScores.value = scores
    recentExams.value = scores.slice(0, 10)

    if (scores.length > 0) {
      const scoreValues = scores.map(s => s.score || 0)
      stats.totalExams = scores.length
      stats.avgScore = Math.round(scoreValues.reduce((a, b) => a + b, 0) / scoreValues.length)
      stats.maxScore = Math.max(...scoreValues)
    }

    stats.wrongCount = wrongRes.data || 0

    initTrendChart(scores)
    initDistributionChart(scores)
  } catch (error) {
    console.error('获取数据失败:', error)
  }
}

// AI 洞察
const fetchAIInsight = async () => {
  insightLoading.value = true
  try {
    const res = await aiKnowledgeAnalysis()
    aiInsight.value = res.data?.analysis || null
  } catch (e) {
    console.error('AI 洞察生成失败:', e)
  } finally {
    insightLoading.value = false
  }
}

// 考试分析
const analyzeExam = async (examId) => {
  examDialogVisible.value = true
  examAnalysisLoading.value = true
  examAnalysis.value = null
  try {
    const res = await aiExamAnalysis(examId)
    examAnalysis.value = res.data?.analysis || '分析失败，请稍后重试。'
  } catch (e) {
    examAnalysis.value = '### AI 分析失败\n\n请稍后重试。'
  } finally {
    examAnalysisLoading.value = false
  }
}

const renderMarkdown = (text) => {
  if (!text) return ''
  try {
    return marked(text)
  } catch (e) {
    return text.replace(/\n/g, '<br>')
  }
}

// ==================== 图表 ====================

const initTrendChart = (scores) => {
  if (!trendChartRef.value) return
  trendChart = echarts.init(trendChartRef.value)

  const chartData = scores.slice().reverse()

  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
    },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: chartData.map((_, index) => `第${index + 1}次`),
      axisLine: { lineStyle: { color: '#e5e7eb' } },
      axisLabel: { color: '#6b7280' },
    },
    yAxis: {
      type: 'value',
      axisLine: { show: false },
      axisLabel: { color: '#6b7280' },
      splitLine: { lineStyle: { color: '#f3f4f6' } },
    },
    series: [
      {
        name: '成绩',
        type: 'line',
        smooth: true,
        data: chartData.map(s => s.score || 0),
        itemStyle: { color: '#06b6d4' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(6, 182, 212, 0.3)' },
            { offset: 1, color: 'rgba(6, 182, 212, 0.05)' },
          ]),
        },
      },
    ],
  }

  trendChart.setOption(option)
}

const initDistributionChart = (scores) => {
  if (!distributionChartRef.value) return
  distributionChart = echarts.init(distributionChartRef.value)

  const ranges = [
    { name: '90-100', min: 90, max: 100, color: '#10b981' },
    { name: '80-89', min: 80, max: 89, color: '#06b6d4' },
    { name: '70-79', min: 70, max: 79, color: '#3b82f6' },
    { name: '60-69', min: 60, max: 69, color: '#f59e0b' },
    { name: '60以下', min: 0, max: 59, color: '#ef4444' },
  ]

  const data = ranges.map(range => {
    const count = scores.filter(s => {
      const rate = s.scoreRate || 0
      const score = rate * 100
      return score >= range.min && score <= range.max
    }).length
    return {
      name: range.name,
      value: count,
      itemStyle: { color: range.color },
    }
  })

  const option = {
    tooltip: { trigger: 'item', formatter: '{b}: {c}次 ({d}%)' },
    legend: { orient: 'vertical', right: '5%', top: 'center' },
    series: [
      {
        name: '成绩分布',
        type: 'pie',
        radius: ['40%', '70%'],
        center: ['40%', '50%'],
        avoidLabelOverlap: false,
        itemStyle: { borderRadius: 10, borderColor: '#fff', borderWidth: 2 },
        label: { show: false, position: 'center' },
        emphasis: { label: { show: true, fontSize: 18, fontWeight: 'bold' } },
        labelLine: { show: false },
        data: data.some(d => d.value > 0) ? data : [
          { name: '暂无数据', value: 1, itemStyle: { color: '#e5e7eb' } },
        ],
      },
    ],
  }

  distributionChart.setOption(option)
}

const formatDate = (date) => {
  if (!date) return '-'
  return new Date(date).toLocaleString('zh-CN')
}

const getProgressColor = (rate) => {
  if (rate >= 0.8) return '#10b981'
  if (rate >= 0.6) return '#f59e0b'
  return '#ef4444'
}

const handleResize = () => {
  trendChart?.resize()
  distributionChart?.resize()
}

onMounted(() => {
  fetchData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  distributionChart?.dispose()
})
</script>

<style scoped>
.learning-analysis {
  max-width: 1200px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 24px;
  margin-bottom: 24px;
}

.stat-card {
  background: white;
  border-radius: 12px;
  padding: 24px;
  display: flex;
  align-items: center;
  gap: 16px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
  border: 1px solid var(--gray-100);
}

.stat-icon {
  width: 56px;
  height: 56px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-value {
  font-size: 28px;
  font-weight: 700;
  color: var(--gray-800);
  line-height: 1.2;
}

.stat-label {
  font-size: 14px;
  color: var(--gray-500);
  margin-top: 4px;
}

.chart-row {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 24px;
  margin-bottom: 24px;
}

.chart-card {
  min-height: 350px;
}

.chart-container {
  height: 280px;
}

/* AI 洞察卡片 */
.ai-insights-card {
  margin-bottom: 24px;
  border: 1px solid #e0e7ff;
}

.card-title-group {
  display: flex;
  align-items: center;
  gap: 8px;
}

.insight-loading {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 32px;
  justify-content: center;
  color: var(--gray-500);
  font-size: 14px;
}

.insight-content {
  padding: 16px 0;
  max-height: 500px;
  overflow-y: auto;
}

.insight-empty {
  text-align: center;
  padding: 32px;
  color: var(--gray-400);
  font-size: 14px;
}

.insight-empty-hint {
  font-size: 12px;
  color: var(--gray-300);
  margin-top: 6px;
}

.recent-exams {
  margin-bottom: 24px;
}

.score-value {
  font-weight: 600;
  color: var(--gray-800);
}

.total-score {
  color: var(--gray-400);
  font-size: 13px;
}

/* Markdown 渲染样式 */
.markdown-body {
  color: var(--gray-700);
  font-size: 14px;
  line-height: 1.8;
}
.markdown-body :deep(h2) { font-size: 17px; font-weight: 700; color: #334155; margin: 16px 0 10px 0; }
.markdown-body :deep(h3) { font-size: 15px; font-weight: 600; color: #475569; margin: 14px 0 8px 0; }
.markdown-body :deep(h4) { font-size: 14px; font-weight: 600; color: #64748b; margin: 10px 0 6px 0; }
.markdown-body :deep(p) { margin: 6px 0; }
.markdown-body :deep(ul), .markdown-body :deep(ol) { padding-left: 18px; margin: 6px 0; }
.markdown-body :deep(li) { margin: 3px 0; }
.markdown-body :deep(strong) { color: #1e293b; font-weight: 700; }
.markdown-body :deep(code) { background: #f1f5f9; padding: 1px 5px; border-radius: 3px; font-size: 12px; color: #e11d48; }
.markdown-body :deep(blockquote) { border-left: 3px solid #7c3aed; padding: 6px 12px; margin: 10px 0; background: #faf5ff; border-radius: 0 6px 6px 0; }
.markdown-body :deep(hr) { border: none; border-top: 1px solid #e2e8f0; margin: 14px 0; }
.markdown-body :deep(table) { width: 100%; border-collapse: collapse; margin: 10px 0; font-size: 13px; }
.markdown-body :deep(th) { background: #f1f5f9; padding: 6px 10px; text-align: left; font-weight: 600; border: 1px solid #e2e8f0; }
.markdown-body :deep(td) { padding: 6px 10px; border: 1px solid #e2e8f0; }

@media (max-width: 1024px) {
  .stat-grid, .chart-row { grid-template-columns: repeat(2, 1fr); }
}

@media (max-width: 640px) {
  .stat-grid, .chart-row { grid-template-columns: 1fr; }
}
</style>
