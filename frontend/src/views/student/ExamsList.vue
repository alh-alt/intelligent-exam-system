<template>
  <div class="exams-list">
    <div class="page-header">
      <div>
        <h1 class="page-title">在线考试</h1>
        <p class="page-subtitle">浏览并参加已发布的考试</p>
      </div>
      <el-button @click="fetchExams" :loading="loading">
        <el-icon><Refresh /></el-icon>
        刷新列表
      </el-button>
    </div>

    <!-- 实时通知提示 -->
    <transition name="fade">
      <div v-if="newExamAlert" class="new-exam-alert">
        <el-icon><Bell /></el-icon>
        <span>有新的考试发布：<strong>{{ newExamAlert.title }}</strong></span>
        <el-button type="primary" size="small" @click="fetchExams(); newExamAlert = null">
          刷新查看
        </el-button>
      </div>
    </transition>

    <!-- 考试列表 -->
    <div class="table-container" v-loading="loading">
      <el-empty v-if="!loading && exams.length === 0" description="暂无可用考试" />

      <div v-else class="exam-cards">
        <div v-for="exam in exams" :key="exam.id" class="exam-card">
          <div class="exam-card-header">
            <div class="exam-icon">
              <el-icon :size="24"><Tickets /></el-icon>
            </div>
            <div class="exam-info">
              <h3 class="exam-title">{{ exam.title }}</h3>
              <div class="exam-meta">
                <span class="meta-item">
                  <el-icon><Clock /></el-icon>
                  {{ exam.duration }} 分钟
                </span>
                <span class="meta-item">
                  <el-icon><Star /></el-icon>
                  {{ exam.totalScore }} 分
                </span>
              </div>
            </div>
          </div>
          <div class="exam-card-footer">
            <el-button type="primary" @click="handleStartExam(exam.id)">
              <el-icon><VideoPlay /></el-icon>
              开始考试
            </el-button>
          </div>
        </div>
      </div>

      <!-- 分页 -->
      <el-pagination
        v-if="total > pageSize"
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="[10, 20, 50]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @size-change="fetchExams"
        @current-change="fetchExams"
      />
    </div>

    <!-- 开始考试对话框 -->
    <el-dialog v-model="startDialogVisible" title="开始考试" width="400px">
      <div class="start-dialog-content">
        <p>确定要开始这场考试吗？</p>
        <ul>
          <li>考试开始后将开始计时</li>
          <li>请确保网络环境稳定</li>
          <li>请勿切换窗口，否则视为作弊</li>
        </ul>
      </div>
      <template #footer>
        <el-button @click="startDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmStartExam" :loading="starting">
          <el-icon><VideoPlay /></el-icon>
          确认开始
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getExamList } from '@/api/exam'
import request from '@/utils/request'
import Cookies from 'js-cookie'

const router = useRouter()

const loading = ref(false)
const starting = ref(false)
const exams = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

const startDialogVisible = ref(false)
const selectedPaperId = ref(null)
const newExamAlert = ref(null)

let stompClient = null
let alertTimer = null

// 获取可用考试列表
const fetchExams = async () => {
  loading.value = true
  try {
    const res = await getExamList({
      page: currentPage.value,
      size: pageSize.value,
    })
    exams.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (error) {
    console.error('获取考试列表失败:', error)
    ElMessage.error('获取考试列表失败')
  } finally {
    loading.value = false
  }
}

// 开始考试
const handleStartExam = (paperId) => {
  selectedPaperId.value = paperId
  startDialogVisible.value = true
}

const confirmStartExam = async () => {
  starting.value = true
  try {
    const res = await request.post('/exams/start', {
      paperId: selectedPaperId.value,
    })
    const examRecordId = res.data?.examRecordId
    if (examRecordId) {
      ElMessage.success('开始考试，请认真答题！')
      startDialogVisible.value = false
      router.push(`/student/exam/${examRecordId}`)
    } else {
      ElMessage.error('开始考试失败，请重试')
    }
  } catch (error) {
    console.error('开始考试失败:', error)
    ElMessage.error('开始考试失败，请重试')
  } finally {
    starting.value = false
  }
}

// ===== WebSocket 连接：接收新试卷发布通知 =====
const connectWebSocket = () => {
  const token = Cookies.get('token')
  if (!token || !window.SockJS || !window.Stomp) return

  try {
    const socket = new SockJS('/ws')
    stompClient = Stomp.over(socket)
    stompClient.debug = null

    stompClient.connect(
      { Authorization: `Bearer ${token}` },
      () => {
        // 订阅全局考试通知频道
        stompClient.subscribe('/topic/exams', (message) => {
          try {
            const payload = JSON.parse(message.body)
            if (payload.type === 'NEW_EXAM') {
              // 显示新考试通知
              newExamAlert.value = {
                title: payload.title,
                paperId: payload.paperId,
              }
              // 5 秒后自动消失
              if (alertTimer) clearTimeout(alertTimer)
              alertTimer = setTimeout(() => {
                newExamAlert.value = null
              }, 5000)
            }
          } catch (e) {
            console.error('WebSocket 消息解析失败:', e)
          }
        })
      },
      () => {
        console.warn('WebSocket 连接失败，将使用手动刷新获取新考试')
      }
    )
  } catch (e) {
    console.warn('WebSocket 初始化失败，将使用手动刷新获取新考试', e)
  }
}

const disconnectWebSocket = () => {
  if (stompClient) {
    try { stompClient.disconnect() } catch {}
    stompClient = null
  }
  if (alertTimer) {
    clearTimeout(alertTimer)
    alertTimer = null
  }
}

onMounted(() => {
  fetchExams()
  connectWebSocket()
})

onBeforeUnmount(() => {
  disconnectWebSocket()
})
</script>

<style scoped>
.exams-list {
  max-width: 1000px;
}

.new-exam-alert {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 20px;
  margin-bottom: 20px;
  background: linear-gradient(135deg, #eff6ff, #dbeafe);
  border: 1px solid #93c5fd;
  border-radius: 10px;
  color: #1e40af;
  font-size: 14px;
}

.new-exam-alert .el-icon {
  color: #3b82f6;
}

.exam-cards {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-bottom: 24px;
}

.exam-card {
  background: white;
  border-radius: 12px;
  padding: 24px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
  border: 1px solid var(--gray-100);
  display: flex;
  align-items: center;
  justify-content: space-between;
  transition: all 0.2s ease;
}

.exam-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  border-color: var(--student-300);
}

.exam-card-header {
  display: flex;
  align-items: center;
  gap: 16px;
}

.exam-icon {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  background: rgba(6, 182, 212, 0.1);
  color: var(--student-500);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.exam-info {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.exam-title {
  font-size: 17px;
  font-weight: 600;
  color: var(--gray-800);
  margin: 0;
}

.exam-meta {
  display: flex;
  gap: 20px;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: var(--gray-500);
}

.exam-card-footer {
  flex-shrink: 0;
}

.start-dialog-content ul {
  margin: 12px 0 0 0;
  padding-left: 20px;
  color: var(--gray-600);
  line-height: 2;
}

/* 动画 */
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.3s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
