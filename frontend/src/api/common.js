import request from '@/utils/request'

// 获取成绩统计
export function getScoreStats(params) {
  return request({
    url: '/scores/stats',
    method: 'get',
    params,
  })
}

// 获取错题列表（带筛选参数）
export function getWrongQuestions(params) {
  return request({
    url: '/wrong-questions',
    method: 'get',
    params,
  })
}

// ==================== AI 相关 ====================

// AI聊天（支持上下文）
export function aiChat(data) {
  return request({
    url: '/ai/chat',
    method: 'post',
    data,
  })
}

// AI流式聊天（SSE）
export function aiChatStream(data) {
  return request({
    url: '/ai/chat/stream',
    method: 'post',
    data,
    responseType: 'stream',
  })
}

// AI错题深度解析
export function aiAnalyzeWrong(data) {
  return request({
    url: '/ai/analyze-wrong',
    method: 'post',
    data,
  })
}

// AI综合学情报告
export function aiLearningReport() {
  return request({
    url: '/ai/learning-report',
    method: 'post',
  })
}

// AI单次考试分析
export function aiExamAnalysis(examId) {
  return request({
    url: `/ai/exam-analysis/${examId}`,
    method: 'post',
  })
}

// AI知识点掌握度分析
export function aiKnowledgeAnalysis() {
  return request({
    url: '/ai/knowledge-analysis',
    method: 'post',
  })
}

// AI生成题目
export function aiGenerateQuestion(data) {
  return request({
    url: '/ai/generate-question',
    method: 'post',
    data,
  })
}

// AI智能组卷
export function aiPaperPlan(data) {
  return request({
    url: '/ai/paper-plan',
    method: 'post',
    data,
  })
}

// AI批量出题（一键扩充题库，需要较长超时时间）
export function aiBatchGenerateQuestions(data) {
  return request({
    url: '/ai/batch-generate-questions',
    method: 'post',
    data,
    timeout: 180000, // 3分钟超时，生成30题约需90秒
  })
}

// 清除AI对话上下文
export function aiClearHistory(data) {
  return request({
    url: '/ai/clear-history',
    method: 'post',
    data,
  })
}

// ==================== 对话历史 ====================

// 获取对话列表
export function getConversations() {
  return request({
    url: '/ai/conversations',
    method: 'get',
  })
}

// 获取对话消息
export function getConversation(id) {
  return request({
    url: `/ai/conversations/${id}`,
    method: 'get',
  })
}

// 创建新对话
export function createConversation(data) {
  return request({
    url: '/ai/conversations',
    method: 'post',
    data,
  })
}

// 更新对话标题
export function updateConversationTitle(id, data) {
  return request({
    url: `/ai/conversations/${id}/title`,
    method: 'put',
    data,
  })
}

// 删除对话
export function deleteConversation(id) {
  return request({
    url: `/ai/conversations/${id}`,
    method: 'delete',
  })
}
