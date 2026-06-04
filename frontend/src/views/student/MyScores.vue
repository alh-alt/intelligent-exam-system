<template>
  <div class="my-scores">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的成绩</h1>
        <p class="page-subtitle">查看所有考试成绩</p>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">平均分</div>
        <div class="stat-value" style="color: var(--student-500);">{{ stats.avgScore }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">最高分</div>
        <div class="stat-value" style="color: var(--success);">{{ stats.maxScore }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">及格率</div>
        <div class="stat-value" style="color: var(--warning);">{{ stats.passRate }}%</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">考试次数</div>
        <div class="stat-value" style="color: #8b5cf6;">{{ stats.totalCount }}</div>
      </div>
    </div>

    <!-- 成绩列表 -->
    <div class="table-container">
      <el-table :data="scores" v-loading="loading" stripe>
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
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="showDetail(row.id)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="[10, 20, 50]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @size-change="fetchScores"
        @current-change="fetchScores"
      />
    </div>

    <!-- 成绩详情对话框 -->
    <el-dialog v-model="detailVisible" title="成绩详情" width="700px">
      <div v-if="scoreDetail" class="score-detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="试卷标题">{{ scoreDetail.paper?.title }}</el-descriptions-item>
          <el-descriptions-item label="总分">{{ scoreDetail.paper?.totalScore }}分</el-descriptions-item>
          <el-descriptions-item label="得分">
            <span class="detail-score">{{ scoreDetail.examRecord?.score }}分</span>
          </el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ formatDate(scoreDetail.examRecord?.submitTime) }}</el-descriptions-item>
        </el-descriptions>

        <h4 style="margin: 20px 0 12px;">答题详情</h4>
        <el-table :data="scoreDetail.answerRecords" stripe size="small">
          <el-table-column type="index" width="50" label="#" />
          <el-table-column prop="content" label="题目" show-overflow-tooltip min-width="200" />
          <el-table-column prop="type" label="题型" width="80">
            <template #default="{ row }">
              <el-tag size="small">{{ typeMap[row.type] }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="userAnswer" label="你的答案" width="100" />
          <el-table-column prop="correctAnswer" label="正确答案" width="100" />
          <el-table-column prop="isCorrect" label="结果" width="80">
            <template #default="{ row }">
              <el-tag :type="row.isCorrect ? 'success' : 'danger'" size="small">
                {{ row.isCorrect ? '正确' : '错误' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="score" label="得分" width="80" />
        </el-table>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import request from '@/utils/request'

const loading = ref(false)
const detailVisible = ref(false)
const scores = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const scoreDetail = ref(null)

const stats = reactive({
  avgScore: 0,
  maxScore: 0,
  passRate: 0,
  totalCount: 0,
})

const typeMap = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  JUDGE: '判断题',
  FILL: '填空题',
  SHORT_ANSWER: '简答题',
}

const fetchScores = async () => {
  loading.value = true
  try {
    const [scoresRes, statsRes] = await Promise.all([
      request.get('/student/scores', {
        params: {
          page: currentPage.value,
          size: pageSize.value,
        },
      }),
      request.get('/student/scores/stats'),
    ])
    scores.value = scoresRes.data?.records || []
    total.value = scoresRes.data?.total || 0

    if (statsRes.data) {
      Object.assign(stats, statsRes.data)
    }
  } catch (error) {
    console.error('获取成绩列表失败:', error)
  } finally {
    loading.value = false
  }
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

const showDetail = async (id) => {
  try {
    const res = await request.get(`/student/scores/${id}`)
    scoreDetail.value = res.data
    detailVisible.value = true
  } catch (error) {
    console.error('获取成绩详情失败:', error)
  }
}

onMounted(() => {
  fetchScores()
})
</script>

<style scoped>
.my-scores {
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
  text-align: center;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
  border: 1px solid var(--gray-100);
}

.stat-label {
  font-size: 14px;
  color: var(--gray-500);
  margin-bottom: 8px;
}

.stat-value {
  font-size: 28px;
  font-weight: 700;
}

.score-value {
  font-weight: 600;
  color: var(--gray-800);
}

.total-score {
  color: var(--gray-400);
  font-size: 13px;
}

.detail-score {
  font-size: 18px;
  font-weight: 700;
  color: var(--student-500);
}

.score-detail h4 {
  font-weight: 600;
  color: var(--gray-700);
}

@media (max-width: 1024px) {
  .stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 640px) {
  .stat-grid {
    grid-template-columns: 1fr;
  }
}
</style>
