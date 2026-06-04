import request from '@/utils/request'

export function getTeacherDashboard() {
  return request({ url: '/dashboard/teacher', method: 'get' })
}

export function getStudentDashboard() {
  return request({ url: '/dashboard/student', method: 'get' })
}

export function getRanking(paperId) {
  return request({ url: `/stats/ranking/${paperId}`, method: 'get' })
}

export function previewPaper(paperId) {
  return request({ url: `/stats/paper-preview/${paperId}`, method: 'get' })
}
