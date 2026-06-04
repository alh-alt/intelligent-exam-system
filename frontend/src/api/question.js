import request from '@/utils/request'

// 获取题目列表
export function getQuestionList(params) {
  return request({
    url: '/questions',
    method: 'get',
    params,
  })
}

// 获取题目详情
export function getQuestion(id) {
  return request({
    url: `/questions/${id}`,
    method: 'get',
  })
}

// 创建题目
export function createQuestion(data) {
  return request({
    url: '/questions',
    method: 'post',
    data,
  })
}

// 更新题目
export function updateQuestion(id, data) {
  return request({
    url: `/questions/${id}`,
    method: 'put',
    data,
  })
}

// 删除题目
export function deleteQuestion(id) {
  return request({
    url: `/questions/${id}`,
    method: 'delete',
  })
}

// 下载导入模板
export function downloadTemplate() {
  return request({
    url: '/questions/import/template',
    method: 'get',
    responseType: 'blob',
  })
}

// 上传Excel预览
export function previewImport(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request({
    url: '/questions/import/preview',
    method: 'post',
    data: formData,
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

// 确认导入
export function confirmImport(rows) {
  return request({
    url: '/questions/import/confirm',
    method: 'post',
    data: rows,
  })
}
