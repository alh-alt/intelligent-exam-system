<template>
  <div class="exam-page">
    <!-- 考试头部 -->
    <div class="exam-header">
      <div class="header-left">
        <h1 class="exam-title">{{ paper?.title || '加载中...' }}</h1>
      </div>
      <div class="header-center">
        <div class="timer" :class="{ warning: remainingMinutes < 5 }">
          <el-icon><Timer /></el-icon>
          <span>{{ formatTime(remainingSeconds) }}</span>
        </div>
      </div>
      <div class="header-right">
        <el-button type="danger" @click="handleSubmitExam">交卷</el-button>
      </div>
    </div>

    <!-- 考试内容 -->
    <div class="exam-content" v-if="questions.length > 0">
      <!-- 左侧答题卡 -->
      <div class="answer-card">
        <h3 class="card-title">答题卡</h3>
        <div class="card-grid">
          <div
            v-for="(q, index) in questions"
            :key="q.id"
            class="card-item"
            :class="{
              active: currentIndex === index,
              answered: answers[q.id]
            }"
            @click="currentIndex = index"
          >
            {{ index + 1 }}
          </div>
        </div>
        <div class="card-legend">
          <span class="legend-item">
            <span class="legend-dot current"></span> 当前
          </span>
          <span class="legend-item">
            <span class="legend-dot answered"></span> 已答
          </span>
          <span class="legend-item">
            <span class="legend-dot unanswered"></span> 未答
          </span>
        </div>
      </div>

      <!-- 右侧题目 -->
      <div class="question-area">
        <div class="question-card">
          <div class="question-header">
            <span class="question-index">第 {{ currentIndex + 1 }} 题</span>
            <span class="question-type">{{ typeMap[currentQuestion?.type] }}</span>
            <span class="question-score">{{ currentQuestion?.score }}分</span>
          </div>

          <div class="question-content">
            <p>{{ currentQuestion?.content }}</p>
          </div>

          <!-- 选择题选项 -->
          <div v-if="currentQuestion?.type === 'SINGLE' || currentQuestion?.type === 'MULTIPLE'" class="options-list">
            <div
              v-for="(option, index) in currentQuestion?.options"
              :key="index"
              class="option-item"
              :class="{ selected: isOptionSelected(index) }"
              @click="selectOption(index)"
            >
              <span class="option-label">{{ String.fromCharCode(65 + index) }}</span>
              <span class="option-text">{{ option }}</span>
            </div>
          </div>

          <!-- 判断题 -->
          <div v-else-if="currentQuestion?.type === 'JUDGE'" class="judge-options">
            <el-radio-group v-model="answers[currentQuestion.id]" size="large">
              <el-radio-button label="正确">正确</el-radio-button>
              <el-radio-button label="错误">错误</el-radio-button>
            </el-radio-group>
          </div>

          <!-- 填空题 -->
          <div v-else-if="currentQuestion?.type === 'FILL'" class="fill-input">
            <el-input
              v-model="answers[currentQuestion.id]"
              placeholder="请输入答案"
              size="large"
            />
          </div>

          <!-- 简答题 -->
          <div v-else-if="currentQuestion?.type === 'SHORT_ANSWER'" class="short-answer">
            <el-input
              v-model="answers[currentQuestion.id]"
              type="textarea"
              :rows="6"
              placeholder="请输入答案"
            />
          </div>
        </div>

        <!-- 导航按钮 -->
        <div class="nav-buttons">
          <el-button
            :disabled="currentIndex === 0"
            @click="currentIndex--"
          >
            <el-icon><ArrowLeft /></el-icon> 上一题
          </el-button>
          <el-button
            v-if="currentIndex < questions.length - 1"
            type="primary"
            @click="currentIndex++"
          >
            下一题 <el-icon><ArrowRight /></el-icon>
          </el-button>
          <el-button
            v-else
            type="success"
            @click="handleSubmitExam"
          >
            交卷
          </el-button>
        </div>
      </div>
    </div>

    <!-- 加载状态 -->
    <div v-else class="loading-state">
      <el-icon class="is-loading" :size="48"><Loading /></el-icon>
      <p>加载中...</p>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import Cookies from 'js-cookie'

const route = useRoute()
const router = useRouter()

const examRecordId = route.params.id
const paper = ref(null)
const questions = ref([])
const answers = ref({})
const currentIndex = ref(0)

const remainingSeconds = ref(0)
let timer = null
let stompClient = null
// 服务端权威时间偏移（服务端时间 - 本地时间）
let serverTimeOffset = 0

// 是否已交卷（防止卸载时重复保存）
const isSubmitted = ref(false)

const typeMap = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  JUDGE: '判断题',
  FILL: '填空题',
  SHORT_ANSWER: '简答题',
}

const currentQuestion = computed(() => questions.value[currentIndex.value])

const remainingMinutes = computed(() => Math.floor(remainingSeconds.value / 60))

// 获取考试信息
const fetchExamData = async () => {
  try {
    const res = await request.get(`/exams/${examRecordId}`)
    const { paper: p, questions: q } = res.data

    paper.value = p
    questions.value = q || []

    // 初始化答案
    questions.value.forEach(q => {
      answers.value[q.id] = ''
    })

    // 初始倒计时（WebSocket 连接后会由服务端权威时间覆盖）
    if (p?.duration) {
      remainingSeconds.value = p.duration * 60
      startLocalTimer()
    }
  } catch (error) {
    console.error('获取考试数据失败:', error)
    ElMessage.error('获取考试数据失败')
  }
}

// 本地倒计时（兜底，WebSocket 断线时使用）
const startLocalTimer = () => {
  clearInterval(timer)
  timer = setInterval(() => {
    if (remainingSeconds.value > 0) {
      remainingSeconds.value--
    } else {
      clearInterval(timer)
      ElMessage.warning('考试时间到，自动交卷')
      handleSubmitExam()
    }
  }, 1000)
}

// ===== WebSocket 连接：服务端权威倒计时（防作弊）=====
const connectWebSocket = () => {
  const token = Cookies.get('token')
  if (!token) return

  try {
    // 使用 SockJS + STOMP
    const socket = new SockJS('/ws')
    stompClient = Stomp.over(socket)
    stompClient.debug = null // 关闭调试日志

    stompClient.connect(
      { Authorization: `Bearer ${token}` },
      () => {
        // 订阅该学生的考试频道
        stompClient.subscribe(`/topic/exam/${getStudentId()}`, (message) => {
          try {
            const payload = JSON.parse(message.body)

            if (payload.type === 'COUNTDOWN' && payload.examRecordId === Number(examRecordId)) {
              // 使用服务端权威倒计时（同时校准时间偏移）
              serverTimeOffset = payload.serverTime - Date.now()
              remainingSeconds.value = Math.max(0, payload.remainingSeconds)
            }

            if (payload.type === 'TIME_WARNING') {
              ElMessage.warning(payload.message)
            }

            if (payload.type === 'AUTO_SUBMIT') {
              isSubmitted.value = true
              ElMessage.warning('考试时间到，系统已自动交卷')
              router.push('/student/scores')
            }
          } catch (e) {
            console.error('WebSocket 消息解析失败:', e)
          }
        })
      },
      () => {
        // 连接失败，降级为纯本地倒计时
        console.warn('WebSocket 连接失败，使用本地倒计时')
      }
    )
  } catch (e) {
    console.warn('WebSocket 初始化失败，使用本地倒计时', e)
  }
}

const getStudentId = () => {
  // 从 JWT token 中解析（或使用 store）
  try {
    const token = Cookies.get('token')
    if (token) {
      // base64url → base64 兼容转换
      const base64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
      const payload = JSON.parse(atob(base64))
      return payload.userId
    }
  } catch {}
  return 'unknown'
}

const disconnectWebSocket = () => {
  if (stompClient) {
    try { stompClient.disconnect() } catch {}
    stompClient = null
  }
}

// 格式化时间
const formatTime = (seconds) => {
  const mins = Math.floor(seconds / 60)
  const secs = seconds % 60
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`
}

// 选择选项
const selectOption = (index) => {
  const letter = String.fromCharCode(65 + index)
  const questionId = currentQuestion.value.id

  if (currentQuestion.value.type === 'MULTIPLE') {
    // 多选题
    let current = answers.value[questionId] || ''
    if (current.includes(letter)) {
      current = current.replace(letter, '')
    } else {
      current += letter
    }
    answers.value[questionId] = current.split('').sort().join('')
  } else {
    // 单选题
    answers.value[questionId] = letter
  }
}

// 判断选项是否选中
const isOptionSelected = (index) => {
  const letter = String.fromCharCode(65 + index)
  return answers.value[currentQuestion.value.id]?.includes(letter)
}

// 保存答案
const saveAnswers = async () => {
  if (isSubmitted.value) return
  try {
    const answerList = Object.entries(answers.value)
      .filter(([_, value]) => value)
      .map(([questionId, answer]) => ({
        questionId: String(questionId),
        answer,
      }))

    if (answerList.length > 0) {
      await request.post(`/exams/${examRecordId}/answers`, answerList)
    }
  } catch (error) {
    console.error('保存答案失败:', error)
  }
}

// 提交考试
const handleSubmitExam = async () => {
  if (isSubmitted.value) return
  await saveAnswers()

  ElMessageBox.confirm('确定要交卷吗？', '提示', {
    confirmButtonText: '确定交卷',
    cancelButtonText: '继续答题',
    type: 'warning',
  }).then(async () => {
    try {
      await request.post(`/exams/${examRecordId}/submit`)
      isSubmitted.value = true
      ElMessage.success('交卷成功')
      router.push('/student/scores')
    } catch (error) {
      console.error('交卷失败:', error)
    }
  })
}

// 自动保存
let autoSaveTimer = null

// ===== 防作弊：Tab 切换检测 =====
const cheatWarnings = ref(0)
const maxCheatWarnings = 3

const handleVisibilityChange = () => {
  if (document.hidden && remainingSeconds.value > 0) {
    cheatWarnings.value++
    saveAnswers()
    if (cheatWarnings.value >= maxCheatWarnings) {
      ElMessage.error(`已检测到 ${cheatWarnings.value} 次切屏，系统将自动交卷！`)
      setTimeout(() => handleSubmitExam(), 2000)
    } else {
      ElMessage.warning(`警告 (${cheatWarnings.value}/${maxCheatWarnings})：请勿切换窗口！系统已记录`)
    }
  }
}

onMounted(() => {
  fetchExamData()
  connectWebSocket()
  autoSaveTimer = setInterval(saveAnswers, 30000)
  // 防作弊监听
  document.addEventListener('visibilitychange', handleVisibilityChange)
})

onBeforeUnmount(() => {
  clearInterval(timer)
  clearInterval(autoSaveTimer)
  disconnectWebSocket()
  document.removeEventListener('visibilitychange', handleVisibilityChange)
  saveAnswers()
})
</script>

<style scoped>
.exam-page {
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--gray-50);
}

.exam-header {
  height: 64px;
  background: white;
  border-bottom: 1px solid var(--gray-100);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  flex-shrink: 0;
}

.exam-title {
  font-size: 18px;
  font-weight: 600;
  color: var(--gray-800);
  margin: 0;
}

.timer {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 20px;
  font-weight: 600;
  color: var(--gray-700);
  padding: 8px 16px;
  background: var(--gray-50);
  border-radius: 8px;
}

.timer.warning {
  color: var(--danger);
  background: var(--danger-light);
}

.exam-content {
  flex: 1;
  display: flex;
  padding: 24px;
  gap: 24px;
  overflow: hidden;
}

.answer-card {
  width: 200px;
  background: white;
  border-radius: 12px;
  padding: 20px;
  flex-shrink: 0;
}

.card-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--gray-800);
  margin: 0 0 16px 0;
}

.card-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8px;
  margin-bottom: 16px;
}

.card-item {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  background: var(--gray-100);
  color: var(--gray-600);
  transition: all 0.15s ease;
}

.card-item:hover {
  background: var(--gray-200);
}

.card-item.active {
  background: var(--student-500);
  color: white;
}

.card-item.answered {
  background: rgba(16, 185, 129, 0.1);
  color: var(--success);
}

.card-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--gray-500);
}

.legend-dot {
  width: 8px;
  height: 8px;
  border-radius: 2px;
}

.legend-dot.current {
  background: var(--student-500);
}

.legend-dot.answered {
  background: var(--success);
}

.legend-dot.unanswered {
  background: var(--gray-200);
}

.question-area {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.question-card {
  flex: 1;
  background: white;
  border-radius: 12px;
  padding: 32px;
  overflow-y: auto;
}

.question-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 24px;
}

.question-index {
  font-size: 14px;
  font-weight: 600;
  color: var(--student-500);
}

.question-type {
  font-size: 12px;
  padding: 4px 8px;
  background: rgba(6, 182, 212, 0.1);
  color: var(--student-500);
  border-radius: 4px;
}

.question-score {
  font-size: 12px;
  color: var(--gray-500);
}

.question-content {
  font-size: 16px;
  color: var(--gray-800);
  line-height: 1.8;
  margin-bottom: 24px;
}

.options-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.option-item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  border: 2px solid var(--gray-200);
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.option-item:hover {
  border-color: var(--student-500);
  background: rgba(6, 182, 212, 0.02);
}

.option-item.selected {
  border-color: var(--student-500);
  background: rgba(6, 182, 212, 0.05);
}

.option-label {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--gray-100);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
  font-size: 14px;
  color: var(--gray-600);
  flex-shrink: 0;
}

.option-item.selected .option-label {
  background: var(--student-500);
  color: white;
}

.option-text {
  font-size: 15px;
  color: var(--gray-700);
  line-height: 1.6;
}

.judge-options {
  display: flex;
  gap: 16px;
}

.fill-input, .short-answer {
  max-width: 500px;
}

.nav-buttons {
  display: flex;
  justify-content: space-between;
  padding: 16px 0;
}

.loading-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--gray-400);
}

.loading-state p {
  margin: 16px 0 0 0;
}
</style>
