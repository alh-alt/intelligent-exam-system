<template>
  <div class="dashboard">
    <h2 class="page-title">学习概览</h2>
    <div class="stat-cards">
      <div class="stat-card" v-for="(card, i) in cards" :key="i">
        <div class="stat-icon" :class="card.color">
          <el-icon :size="28"><component :is="card.icon" /></el-icon>
        </div>
        <div class="stat-info">
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </div>
      </div>
    </div>
    <div class="charts-row">
      <div class="chart-card"><h3>错题题型分布</h3><div ref="wrongChart" style="height:300px"></div></div>
      <div class="chart-card"><h3>最近成绩</h3>
        <el-table :data="data.recentScores || []" size="small" max-height="300">
          <el-table-column prop="paperTitle" label="试卷" />
          <el-table-column label="得分" width="120">
            <template #default="{ row }">{{ row.score || 0 }} / {{ row.totalScore || 0 }}</template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="80">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status==='GRADED'?'success':'warning'">{{ row.status==='GRADED'?'已批改':'已提交' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="submitTime" label="时间" width="160" />
        </el-table>
      </div>
    </div>

    <!-- AI 学情报告（升级版） -->
    <div class="ai-report-card">
      <div class="ai-report-header">
        <div class="ai-report-title">
          <el-icon :size="20"><MagicStick /></el-icon>
          <span>AI 学情深度分析</span>
          <el-tag size="small" type="warning" v-if="report">AI 生成</el-tag>
        </div>
        <div class="ai-report-actions">
          <el-button
            v-if="report"
            text
            size="small"
            @click="expandReport = !expandReport"
          >
            {{ expandReport ? '收起' : '展开' }}报告
          </el-button>
          <el-button
            type="primary"
            size="small"
            :loading="reportLoading"
            @click="fetchAIReport"
          >
            <el-icon><Refresh /></el-icon>
            {{ report ? '刷新报告' : '生成深度报告' }}
          </el-button>
        </div>
      </div>

      <!-- 加载状态 -->
      <div v-if="reportLoading" class="ai-report-loading">
        <div class="loading-animation">
          <div class="pulse-ring"></div>
          <el-icon :size="32"><MagicStick /></el-icon>
        </div>
        <div class="loading-info">
          <p class="loading-title">AI 正在深度分析你的学习数据</p>
          <p class="loading-detail">正在汇总考试成绩、错题分布、知识掌握情况...</p>
        </div>
      </div>

      <!-- 报告内容 -->
      <div v-else-if="report" class="ai-report-body">
        <div class="report-preview" v-if="!expandReport">
          <!-- 摘要预览 -->
          <div class="report-summary-bar">
            <p>{{ reportPreview }}</p>
          </div>
        </div>
        <div v-else class="report-full markdown-body" v-html="renderMarkdown(report)"></div>
      </div>

      <!-- 空状态 -->
      <div v-else class="ai-report-empty">
        <div class="empty-icon">
          <el-icon :size="36"><Document /></el-icon>
        </div>
        <p>点击「生成深度报告」，AI 将基于你的学习数据<br>生成全面的学情分析报告</p>
        <p class="empty-hint">报告包含：总体评估 · 优势分析 · 薄弱诊断 · 趋势预测 · 提升方案</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount, nextTick, computed } from 'vue'
import { Reading, Tickets, TrendCharts, WarningFilled, MagicStick, Refresh, Document } from '@element-plus/icons-vue'
import { getStudentDashboard } from '@/api/dashboard'
import { aiLearningReport } from '@/api/common'
import { marked } from 'marked'
import * as echarts from 'echarts'

marked.setOptions({ breaks: true, gfm: true })

const data = reactive({ enrolledCourses: 0, completedExams: 0, avgScore: 0, wrongQuestions: 0, wrongTypeDistribution: {}, recentScores: [] })
const wrongChart = ref(null)
const report = ref(null)
const reportLoading = ref(false)
const expandReport = ref(false)

const cards = computed(() => [
  { icon: Reading, color: 'blue', value: data.enrolledCourses, label: '选修课程' },
  { icon: Tickets, color: 'green', value: data.completedExams, label: '已完成考试' },
  { icon: TrendCharts, color: 'yellow', value: data.avgScore, label: '平均分' },
  { icon: WarningFilled, color: 'red', value: data.wrongQuestions, label: '错题数量' },
])

// 报告预览（截取前150字）
const reportPreview = computed(() => {
  if (!report.value) return ''
  // 去掉 markdown 标记，取纯文本
  const text = report.value
    .replace(/#{1,4}\s/g, '')
    .replace(/\*\*/g, '')
    .replace(/\*/g, '')
    .replace(/`/g, '')
    .replace(/\n+/g, ' ')
    .trim()
  return text.length > 180 ? text.substring(0, 180) + '...' : text
})

const typeNames = { SINGLE: '单选', MULTIPLE: '多选', JUDGE: '判断', FILL: '填空', SHORT_ANSWER: '简答' }
let chartInstance = null

const fetchAIReport = async () => {
  reportLoading.value = true
  try {
    const res = await aiLearningReport()
    report.value = res.data?.report || null
    expandReport.value = true // 生成后自动展开
  } catch (e) {
    console.error('AI 报告生成失败:', e)
  } finally {
    reportLoading.value = false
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

onMounted(async () => {
  try {
    const res = await getStudentDashboard()
    Object.assign(data, res.data)
    await nextTick()
    if (wrongChart.value) {
      chartInstance = echarts.init(wrongChart.value)
      const dist = data.wrongTypeDistribution || {}
      chartInstance.setOption({ tooltip: { trigger: 'item' }, series: [{ type: 'pie', radius: ['40%','70%'], data: Object.entries(dist).map(([k,v]) => ({ name: typeNames[k]||k, value: v })) }] })
    }
  } catch (e) { console.error(e) }
})

onBeforeUnmount(() => {
  if (chartInstance) { try { chartInstance.dispose() } catch {} }
})
</script>

<style scoped>
.dashboard { padding: 24px; max-width: 1200px; }
.page-title { font-size: 20px; font-weight: 600; margin-bottom: 24px; color: #1e293b; }
.stat-cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 24px; }
.stat-card { background: white; border-radius: 12px; padding: 20px; display: flex; align-items: center; gap: 16px; box-shadow: 0 1px 3px rgba(0,0,0,.06); }
.stat-icon { width: 56px; height: 56px; border-radius: 12px; display: flex; align-items: center; justify-content: center; }
.stat-icon.blue { background: #eff6ff; color: #3b82f6; }
.stat-icon.green { background: #f0fdf4; color: #22c55e; }
.stat-icon.yellow { background: #fef3c7; color: #f59e0b; }
.stat-icon.red { background: #fef2f2; color: #ef4444; }
.stat-value { font-size: 28px; font-weight: 700; color: #1e293b; }
.stat-label { font-size: 13px; color: #94a3b8; margin-top: 4px; }
.charts-row { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin-bottom: 24px; }
.chart-card { background: white; border-radius: 12px; padding: 20px; box-shadow: 0 1px 3px rgba(0,0,0,.06); }
.chart-card h3 { font-size: 15px; font-weight: 600; color: #334155; margin: 0 0 16px 0; }

/* AI 学情报告 */
.ai-report-card {
  background: white;
  border-radius: 12px;
  padding: 24px;
  box-shadow: 0 1px 3px rgba(0,0,0,.06);
  border: 1px solid var(--gray-100);
  margin-top: 8px;
}
.ai-report-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}
.ai-report-title {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 16px;
  font-weight: 600;
  color: #7c3aed;
}
.ai-report-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 加载动画 */
.ai-report-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 48px 24px;
  gap: 16px;
}
.loading-animation {
  position: relative;
  width: 64px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #7c3aed;
}
.pulse-ring {
  position: absolute;
  width: 100%;
  height: 100%;
  border-radius: 50%;
  border: 2px solid #7c3aed;
  animation: pulse 2s infinite;
}
@keyframes pulse {
  0% { transform: scale(0.8); opacity: 1; }
  100% { transform: scale(1.4); opacity: 0; }
}
.loading-info {
  text-align: center;
}
.loading-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--gray-700);
  margin: 0 0 4px 0;
}
.loading-detail {
  font-size: 13px;
  color: var(--gray-400);
  margin: 0;
}

/* 报告预览 */
.report-summary-bar {
  padding: 14px 18px;
  background: linear-gradient(135deg, #f0f9ff, #faf5ff);
  border-radius: 8px;
  border-left: 3px solid #7c3aed;
}
.report-summary-bar p {
  font-size: 14px;
  color: var(--gray-600);
  line-height: 1.7;
  margin: 0;
}

/* 报告全文 */
.report-full {
  padding: 16px 0;
  max-height: 600px;
  overflow-y: auto;
}

/* 空状态 */
.ai-report-empty {
  text-align: center;
  padding: 40px 24px;
}
.empty-icon {
  color: var(--gray-300);
  margin-bottom: 12px;
}
.ai-report-empty p {
  font-size: 14px;
  color: var(--gray-400);
  margin: 0 0 4px 0;
}
.empty-hint {
  font-size: 12px !important;
  color: var(--gray-300) !important;
  margin-top: 8px !important;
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

@media (max-width: 768px) {
  .stat-cards { grid-template-columns: repeat(2, 1fr); }
  .charts-row { grid-template-columns: 1fr; }
}
</style>
