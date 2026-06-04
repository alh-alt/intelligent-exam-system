<template>
  <div class="wrong-questions">
    <div class="page-header">
      <div>
        <h1 class="page-title">错题本</h1>
        <p class="page-subtitle">共 {{ total }} 道错题</p>
      </div>
      <el-button type="primary" @click="practiceAll" v-if="questions.length > 0">
        <el-icon><Refresh /></el-icon>
        重新练习
      </el-button>
    </div>

    <!-- 筛选栏 -->
    <div class="search-bar">
      <el-select v-model="filterType" placeholder="题型" clearable @change="fetchWrongQuestions">
        <el-option label="单选题" value="SINGLE" />
        <el-option label="多选题" value="MULTIPLE" />
        <el-option label="判断题" value="JUDGE" />
        <el-option label="填空题" value="FILL" />
        <el-option label="简答题" value="SHORT_ANSWER" />
      </el-select>
      <el-select v-model="filterDifficulty" placeholder="难度" clearable @change="fetchWrongQuestions">
        <el-option label="简单" value="EASY" />
        <el-option label="中等" value="MEDIUM" />
        <el-option label="困难" value="HARD" />
      </el-select>
    </div>

    <!-- 错题列表 -->
    <div v-if="questions.length > 0" class="question-list">
      <div v-for="item in questions" :key="item.id" class="question-card">
        <div class="question-header">
          <div class="question-meta">
            <el-tag size="small" :type="typeTag[item.type]">{{ typeMap[item.type] }}</el-tag>
            <el-tag size="small" :type="difficultyTag[item.difficulty]">{{ difficultyMap[item.difficulty] }}</el-tag>
            <span class="wrong-count">错误 {{ item.wrongCount }} 次</span>
          </div>
          <div class="question-actions">
            <el-button
              type="primary"
              link
              :loading="aiLoading === item.id"
              @click="analyzeWrong(item)"
            >
              <el-icon><MagicStick /></el-icon>
              AI 解析
            </el-button>
            <el-button type="danger" link @click="handleDelete(item.id)">
              <el-icon><Delete /></el-icon>
            </el-button>
          </div>
        </div>

        <div class="question-content">
          <p>{{ item.content }}</p>
        </div>

        <!-- 选择题选项 -->
        <div v-if="item.type === 'SINGLE' || item.type === 'MULTIPLE'" class="options-list">
          <div v-for="(option, index) in item.options" :key="index" class="option-item">
            <span class="option-label">{{ String.fromCharCode(65 + index) }}</span>
            <span class="option-text">{{ option }}</span>
          </div>
        </div>

        <div class="answer-section">
          <div class="correct-answer">
            <span class="label">正确答案：</span>
            <span class="value">{{ item.answer }}</span>
          </div>
          <div v-if="item.analysis" class="analysis">
            <span class="label">解析：</span>
            <span class="value">{{ item.analysis }}</span>
          </div>
        </div>

        <!-- AI 深度解析面板 -->
        <div v-if="item.aiResult" class="ai-analysis-panel">
          <div class="ai-analysis-header">
            <el-icon :size="18"><MagicStick /></el-icon>
            <span>AI 深度解析</span>
            <span class="ai-badge">AI</span>
          </div>
          <div class="ai-analysis-content markdown-body" v-html="renderAIAnalysis(item.aiResult)"></div>
        </div>

        <div class="question-footer">
          <span class="last-wrong-time">最后错误：{{ formatDate(item.lastWrongTime) }}</span>
        </div>
      </div>
    </div>

    <!-- 空状态 -->
    <div v-else class="empty-state">
      <el-icon :size="64"><Notebook /></el-icon>
      <h3>暂无错题</h3>
      <p>太棒了！没有错题记录</p>
    </div>

    <!-- 分页 -->
    <el-pagination
      v-if="total > 0"
      v-model:current-page="currentPage"
      v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50]"
      :total="total"
      layout="total, sizes, prev, pager, next"
      @size-change="fetchWrongQuestions"
      @current-change="fetchWrongQuestions"
    />

    <!-- 练习对话框 -->
    <el-dialog v-model="practiceVisible" title="错题练习" width="800px" :close-on-click-modal="false">
      <div v-if="practiceQuestion" class="practice-content">
        <div class="practice-header">
          <span class="practice-index">第 {{ practiceIndex + 1 }} / {{ practiceList.length }} 题</span>
          <el-tag size="small">{{ typeMap[practiceQuestion.type] }}</el-tag>
        </div>

        <div class="practice-question">
          <p>{{ practiceQuestion.content }}</p>
        </div>

        <div v-if="practiceQuestion.type === 'SINGLE' || practiceQuestion.type === 'MULTIPLE'" class="options-list">
          <div
            v-for="(option, index) in practiceQuestion.options"
            :key="index"
            class="option-item"
            :class="{ selected: practiceAnswer?.includes(String.fromCharCode(65 + index)) }"
            @click="selectPracticeOption(index)"
          >
            <span class="option-label">{{ String.fromCharCode(65 + index) }}</span>
            <span class="option-text">{{ option }}</span>
          </div>
        </div>

        <div v-else-if="practiceQuestion.type === 'JUDGE'" class="judge-options">
          <el-radio-group v-model="practiceAnswer" size="large">
            <el-radio-button label="正确">正确</el-radio-button>
            <el-radio-button label="错误">错误</el-radio-button>
          </el-radio-group>
        </div>

        <div v-else class="text-input">
          <el-input v-model="practiceAnswer" placeholder="请输入答案" size="large" />
        </div>

        <div v-if="showAnswer" class="answer-reveal">
          <el-alert
            :title="isCorrect ? '回答正确！' : '回答错误'"
            :type="isCorrect ? 'success' : 'error'"
            show-icon
          />
          <div class="correct-answer">
            <span class="label">正确答案：</span>
            <span class="value">{{ practiceQuestion.answer }}</span>
          </div>
          <div v-if="practiceQuestion.analysis" class="analysis">
            <span class="label">解析：</span>
            <span class="value">{{ practiceQuestion.analysis }}</span>
          </div>
        </div>
      </div>

      <template #footer>
        <el-button v-if="!showAnswer" @click="checkPracticeAnswer">确认答案</el-button>
        <el-button v-if="practiceIndex < practiceList.length - 1" type="primary" @click="nextPracticeQuestion">
          下一题
        </el-button>
        <el-button v-else type="success" @click="finishPractice">完成练习</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { marked } from 'marked'
import request from '@/utils/request'

marked.setOptions({ breaks: true, gfm: true })

const questions = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const aiLoading = ref(null)

const filterType = ref('')
const filterDifficulty = ref('')

const practiceVisible = ref(false)
const practiceList = ref([])
const practiceIndex = ref(0)
const practiceAnswer = ref('')
const showAnswer = ref(false)
const isCorrect = ref(false)

const practiceQuestion = ref(null)

const typeMap = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  JUDGE: '判断题',
  FILL: '填空题',
  SHORT_ANSWER: '简答题',
}

const typeTag = {
  SINGLE: 'primary',
  MULTIPLE: 'success',
  JUDGE: 'warning',
  FILL: 'info',
  SHORT_ANSWER: 'danger',
}

const difficultyMap = {
  EASY: '简单',
  MEDIUM: '中等',
  HARD: '困难',
}

const difficultyTag = {
  EASY: 'success',
  MEDIUM: 'warning',
  HARD: 'danger',
}

const fetchWrongQuestions = async () => {
  try {
    const res = await request.get('/wrong-questions', {
      params: {
        page: currentPage.value,
        size: pageSize.value,
        filterType: filterType.value || undefined,
        filterDifficulty: filterDifficulty.value || undefined,
      },
    })
    questions.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (error) {
    console.error('获取错题列表失败:', error)
  }
}

// AI 深度解析错题
const analyzeWrong = async (item) => {
  aiLoading.value = item.id
  try {
    const res = await request.post('/ai/analyze-wrong', {
      wrongQuestionId: item.id,
    })
    item.aiResult = res.data
  } catch (error) {
    console.error('AI 解析失败:', error)
    ElMessage.error('AI 解析失败，请稍后重试')
  } finally {
    aiLoading.value = null
  }
}

// 渲染 AI 分析（支持 markdown）
const renderAIAnalysis = (aiResult) => {
  // 新格式：直接返回 analysis 字段（markdown 内容）
  if (aiResult.analysis) {
    try {
      return marked(aiResult.analysis)
    } catch (e) {
      return aiResult.analysis.replace(/\n/g, '<br>')
    }
  }
  // 兼容旧格式
  if (aiResult.errorAnalysis || aiResult.knowledgePoint) {
    let html = ''
    if (aiResult.errorAnalysis) html += `<p><strong>🔍 错因分析</strong></p><p>${aiResult.errorAnalysis}</p>`
    if (aiResult.knowledgePoint) html += `<p><strong>📚 考查知识点</strong></p><p class="ai-knowledge">${aiResult.knowledgePoint}</p>`
    if (aiResult.studyTip) html += `<p><strong>💡 学习建议</strong></p><p>${aiResult.studyTip}</p>`
    if (aiResult.similarQuestion) html += `<p><strong>🔄 举一反三</strong></p><p class="ai-similar">${aiResult.similarQuestion}</p>`
    return html
  }
  return '<p>暂无分析结果</p>'
}

const formatDate = (date) => {
  if (!date) return '-'
  return new Date(date).toLocaleString('zh-CN')
}

const handleDelete = (id) => {
  ElMessageBox.confirm('确定要删除这道错题吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      await request.delete(`/wrong-questions/${id}`)
      ElMessage.success('删除成功')
      fetchWrongQuestions()
    } catch (error) {
      console.error('删除失败:', error)
    }
  })
}

const practiceAll = () => {
  practiceList.value = [...questions.value]
  practiceIndex.value = 0
  practiceAnswer.value = ''
  showAnswer.value = false
  practiceQuestion.value = practiceList.value[0]
  practiceVisible.value = true
}

const selectPracticeOption = (index) => {
  const letter = String.fromCharCode(65 + index)
  if (practiceQuestion.value.type === 'MULTIPLE') {
    let current = practiceAnswer.value || ''
    if (current.includes(letter)) {
      current = current.replace(letter, '')
    } else {
      current += letter
    }
    practiceAnswer.value = current.split('').sort().join('')
  } else {
    practiceAnswer.value = letter
  }
}

const checkPracticeAnswer = () => {
  if (!practiceAnswer.value) {
    ElMessage.warning('请先作答')
    return
  }
  showAnswer.value = true
  const correctAnswer = practiceQuestion.value.answer
  isCorrect.value = practiceAnswer.value.toUpperCase() === correctAnswer.toUpperCase()
}

const nextPracticeQuestion = () => {
  practiceIndex.value++
  practiceQuestion.value = practiceList.value[practiceIndex.value]
  practiceAnswer.value = ''
  showAnswer.value = false
}

const finishPractice = () => {
  practiceVisible.value = false
  ElMessage.success('练习完成！')
}

onMounted(() => {
  fetchWrongQuestions()
})
</script>

<style scoped>
.wrong-questions {
  max-width: 900px;
}

.search-bar {
  display: flex;
  gap: 12px;
  margin-bottom: 24px;
}

.question-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.question-card {
  background: white;
  border-radius: 12px;
  padding: 24px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
  border: 1px solid var(--gray-100);
}

.question-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}

.question-meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.question-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.wrong-count {
  font-size: 13px;
  color: var(--danger);
  font-weight: 500;
}

.question-content {
  font-size: 16px;
  color: var(--gray-800);
  line-height: 1.8;
  margin-bottom: 16px;
}

.options-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 16px;
}

.option-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border: 1px solid var(--gray-200);
  border-radius: 8px;
}

.option-item.selected {
  border-color: var(--student-500);
  background: rgba(6, 182, 212, 0.05);
}

.option-label {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--gray-100);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
  font-size: 13px;
  color: var(--gray-600);
}

.option-item.selected .option-label {
  background: var(--student-500);
  color: white;
}

.answer-section {
  background: var(--gray-50);
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 12px;
}

.correct-answer, .analysis {
  margin-bottom: 8px;
}
.correct-answer:last-child, .analysis:last-child {
  margin-bottom: 0;
}

.label {
  font-weight: 600;
  color: var(--gray-700);
}

.value {
  color: var(--success);
}
.analysis .value {
  color: var(--gray-600);
}

/* AI 解析面板 */
.ai-analysis-panel {
  margin-top: 12px;
  background: linear-gradient(135deg, #f0f9ff, #faf5ff);
  border: 1px solid #e0e7ff;
  border-radius: 10px;
  padding: 16px;
}

.ai-analysis-header {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  color: #7c3aed;
  font-size: 14px;
  margin-bottom: 12px;
  padding-bottom: 8px;
  border-bottom: 1px solid #e0e7ff;
}

.ai-badge {
  font-size: 10px;
  background: linear-gradient(135deg, #7c3aed, #06b6d4);
  color: white;
  padding: 1px 6px;
  border-radius: 6px;
  margin-left: auto;
}

.ai-analysis-content {
  font-size: 14px;
  color: var(--gray-600);
  line-height: 1.8;
}

.ai-analysis-content :deep(h3) {
  font-size: 15px;
  font-weight: 600;
  color: #475569;
  margin: 12px 0 6px 0;
}

.ai-analysis-content :deep(p) {
  margin: 6px 0;
}

.ai-analysis-content :deep(ul), .ai-analysis-content :deep(ol) {
  padding-left: 18px;
  margin: 6px 0;
}

.ai-analysis-content :deep(li) {
  margin: 3px 0;
}

.ai-analysis-content :deep(strong) {
  color: #334155;
}

.ai-analysis-content :deep(code) {
  background: #f1f5f9;
  padding: 1px 5px;
  border-radius: 3px;
  font-size: 13px;
  color: #e11d48;
}

.ai-analysis-content :deep(blockquote) {
  border-left: 3px solid #7c3aed;
  padding: 6px 12px;
  margin: 8px 0;
  background: rgba(124, 58, 237, 0.05);
  border-radius: 0 6px 6px 0;
}

.ai-knowledge {
  color: #7c3aed !important;
  font-weight: 600;
}

.ai-similar {
  background: white;
  padding: 8px 12px;
  border-radius: 6px;
  border: 1px dashed #e0e7ff;
}

.question-footer {
  font-size: 13px;
  color: var(--gray-400);
  margin-top: 12px;
}

.empty-state {
  text-align: center;
  padding: 80px 24px;
  color: var(--gray-400);
}
.empty-state h3 {
  font-size: 18px;
  color: var(--gray-600);
  margin: 16px 0 8px 0;
}
.empty-state p { margin: 0; }

/* 练习对话框 */
.practice-content { min-height: 300px; }
.practice-header { display: flex; align-items: center; gap: 12px; margin-bottom: 20px; }
.practice-index { font-weight: 600; color: var(--student-500); }
.practice-question { font-size: 16px; color: var(--gray-800); line-height: 1.8; margin-bottom: 20px; }
.judge-options { display: flex; gap: 16px; margin-bottom: 20px; }
.text-input { margin-bottom: 20px; }
.answer-reveal { margin-top: 20px; }
.answer-reveal .el-alert { margin-bottom: 16px; }
</style>
