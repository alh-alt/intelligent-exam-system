<template>
  <div class="my-courses">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的课程</h1>
        <p class="page-subtitle">查看已加入的课程</p>
      </div>
    </div>

    <div v-if="courses.length > 0" class="course-grid">
      <div v-for="course in courses" :key="course.id" class="course-card">
        <div class="course-header">
          <div class="course-icon">
            <el-icon :size="24"><Reading /></el-icon>
          </div>
          <h3 class="course-name">{{ course.name }}</h3>
        </div>
        <p class="course-desc">{{ course.description || '暂无描述' }}</p>
        <div class="course-meta">
          <span class="meta-item">
            <el-icon><Calendar /></el-icon>
            加入时间: {{ formatDate(course.enrolledAt) }}
          </span>
        </div>
        <div class="course-footer">
          <el-button type="primary" @click="viewCourse(course.id)">查看详情</el-button>
        </div>
      </div>
    </div>

    <div v-else class="empty-state">
      <el-icon :size="64"><Reading /></el-icon>
      <h3>暂无课程</h3>
      <p>您还没有加入任何课程，请联系教师添加</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '@/utils/request'

const courses = ref([])

const fetchCourses = async () => {
  try {
    const res = await request.get('/student/courses')
    courses.value = res.data || []
  } catch (error) {
    console.error('获取课程列表失败:', error)
  }
}

const formatDate = (date) => {
  if (!date) return '-'
  return new Date(date).toLocaleDateString('zh-CN')
}

const viewCourse = (id) => {
  // TODO: 查看课程详情
}

onMounted(() => {
  fetchCourses()
})
</script>

<style scoped>
.my-courses {
  max-width: 1200px;
}

.course-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 24px;
}

.course-card {
  background: white;
  border-radius: 12px;
  padding: 24px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
  border: 1px solid var(--gray-100);
  transition: all 0.2s ease;
}

.course-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.1);
}

.course-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.course-icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  background: rgba(6, 182, 212, 0.1);
  color: var(--student-500);
  display: flex;
  align-items: center;
  justify-content: center;
}

.course-name {
  font-size: 18px;
  font-weight: 600;
  color: var(--gray-800);
  margin: 0;
}

.course-desc {
  font-size: 14px;
  color: var(--gray-500);
  margin: 0 0 16px 0;
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.course-meta {
  margin-bottom: 16px;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--gray-400);
}

.course-footer {
  border-top: 1px solid var(--gray-100);
  padding-top: 16px;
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

.empty-state p {
  font-size: 14px;
  margin: 0;
}

@media (max-width: 1024px) {
  .course-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 640px) {
  .course-grid {
    grid-template-columns: 1fr;
  }
}
</style>
