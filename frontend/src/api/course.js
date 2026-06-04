import request from '@/utils/request'

// 获取课程列表
export function getCourseList(params) {
  return request({
    url: '/courses',
    method: 'get',
    params,
  })
}

// 获取课程详情
export function getCourse(id) {
  return request({
    url: `/courses/${id}`,
    method: 'get',
  })
}

// 创建课程
export function createCourse(data) {
  return request({
    url: '/courses',
    method: 'post',
    data,
  })
}

// 更新课程
export function updateCourse(id, data) {
  return request({
    url: `/courses/${id}`,
    method: 'put',
    data,
  })
}

// 删除课程
export function deleteCourse(id) {
  return request({
    url: `/courses/${id}`,
    method: 'delete',
  })
}

// 获取课程学生列表
export function getCourseStudents(courseId) {
  return request({
    url: `/courses/${courseId}/students`,
    method: 'get',
  })
}

// 添加课程学生
export function addCourseStudents(courseId, studentIds) {
  return request({
    url: `/courses/${courseId}/students`,
    method: 'post',
    data: { studentIds },
  })
}

// 移除课程学生
export function removeCourseStudent(courseId, studentId) {
  return request({
    url: `/courses/${courseId}/students/${studentId}`,
    method: 'delete',
  })
}

// 发放试卷到课程
export function distributePaper(courseId, data) {
  return request({
    url: `/courses/${courseId}/distribute`,
    method: 'post',
    data,
  })
}
