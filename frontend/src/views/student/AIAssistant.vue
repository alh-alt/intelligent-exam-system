<template>
  <div class="ai-assistant">
    <div class="assistant-layout">
      <!-- ========== 左侧：对话历史侧边栏 ========== -->
      <div class="history-sidebar" :class="{ collapsed: sidebarCollapsed }">
        <div class="sidebar-header">
          <span v-if="!sidebarCollapsed" class="sidebar-title">对话历史</span>
          <el-button
            text circle size="small"
            @click="sidebarCollapsed = !sidebarCollapsed"
            :title="sidebarCollapsed ? '展开' : '收起'"
          >
            <el-icon :size="14">
              <component :is="sidebarCollapsed ? Expand : Fold" />
            </el-icon>
          </el-button>
        </div>

        <template v-if="!sidebarCollapsed">
          <el-button class="new-chat-btn" @click="startNewChat" :disabled="loading">
            <el-icon><Plus /></el-icon>
            新对话
          </el-button>

          <div class="conversation-list" v-loading="convLoading">
            <div
              v-for="conv in conversations"
              :key="conv.id"
              class="conversation-item"
              :class="{ active: currentConversationId === conv.id }"
              @click="switchConversation(conv)"
            >
              <div class="conv-info">
                <div class="conv-title">{{ conv.title }}</div>
                <div class="conv-meta">
                  <span class="conv-count">{{ conv.messageCount || 0 }} 条消息</span>
                  <span class="conv-time">{{ formatConvTime(conv.updatedAt) }}</span>
                </div>
                <div v-if="conv.lastMessage" class="conv-preview">{{ conv.lastMessage }}</div>
              </div>
              <el-dropdown trigger="click" @command="(cmd) => handleConvAction(cmd, conv)">
                <el-button text circle size="small" class="conv-more" @click.stop>
                  <el-icon :size="14"><MoreFilled /></el-icon>
                </el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="rename">
                      <el-icon><EditPen /></el-icon> 重命名
                    </el-dropdown-item>
                    <el-dropdown-item command="delete" divided>
                      <span style="color: #ef4444;">
                        <el-icon><Delete /></el-icon> 删除
                      </span>
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>

            <div v-if="!convLoading && conversations.length === 0" class="no-conversations">
              <p>暂无对话记录</p>
              <span>发送消息后将自动创建</span>
            </div>
          </div>
        </template>
      </div>

      <!-- ========== 右侧：聊天主区域 ========== -->
      <div class="chat-main">
        <div class="chat-container">
          <!-- 头部 -->
          <div class="chat-header">
            <div class="header-info">
              <div class="ai-avatar">
                <el-icon :size="24"><ChatDotRound /></el-icon>
              </div>
              <div>
                <h2 class="header-title">AI 学析助手</h2>
                <p class="header-subtitle">深度分析 · 个性指导 · 智能问答</p>
              </div>
            </div>
          </div>

          <!-- 功能标签页 -->
          <div class="mode-tabs">
            <div
              v-for="tab in tabs"
              :key="tab.key"
              class="mode-tab"
              :class="{ active: activeTab === tab.key }"
              @click="switchTab(tab.key)"
            >
              <el-icon :size="14"><component :is="tab.icon" /></el-icon>
              <span>{{ tab.label }}</span>
            </div>
          </div>

          <!-- 消息区域 -->
          <div class="chat-messages" ref="messagesContainer">
            <!-- 分析报告模式 -->
            <div v-if="activeTab !== 'chat' && !messages.length" class="analysis-placeholder">
              <div class="placeholder-icon">
                <el-icon :size="48"><component :is="currentTabInfo?.icon" /></el-icon>
              </div>
              <h3>{{ currentTabInfo?.label }}</h3>
              <p>{{ currentTabInfo?.description }}</p>
              <el-button type="primary" @click="generateAnalysis" :loading="loading">
                <el-icon><MagicStick /></el-icon>
                {{ currentTabInfo?.actionText }}
              </el-button>
            </div>

            <div v-if="activeTab !== 'chat' && analysisResult" class="analysis-result">
              <div class="result-header">
                <el-button text size="small" @click="analysisResult = null; messages = []">
                  <el-icon><ArrowLeft /></el-icon> 返回
                </el-button>
                <el-button text size="small" type="primary" @click="generateAnalysis" :loading="loading">
                  <el-icon><Refresh /></el-icon> 重新生成
                </el-button>
              </div>
              <div class="markdown-body" v-html="renderMarkdown(analysisResult)"></div>
            </div>

            <!-- 聊天消息 -->
            <template v-if="activeTab === 'chat'">
              <!-- 空状态 -->
              <div v-if="!loading && messages.length === 0" class="welcome-section">
                <div class="welcome-icon">
                  <el-icon :size="56"><ChatDotRound /></el-icon>
                </div>
                <h2>👋 你好，{{ userStore.realName || '同学' }}！</h2>
                <p>我是你的 AI 学析助手，基于你的学习数据提供深度分析和个性化指导。</p>
                <div class="welcome-tips">
                  <div class="tip-item" v-for="tip in welcomeTips" :key="tip.label" @click="sendQuickQuestion(tip.prompt)">
                    <el-icon :size="16"><component :is="tip.icon" /></el-icon>
                    <span>{{ tip.label }}</span>
                  </div>
                </div>
              </div>

              <!-- 消息 -->
              <div
                v-for="(msg, index) in messages"
                :key="index"
                class="message"
                :class="msg.role"
              >
                <div class="message-avatar">
                  <el-icon v-if="msg.role === 'assistant'" :size="20"><ChatDotRound /></el-icon>
                  <span v-else>{{ userStore.realName?.charAt(0) || '我' }}</span>
                </div>
                <div class="message-content">
                  <div
                    class="message-text"
                    :class="{ 'markdown-body': msg.role === 'assistant' }"
                    v-html="msg.role === 'assistant' ? renderMarkdown(msg.content) : msg.content"
                  ></div>
                  <div class="message-time">{{ formatTime(msg.timestamp || msg.createdAt) }}</div>
                </div>
              </div>
            </template>

            <!-- 加载中 -->
            <div v-if="loading" class="message assistant">
              <div class="message-avatar">
                <el-icon :size="20"><ChatDotRound /></el-icon>
              </div>
              <div class="message-content">
                <div class="loading-indicator">
                  <div class="loading-dots">
                    <span></span><span></span><span></span>
                  </div>
                  <span class="loading-text">{{ loadingText }}</span>
                </div>
              </div>
            </div>
          </div>

          <!-- 快捷提问 -->
          <div v-if="activeTab === 'chat'" class="quick-actions">
            <div class="quick-group">
              <span class="quick-group-label">快捷提问</span>
              <div class="quick-chips">
                <button
                  v-for="q in quickQuestions"
                  :key="q.label"
                  class="quick-chip"
                  @click="sendQuickQuestion(q.prompt)"
                >
                  <el-icon :size="14"><component :is="q.icon" /></el-icon>
                  {{ q.label }}
                </button>
              </div>
            </div>
          </div>

          <!-- 输入区域 -->
          <div v-if="activeTab === 'chat'" class="chat-input">
            <el-input
              v-model="inputMessage"
              placeholder="输入你的问题，AI 会根据你的学习数据给出个性化回答..."
              size="large"
              @keyup.enter="sendMessage"
              :disabled="loading"
              clearable
            >
              <template #append>
                <el-button
                  type="primary"
                  @click="sendMessage"
                  :loading="loading"
                  :disabled="!inputMessage.trim()"
                >
                  <el-icon><Promotion /></el-icon>
                </el-button>
              </template>
            </el-input>
          </div>
        </div>
      </div>
    </div>

    <!-- 重命名对话框 -->
    <el-dialog v-model="renameVisible" title="重命名对话" width="400px">
      <el-input v-model="renameTitle" placeholder="输入新标题" maxlength="50" />
      <template #footer>
        <el-button @click="renameVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmRename">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, watch } from 'vue'
import { useUserStore } from '@/store/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { marked } from 'marked'
import {
  ChatDotRound, Promotion, Delete, MagicStick, Refresh,
  Document, DataAnalysis, TrendCharts, Reading, ArrowLeft,
  EditPen, Notebook, Guide, Expand, Fold, Plus, MoreFilled
} from '@element-plus/icons-vue'
import {
  aiChat, aiLearningReport, aiKnowledgeAnalysis, aiClearHistory,
  getConversations, getConversation, createConversation,
  updateConversationTitle, deleteConversation
} from '@/api/common'

const userStore = useUserStore()

marked.setOptions({ breaks: true, gfm: true })

// ==================== 状态 ====================

// 对话
const messages = ref([])
const inputMessage = ref('')
const loading = ref(false)
const loadingText = ref('AI 正在思考...')
const messagesContainer = ref(null)
const activeTab = ref('chat')
const analysisResult = ref(null)
const sessionId = ref('session-' + Date.now())

// 历史侧边栏
const sidebarCollapsed = ref(false)
const conversations = ref([])
const convLoading = ref(false)
const currentConversationId = ref(null)

// 重命名
const renameVisible = ref(false)
const renameTitle = ref('')
const renameConvId = ref(null)

// ==================== 配置 ====================

const tabs = [
  { key: 'chat', label: '智能对话', icon: ChatDotRound, description: '与AI助手自由对话，获取个性化学习指导', actionText: '开始对话' },
  { key: 'report', label: '学情报告', icon: Document, description: '基于你的全部学习数据，生成深度学情分析报告', actionText: '生成学情报告' },
  { key: 'knowledge', label: '知识分析', icon: DataAnalysis, description: '分析各知识点掌握情况，给出学习路径建议', actionText: '分析知识点' },
]

const currentTabInfo = computed(() => tabs.find(t => t.key === activeTab))

const quickQuestions = [
  { label: '复习计划', prompt: '根据我的学习数据，帮我制定一个详细的复习计划。包括每天学什么、重点攻克哪些薄弱环节。', icon: EditPen },
  { label: '薄弱分析', prompt: '深入分析我目前最薄弱的3个方面是什么？为什么会成为薄弱点？如何有效提升？', icon: DataAnalysis },
  { label: '考试策略', prompt: '根据我的成绩数据，给我一些考试策略建议。包括时间分配、答题顺序、检查方法等。', icon: Guide },
  { label: '错题诊断', prompt: '分析我的错题模式，找出我常犯的错误类型和原因，给出改进方案。', icon: Notebook },
  { label: '学习建议', prompt: '基于我的学习数据和成绩趋势，给出3-5条最有效的学习改进建议。要具体、可执行。', icon: Reading },
  { label: '成绩分析', prompt: '分析我最近几次考试的成绩变化趋势，指出进步的地方和需要警惕的问题。', icon: TrendCharts },
]

const welcomeTips = [
  { label: '帮我分析学习情况', prompt: '根据我的学习数据，全面分析我现在学习中存在的问题和改进方向。', icon: DataAnalysis },
  { label: '制定复习计划', prompt: '帮我制定一个详细的复习计划，包括每天应该做什么。', icon: EditPen },
  { label: '分析我的错题', prompt: '分析我的错题模式，告诉我最容易在哪些地方丢分。', icon: Notebook },
  { label: '考试提分建议', prompt: '我马上要考试了，根据我的学习数据，给我一些快速提分的建议。', icon: TrendCharts },
]

// ==================== 对话历史 ====================

const fetchConversations = async () => {
  convLoading.value = true
  try {
    const res = await getConversations()
    conversations.value = res.data || []
  } catch (e) {
    console.error('获取对话列表失败:', e)
  } finally {
    convLoading.value = false
  }
}

const switchConversation = async (conv) => {
  if (loading.value) return
  currentConversationId.value = conv.id
  activeTab.value = 'chat'
  analysisResult.value = null

  try {
    const res = await getConversation(conv.id)
    const msgs = res.data?.messages || []
    messages.value = msgs.map(m => ({
      role: m.role,
      content: m.content,
      timestamp: m.createdAt,
      createdAt: m.createdAt,
    }))
    await scrollToBottom()
  } catch (e) {
    console.error('加载对话失败:', e)
  }
}

const startNewChat = () => {
  if (loading.value) return
  currentConversationId.value = null
  messages.value = []
  activeTab.value = 'chat'
  analysisResult.value = null
  sessionId.value = 'session-' + Date.now()
}

const handleConvAction = async (cmd, conv) => {
  switch (cmd) {
    case 'rename':
      renameConvId.value = conv.id
      renameTitle.value = conv.title
      renameVisible.value = true
      break
    case 'delete':
      try {
        await ElMessageBox.confirm('确定要删除这个对话吗？', '确认删除', {
          type: 'warning',
          confirmButtonText: '删除',
          cancelButtonText: '取消',
        })
        await deleteConversation(conv.id)
        ElMessage.success('已删除')
        if (currentConversationId.value === conv.id) {
          startNewChat()
        }
        fetchConversations()
      } catch (e) {
        if (e !== 'cancel') console.error('删除失败:', e)
      }
      break
  }
}

const confirmRename = async () => {
  if (!renameTitle.value.trim()) return
  try {
    await updateConversationTitle(renameConvId.value, { title: renameTitle.value })
    ElMessage.success('已重命名')
    renameVisible.value = false
    fetchConversations()
  } catch (e) {
    console.error('重命名失败:', e)
  }
}

// ==================== 消息 ====================

const sendMessage = async () => {
  const message = inputMessage.value.trim()
  if (!message || loading.value) return

  messages.value.push({
    role: 'user',
    content: message,
    timestamp: new Date(),
  })

  inputMessage.value = ''
  loading.value = true
  loadingText.value = 'AI 正在分析你的学习数据...'
  await scrollToBottom()

  try {
    const res = await aiChat({
      message,
      sessionId: sessionId.value,
      mode: 'tutor',
      conversationId: currentConversationId.value || '',
    })

    const reply = res.data?.reply || '抱歉，AI 暂时无法回复。'
    messages.value.push({
      role: 'assistant',
      content: reply,
      timestamp: new Date(),
    })

    // 如果是新对话，更新 conversationId 并刷新列表
    if (res.data?.conversationId && !currentConversationId.value) {
      currentConversationId.value = res.data.conversationId
      fetchConversations()
    } else if (res.data?.conversationId) {
      // 更新列表中的消息数
      fetchConversations()
    }
  } catch (error) {
    console.error('AI 聊天失败:', error)
    messages.value.push({
      role: 'assistant',
      content: '抱歉，AI 服务暂时不可用。请稍后再试，或查看已有的学情报告。',
      timestamp: new Date(),
    })
  } finally {
    loading.value = false
    await scrollToBottom()
  }
}

const sendQuickQuestion = (question) => {
  inputMessage.value = question
  sendMessage()
}

const switchTab = (tab) => {
  activeTab.value = tab
  if (tab === 'chat') {
    analysisResult.value = null
  } else {
    analysisResult.value = null
    messages.value = []
  }
}

const generateAnalysis = async () => {
  loading.value = true
  analysisResult.value = null

  switch (activeTab.value) {
    case 'report':
      loadingText.value = 'AI 正在全面分析你的学习数据，生成深度学情报告...'
      try {
        const res = await aiLearningReport()
        analysisResult.value = res.data?.report || '报告生成失败，请稍后重试。'
      } catch (e) {
        analysisResult.value = '### 报告生成失败\n\nAI 服务暂时不可用，请稍后重试。'
      }
      break
    case 'knowledge':
      loadingText.value = 'AI 正在分析你的知识点掌握情况...'
      try {
        const res = await aiKnowledgeAnalysis()
        analysisResult.value = res.data?.analysis || '知识分析失败，请稍后重试。'
      } catch (e) {
        analysisResult.value = '### 知识分析失败\n\nAI 服务暂时不可用，请稍后重试。'
      }
      break
  }

  loading.value = false
  await scrollToBottom()
}

// ==================== 工具方法 ====================

const renderMarkdown = (text) => {
  if (!text) return ''
  try { return marked(text) } catch (e) { return text.replace(/\n/g, '<br>') }
}

const scrollToBottom = async () => {
  await nextTick()
  if (messagesContainer.value) {
    messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
  }
}

const formatTime = (date) => {
  if (!date) return ''
  return new Date(date).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

const formatConvTime = (date) => {
  if (!date) return ''
  const d = new Date(date)
  const now = new Date()
  const diff = now - d
  if (diff < 3600000) return Math.floor(diff / 60000) + '分钟前'
  if (diff < 86400000) return Math.floor(diff / 3600000) + '小时前'
  if (diff < 604800000) return Math.floor(diff / 86400000) + '天前'
  return d.toLocaleDateString('zh-CN')
}

watch(() => messages.value.length, () => scrollToBottom())

// ==================== 初始化 ====================

onMounted(() => {
  fetchConversations()
})
</script>

<style scoped>
.ai-assistant {
  height: calc(100vh - 112px);
  display: flex;
  flex-direction: column;
}

/* ========== 整体布局 ========== */
.assistant-layout {
  flex: 1;
  display: flex;
  gap: 0;
  overflow: hidden;
}

/* ========== 左侧历史侧边栏 ========== */
.history-sidebar {
  width: 260px;
  min-width: 260px;
  background: white;
  border-right: 1px solid var(--gray-100);
  display: flex;
  flex-direction: column;
  transition: all 0.25s ease;
  overflow: hidden;
  border-radius: 16px 0 0 16px;
}

.history-sidebar.collapsed {
  width: 48px;
  min-width: 48px;
}

.sidebar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 12px 12px 16px;
}

.sidebar-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--gray-700);
}

.new-chat-btn {
  margin: 0 12px 12px 12px;
  border-radius: 8px;
  width: calc(100% - 24px);
}

.conversation-list {
  flex: 1;
  overflow-y: auto;
  padding: 0 8px;
}

.conversation-item {
  display: flex;
  align-items: flex-start;
  padding: 10px 12px;
  border-radius: 8px;
  cursor: pointer;
  margin-bottom: 2px;
  transition: background 0.15s ease;
  position: relative;
  gap: 8px;
}

.conversation-item:hover {
  background: var(--gray-50);
}

.conversation-item.active {
  background: rgba(6, 182, 212, 0.08);
  border: 1px solid rgba(6, 182, 212, 0.2);
}

.conv-info {
  flex: 1;
  min-width: 0;
}

.conv-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--gray-700);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.conversation-item.active .conv-title {
  color: #06b6d4;
}

.conv-meta {
  display: flex;
  gap: 8px;
  margin-top: 2px;
  font-size: 11px;
  color: var(--gray-400);
}

.conv-preview {
  font-size: 11px;
  color: var(--gray-400);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-top: 3px;
}

.conv-more {
  opacity: 0;
  transition: opacity 0.15s;
  flex-shrink: 0;
}

.conversation-item:hover .conv-more {
  opacity: 1;
}

.no-conversations {
  text-align: center;
  padding: 32px 16px;
  color: var(--gray-400);
}

.no-conversations p {
  font-size: 13px;
  margin: 0;
}

.no-conversations span {
  font-size: 11px;
  color: var(--gray-300);
}

/* ========== 右侧聊天主区域 ========== */
.chat-main {
  flex: 1;
  min-width: 0;
}

.chat-container {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: white;
  border-radius: 0 16px 16px 0;
  overflow: hidden;
  border: 1px solid var(--gray-100);
  border-left: none;
}

/* 头部 */
.chat-header {
  padding: 16px 24px;
  border-bottom: 1px solid var(--gray-100);
  background: linear-gradient(135deg, #06b6d4, #8b5cf6);
}

.header-info {
  display: flex;
  align-items: center;
  gap: 12px;
}

.ai-avatar {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.2);
  color: white;
  display: flex;
  align-items: center;
  justify-content: center;
}

.header-title {
  font-size: 18px;
  font-weight: 600;
  color: white;
  margin: 0;
}

.header-subtitle {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.8);
  margin: 2px 0 0 0;
}

/* 功能标签 */
.mode-tabs {
  display: flex;
  gap: 0;
  border-bottom: 1px solid var(--gray-100);
  background: var(--gray-50);
  padding: 0 16px;
}

.mode-tab {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 10px 16px;
  font-size: 13px;
  color: var(--gray-500);
  cursor: pointer;
  border-bottom: 2px solid transparent;
  transition: all 0.2s ease;
  font-weight: 500;
}

.mode-tab:hover {
  color: var(--gray-700);
  background: rgba(6, 182, 212, 0.03);
}

.mode-tab.active {
  color: #06b6d4;
  border-bottom-color: #06b6d4;
  background: rgba(6, 182, 212, 0.05);
}

/* 消息区 */
.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 20px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* 欢迎页 */
.welcome-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 40px;
}

.welcome-icon {
  width: 96px;
  height: 96px;
  border-radius: 24px;
  background: linear-gradient(135deg, rgba(6, 182, 212, 0.1), rgba(139, 92, 246, 0.1));
  color: #06b6d4;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 20px;
}

.welcome-section h2 {
  font-size: 22px;
  color: var(--gray-700);
  margin: 0 0 8px 0;
}

.welcome-section > p {
  font-size: 14px;
  color: var(--gray-400);
  margin: 0 0 28px 0;
  max-width: 400px;
}

.welcome-tips {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  max-width: 480px;
}

.tip-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border: 1px solid var(--gray-200);
  border-radius: 10px;
  cursor: pointer;
  font-size: 13px;
  color: var(--gray-600);
  transition: all 0.2s ease;
}

.tip-item:hover {
  border-color: #06b6d4;
  color: #06b6d4;
  background: rgba(6, 182, 212, 0.03);
}

/* 分析占位 */
.analysis-placeholder {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 60px 40px;
}

.placeholder-icon {
  width: 80px;
  height: 80px;
  border-radius: 20px;
  background: linear-gradient(135deg, rgba(6, 182, 212, 0.1), rgba(139, 92, 246, 0.1));
  color: #06b6d4;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 16px;
}

.analysis-placeholder h3 {
  font-size: 18px;
  color: var(--gray-700);
  margin: 0 0 8px 0;
}

.analysis-placeholder p {
  font-size: 14px;
  color: var(--gray-400);
  margin: 0 0 24px 0;
}

.analysis-result { flex: 1; }

.result-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--gray-100);
  margin-bottom: 16px;
}

/* 消息 */
.message {
  display: flex;
  gap: 10px;
  max-width: 85%;
}

.message.user {
  align-self: flex-end;
  flex-direction: row-reverse;
}

.message-avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.message.assistant .message-avatar {
  background: linear-gradient(135deg, #06b6d4, #8b5cf6);
  color: white;
}

.message.user .message-avatar {
  background: var(--gray-200);
  color: var(--gray-600);
  font-weight: 600;
  font-size: 13px;
}

.message-content {
  background: var(--gray-50);
  border-radius: 12px;
  padding: 12px 16px;
  min-width: 0;
}

.message.user .message-content {
  background: #06b6d4;
  color: white;
}

.message-text {
  font-size: 14px;
  line-height: 1.7;
  word-break: break-word;
}

.message.user .message-text {
  white-space: pre-wrap;
}

.message-time {
  font-size: 11px;
  color: var(--gray-400);
  margin-top: 6px;
}

.message.user .message-time {
  color: rgba(255, 255, 255, 0.7);
}

.message.assistant {
  max-width: 90%;
}

/* 加载指示器 */
.loading-indicator {
  display: flex;
  align-items: center;
  gap: 10px;
}

.loading-dots {
  display: flex;
  gap: 3px;
}

.loading-dots span {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--gray-300);
  animation: dotPulse 1.4s infinite ease-in-out;
}

.loading-dots span:nth-child(2) { animation-delay: 0.2s; }
.loading-dots span:nth-child(3) { animation-delay: 0.4s; }

.loading-text {
  font-size: 13px;
  color: var(--gray-400);
}

@keyframes dotPulse {
  0%, 60%, 100% { transform: translateY(0); opacity: 0.4; }
  30% { transform: translateY(-6px); opacity: 1; }
}

/* 快捷操作 */
.quick-actions {
  padding: 10px 20px;
  border-top: 1px solid var(--gray-100);
  background: var(--gray-50);
}

.quick-group {
  display: flex;
  align-items: center;
  gap: 8px;
}

.quick-group-label {
  font-size: 12px;
  color: var(--gray-400);
  white-space: nowrap;
  font-weight: 500;
}

.quick-chips {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.quick-chip {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 5px 12px;
  border: 1px solid var(--gray-200);
  border-radius: 16px;
  background: white;
  color: var(--gray-600);
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s ease;
  white-space: nowrap;
}

.quick-chip:hover {
  border-color: #06b6d4;
  color: #06b6d4;
  background: rgba(6, 182, 212, 0.04);
}

/* 输入区 */
.chat-input {
  padding: 14px 20px;
  border-top: 1px solid var(--gray-100);
}

.chat-input :deep(.el-input-group__append) {
  padding: 0;
}

.chat-input :deep(.el-input-group__append .el-button) {
  margin: 0;
  padding: 0 20px;
  height: 40px;
}

/* ===== Markdown 渲染样式 ===== */
.markdown-body {
  color: var(--gray-700);
  font-size: 14px;
  line-height: 1.8;
}
.markdown-body :deep(h1) { font-size: 22px; font-weight: 700; color: #1e293b; margin: 20px 0 12px 0; padding-bottom: 8px; border-bottom: 2px solid #e2e8f0; }
.markdown-body :deep(h2) { font-size: 18px; font-weight: 700; color: #334155; margin: 18px 0 10px 0; }
.markdown-body :deep(h3) { font-size: 16px; font-weight: 600; color: #475569; margin: 16px 0 8px 0; }
.markdown-body :deep(h4) { font-size: 14px; font-weight: 600; color: #64748b; margin: 12px 0 6px 0; }
.markdown-body :deep(p) { margin: 8px 0; }
.markdown-body :deep(ul), .markdown-body :deep(ol) { padding-left: 20px; margin: 8px 0; }
.markdown-body :deep(li) { margin: 4px 0; }
.markdown-body :deep(strong) { color: #1e293b; font-weight: 700; }
.markdown-body :deep(code) { background: #f1f5f9; padding: 2px 6px; border-radius: 4px; font-size: 13px; color: #e11d48; font-family: 'SF Mono', 'Consolas', monospace; }
.markdown-body :deep(pre) { background: #1e293b; color: #e2e8f0; padding: 14px 18px; border-radius: 8px; overflow-x: auto; margin: 12px 0; font-size: 13px; line-height: 1.6; }
.markdown-body :deep(pre code) { background: none; color: inherit; padding: 0; }
.markdown-body :deep(blockquote) { border-left: 3px solid #06b6d4; padding: 8px 14px; margin: 12px 0; background: #f0f9ff; border-radius: 0 8px 8px 0; color: #0c4a6e; }
.markdown-body :deep(table) { width: 100%; border-collapse: collapse; margin: 12px 0; font-size: 13px; }
.markdown-body :deep(th) { background: #f1f5f9; padding: 8px 12px; text-align: left; font-weight: 600; border: 1px solid #e2e8f0; }
.markdown-body :deep(td) { padding: 8px 12px; border: 1px solid #e2e8f0; }
.markdown-body :deep(hr) { border: none; border-top: 1px solid #e2e8f0; margin: 16px 0; }
.markdown-body :deep(a) { color: #06b6d4; text-decoration: underline; }

/* 消息中的 markdown */
.message.assistant .markdown-body {
  color: var(--gray-700);
}
</style>
