<template>
  <div class="dashboard">
    <h2 class="page-title">工作概览</h2>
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
      <div class="chart-card"><h3>题型分布</h3><div ref="typeChart" style="height:300px"></div></div>
      <div class="chart-card"><h3>难度分布</h3><div ref="diffChart" style="height:300px"></div></div>
    </div>
    <div class="charts-row">
      <div class="chart-card"><h3>分数分布</h3><div ref="scoreChart" style="height:300px"></div></div>
      <div class="chart-card"><h3>最近提交</h3>
        <el-table :data="data.recentExams || []" size="small" max-height="300">
          <el-table-column prop="studentName" label="学生" width="80" />
          <el-table-column prop="paperTitle" label="试卷" />
          <el-table-column prop="score" label="得分" width="70" />
          <el-table-column prop="submitTime" label="时间" width="160" />
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount, nextTick, computed } from 'vue'
import { Document, Tickets, Reading, User } from '@element-plus/icons-vue'
import { getTeacherDashboard } from '@/api/dashboard'
import * as echarts from 'echarts'

const data = reactive({
  totalQuestions: 0, totalPapers: 0, totalCourses: 0, totalStudents: 0,
  questionTypeStats: [], questionDifficultyStats: [], scoreDistribution: {}, recentExams: []
})
const typeChart = ref(null), diffChart = ref(null), scoreChart = ref(null)

const cards = computed(() => [
  { icon: Document, color: 'blue', value: data.totalQuestions, label: '题库总数' },
  { icon: Tickets, color: 'green', value: data.totalPapers, label: '我的试卷' },
  { icon: Reading, color: 'yellow', value: data.totalCourses, label: '我的课程' },
  { icon: User, color: 'pink', value: data.totalStudents, label: '学生总数' },
])

const typeNames = { SINGLE: '单选', MULTIPLE: '多选', JUDGE: '判断', FILL: '填空', SHORT_ANSWER: '简答' }
const diffNames = { EASY: '简单', MEDIUM: '中等', HARD: '困难' }

onMounted(async () => {
  try {
    const res = await getTeacherDashboard()
    Object.assign(data, res.data)
    await nextTick()
    renderCharts()
  } catch (e) { console.error(e) }
})

let chartInstances = []

function renderCharts() {
  disposeCharts()
  if (typeChart.value) {
    const c = echarts.init(typeChart.value)
    c.setOption({ tooltip: { trigger: 'item' }, series: [{ type: 'pie', radius: ['40%','70%'], data: (data.questionTypeStats||[]).map(i => ({ name: typeNames[i.type]||i.type, value: i.count })) }] })
    chartInstances.push(c)
  }
  if (diffChart.value) {
    const c = echarts.init(diffChart.value)
    c.setOption({ tooltip: { trigger: 'item' }, color: ['#67c23a','#e6a23c','#f56c6c'], series: [{ type: 'pie', radius: ['40%','70%'], data: (data.questionDifficultyStats||[]).map(i => ({ name: diffNames[i.difficulty]||i.difficulty, value: i.count })) }] })
    chartInstances.push(c)
  }
  if (scoreChart.value) {
    const c = echarts.init(scoreChart.value)
    const dist = data.scoreDistribution || {}
    c.setOption({ tooltip: { trigger: 'axis' }, xAxis: { type: 'category', data: Object.keys(dist) }, yAxis: { type: 'value' }, series: [{ type: 'bar', data: Object.values(dist), itemStyle: { color: '#3b82f6' } }] })
    chartInstances.push(c)
  }
}

function disposeCharts() {
  chartInstances.forEach(c => { try { c.dispose() } catch {} })
  chartInstances = []
}

onBeforeUnmount(() => {
  disposeCharts()
})
</script>

<style scoped>
.dashboard { padding: 24px; }
.page-title { font-size: 20px; font-weight: 600; margin-bottom: 24px; color: #1e293b; }
.stat-cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 24px; }
.stat-card { background: white; border-radius: 12px; padding: 20px; display: flex; align-items: center; gap: 16px; box-shadow: 0 1px 3px rgba(0,0,0,.06); }
.stat-icon { width: 56px; height: 56px; border-radius: 12px; display: flex; align-items: center; justify-content: center; }
.stat-icon.blue { background: #eff6ff; color: #3b82f6; }
.stat-icon.green { background: #f0fdf4; color: #22c55e; }
.stat-icon.yellow { background: #fef3c7; color: #f59e0b; }
.stat-icon.pink { background: #fce7f3; color: #ec4899; }
.stat-value { font-size: 28px; font-weight: 700; color: #1e293b; }
.stat-label { font-size: 13px; color: #94a3b8; margin-top: 4px; }
.charts-row { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin-bottom: 16px; }
.chart-card { background: white; border-radius: 12px; padding: 20px; box-shadow: 0 1px 3px rgba(0,0,0,.06); }
.chart-card h3 { font-size: 15px; font-weight: 600; color: #334155; margin: 0 0 16px 0; }
</style>
