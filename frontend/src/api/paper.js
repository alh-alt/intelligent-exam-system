import request from '@/utils/request'

// 获取试卷列表
export function getPaperList(params) {
  return request({
    url: '/papers',
    method: 'get',
    params,
  })
}

// 获取试卷详情
export function getPaper(id) {
  return request({
    url: `/papers/${id}`,
    method: 'get',
  })
}

// 创建试卷
export function createPaper(data) {
  return request({
    url: '/papers',
    method: 'post',
    data,
  })
}

// 更新试卷
export function updatePaper(id, data) {
  return request({
    url: `/papers/${id}`,
    method: 'put',
    data,
  })
}

// 删除试卷
export function deletePaper(id) {
  return request({
    url: `/papers/${id}`,
    method: 'delete',
  })
}

// 发布试卷
export function publishPaper(id) {
  return request({
    url: `/papers/${id}/publish`,
    method: 'put',
  })
}

// 随机组卷
export function createRandomPaper(data) {
  return request({
    url: '/papers/random',
    method: 'post',
    data,
  })
}

// AI智能组卷
export function aiGeneratePaper(data) {
  return request({
    url: '/papers/ai-generate',
    method: 'post',
    data,
  })
}
