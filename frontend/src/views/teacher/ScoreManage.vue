<template>
  <div class="score-manage">
    <div class="page-header">
      <div>
        <h1 class="page-title">成绩管理</h1>
        <p class="page-subtitle">查看和管理所有考试成绩</p>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-icon" style="background: var(--primary-50); color: var(--primary-500);">
          <el-icon :size="24"><Document /></el-icon>
        </div>
        <div class="stat-value">{{ stats.totalExams }}</div>
        <div class="stat-label">考试总数</div>
      </div>
      <div class="stat-card">
        <div class="stat-icon" style="background: var(--success-light); color: var(--success);">
          <el-icon :size="24"><User /></el-icon>
        </div>
        <div class="stat-value">{{ stats.totalStudents }}</div>
        <div class="stat-label">参与学生</div>
      </div>
      <div class="stat-card">
        <div class="stat-icon" style="background: var(--warning-light); color: var(--warning);">
          <el-icon :size="24"><TrendCharts /></el-icon>
        </div>
        <div class="stat-value">{{ stats.avgScore }}</div>
        <div class="stat-label">平均分</div>
      </div>
      <div class="stat-card">
        <div class="stat-icon" style="background: var(--danger-light); color: var(--danger);">
          <el-icon :size="24"><Warning /></el-icon>
        </div>
        <div class="stat-value">{{ stats.passRate }}%</div>
        <div class="stat-label">及格率</div>
      </div>
    </div>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input
        v-model="searchKeyword"
        placeholder="搜索学生姓名或试卷标题"
        clearable
        @clear="fetchScores"
        @keyup.enter="fetchScores"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>
      <el-select v-model="searchStatus" placeholder="批改状态" clearable @change="fetchScores">
        <el-option label="待批改" value="pending" />
        <el-option label="已批改" value="graded" />
      </el-select>
      <el-button @click="fetchScores">搜索</el-button>
    </div>

    <!-- 成绩列表 -->
    <div class="table-container">
      <el-table :data="scores" v-loading="loading" stripe>
        <el-table-column type="index" width="60" label="#" />
        <el-table-column prop="studentName" label="学生姓名" width="120" />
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
        <el-table-column prop="isGraded" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.isGraded ? 'success' : 'warning'" size="small">
              {{ row.isGraded ? '已批改' : '待批改' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="showDetail(row.id)">详情</el-button>
            <el-button v-if="!row.isGraded" type="warning" link @click="showGrade(row.id)">批改</el-button>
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
          <el-descriptions-item label="学生姓名">{{ scoreDetail.studentName }}</el-descriptions-item>
          <el-descriptions-item label="试卷标题">{{ scoreDetail.paperTitle }}</el-descriptions-item>
          <el-descriptions-item label="总分">{{ scoreDetail.totalScore }}分</el-descriptions-item>
          <el-descriptions-item label="得分">
            <span class="detail-score">{{ scoreDetail.score }}分</span>
          </el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ formatDate(scoreDetail.submitTime) }}</el-descriptions-item>
          <el-descriptions-item label="批改状态">
            <el-tag :type="scoreDetail.isGraded ? 'success' : 'warning'" size="small">
              {{ scoreDetail.isGraded ? '已批改' : '待批改' }}
            </el-tag>
          </el-descriptions-item>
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
          <el-table-column prop="userAnswer" label="学生答案" width="100" />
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

    <!-- 批改对话框 -->
    <el-dialog v-model="gradeVisible" :title="gradingDone ? '批改完成' : '试卷批改'" width="800px" :close-on-click-modal="!gradingDone">
      <div v-if="gradeDetail" class="grade-detail">
        <div class="grade-info">
          <span>学生: {{ gradeDetail.studentName }}</span>
          <span>试卷: {{ gradeDetail.paperTitle }}</span>
          <el-tag v-if="gradingDone" type="success" size="small">已批改</el-tag>
        </div>

        <el-table :data="gradeDetail.answerRecords" stripe size="small">
          <el-table-column type="index" width="50" label="#" />
          <el-table-column prop="content" label="题目" show-overflow-tooltip min-width="200" />
          <el-table-column prop="type" label="题型" width="80">
            <template #default="{ row }">
              <el-tag size="small">{{ typeMap[row.type] }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="userAnswer" label="学生答案" width="120" />
          <el-table-column prop="correctAnswer" label="正确答案" width="120" />
          <el-table-column label="给分" width="140">
            <template #default="{ row }">
              <el-input-number
                v-model="row.score"
                :min="0"
                :max="row.questionScore || 100"
                :step="0.5"
                size="small"
                controls-position="right"
                style="width: 120px"
                :disabled="gradingDone"
              />
              <span style="color: #999; font-size: 12px; margin-left: 4px;">/{{ row.questionScore }}</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <div style="display: flex; gap: 8px;">
          <template v-if="!gradingDone">
            <el-button type="success" @click="aiGrade" :loading="aiGradingLoading" :disabled="aiGraded">
              <el-icon><MagicStick /></el-icon>
              AI 辅助评分
            </el-button>
            <el-button @click="gradeVisible = false">取消</el-button>
            <el-button type="primary" @click="submitGrade" :loading="gradingLoading">确认批改</el-button>
          </template>
          <template v-else>
            <el-button type="primary" @click="gradeVisible = false">关闭</el-button>
          </template>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import request from '@/utils/request'
import { ElMessage } from 'element-plus'

const loading = ref(false)
const gradingLoading = ref(false)
const aiGradingLoading = ref(false)
const aiGraded = ref(false)
const gradingDone = ref(false)
const detailVisible = ref(false)
const gradeVisible = ref(false)
const scores = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const scoreDetail = ref(null)
const gradeDetail = ref(null)
const currentGradeId = ref(null)

const searchKeyword = ref('')
const searchStatus = ref('')

const stats = reactive({
  totalExams: 0,
  totalStudents: 0,
  avgScore: 0,
  passRate: 0,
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
      request.get('/scores', {
        params: {
          page: currentPage.value,
          size: pageSize.value,
          keyword: searchKeyword.value,
          status: searchStatus.value,
        },
      }),
      request.get('/scores/stats'),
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
    const res = await request.get(`/scores/${id}`)
    scoreDetail.value = res.data
    detailVisible.value = true
  } catch (error) {
    console.error('获取成绩详情失败:', error)
  }
}

const showGrade = async (id) => {
  try {
    const res = await request.get(`/scores/${id}`)
    gradeDetail.value = res.data
    currentGradeId.value = id
    aiGraded.value = false
    gradingDone.value = false
    gradeVisible.value = true
  } catch (error) {
    console.error('获取批改数据失败:', error)
  }
}

const aiGrade = async () => {
  if (!currentGradeId.value) return
  aiGradingLoading.value = true
  try {
    const res = await request.post(`/scores/${currentGradeId.value}/ai-grade`)
    const suggestions = res.data || []
    // 将 AI 建议分数填入答题记录
    if (gradeDetail.value?.answerRecords) {
      for (const item of gradeDetail.value.answerRecords) {
        const match = suggestions.find(s => s.answerRecordId === item.id)
        if (match) {
          item.score = match.suggestedScore
          item.aiReasoning = match.reasoning
          item.aiSuggestion = match.suggestion
        }
      }
    }
    aiGraded.value = true
    ElMessage.success(`AI 已为 ${suggestions.length} 道主观题生成评分建议`)
  } catch (error) {
    console.error('AI 批改失败:', error)
    ElMessage.error('AI 评分失败')
  } finally {
    aiGradingLoading.value = false
  }
}

const submitGrade = async () => {
  gradingLoading.value = true
  try {
    const grades = gradeDetail.value.answerRecords.map(ar => ({
      answerRecordId: ar.id,
      score: ar.score || 0,
    }))
    await request.post(`/scores/${currentGradeId.value}/grade`, grades)
    gradingDone.value = true
    ElMessage.success('批改完成')
    fetchScores()
  } catch (error) {
    console.error('批改失败:', error)
    ElMessage.error('批改失败')
  } finally {
    gradingLoading.value = false
  }
}

onMounted(() => {
  fetchScores()
})
</script>

<style scoped>
.score-manage {
  max-width: 1200px;
}

.search-bar {
  display: flex;
  gap: 12px;
  margin-bottom: 24px;
  flex-wrap: wrap;
}

.search-bar .el-input {
  width: 240px;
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
  color: var(--primary-500);
}

.score-detail h4 {
  font-weight: 600;
  color: var(--gray-700);
}

.grade-info {
  display: flex;
  gap: 24px;
  margin-bottom: 16px;
  font-size: 14px;
  color: var(--gray-600);
}
</style>
