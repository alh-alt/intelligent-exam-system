import request from '@/utils/request'

// 获取考试列表（学生端）
export function getExamList(params) {
  return request({
    url: '/exams/available',
    method: 'get',
    params,
  })
}

// 开始考试
export function startExam(data) {
  return request({
    url: '/exams/start',
    method: 'post',
    data,
  })
}

// 保存答案
export function saveAnswers(examRecordId, data) {
  return request({
    url: `/exams/${examRecordId}/answers`,
    method: 'post',
    data,
  })
}

// 交卷
export function submitExam(examRecordId) {
  return request({
    url: `/exams/${examRecordId}/submit`,
    method: 'post',
  })
}

// 获取考试记录列表（教师端）
export function getExamRecords(params) {
  return request({
    url: '/scores',
    method: 'get',
    params,
  })
}

// 获取成绩详情
export function getScoreDetail(examRecordId) {
  return request({
    url: `/scores/${examRecordId}`,
    method: 'get',
  })
}

// 批改试卷
export function gradeExam(examRecordId, data) {
  return request({
    url: `/scores/${examRecordId}/grade`,
    method: 'post',
    data,
  })
}
