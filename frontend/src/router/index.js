import { createRouter, createWebHistory } from 'vue-router'
import Cookies from 'js-cookie'
import { useUserStore } from '@/store/user'

// 路由配置
const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/Login.vue'),
    meta: { title: '登录', requiresAuth: false },
  },
  {
    path: '/teacher',
    component: () => import('@/layout/TeacherLayout.vue'),
    meta: { requiresAuth: true, role: 'TEACHER' },
    children: [
      {
        path: '',
        redirect: '/teacher/dashboard',
      },
      {
        path: 'dashboard',
        name: 'TeacherDashboard',
        component: () => import('@/views/teacher/Dashboard.vue'),
        meta: { title: '工作概览' },
      },
      {
        path: 'questions',
        name: 'QuestionManage',
        component: () => import('@/views/teacher/QuestionManage.vue'),
        meta: { title: '题库管理' },
      },
      {
        path: 'papers',
        name: 'PaperManage',
        component: () => import('@/views/teacher/PaperManage.vue'),
        meta: { title: '试卷管理' },
      },
      {
        path: 'courses',
        name: 'CourseManage',
        component: () => import('@/views/teacher/CourseManage.vue'),
        meta: { title: '课程管理' },
      },
      {
        path: 'scores',
        name: 'ScoreManage',
        component: () => import('@/views/teacher/ScoreManage.vue'),
        meta: { title: '成绩管理' },
      },
    ],
  },
  {
    path: '/student',
    component: () => import('@/layout/StudentLayout.vue'),
    meta: { requiresAuth: true, role: 'STUDENT' },
    children: [
      {
        path: '',
        redirect: '/student/dashboard',
      },
      {
        path: 'dashboard',
        name: 'StudentDashboard',
        component: () => import('@/views/student/Dashboard.vue'),
        meta: { title: '学习概览' },
      },
      {
        path: 'courses',
        name: 'MyCourses',
        component: () => import('@/views/student/MyCourses.vue'),
        meta: { title: '我的课程' },
      },
      {
        path: 'exams',
        name: 'ExamsList',
        component: () => import('@/views/student/ExamsList.vue'),
        meta: { title: '在线考试' },
      },
      {
        path: 'exam/:id',
        name: 'ExamPage',
        component: () => import('@/views/student/ExamPage.vue'),
        meta: { title: '在线答题', hideMenu: true },
      },
      {
        path: 'scores',
        name: 'MyScores',
        component: () => import('@/views/student/MyScores.vue'),
        meta: { title: '我的成绩' },
      },
      {
        path: 'analysis',
        name: 'LearningAnalysis',
        component: () => import('@/views/student/LearningAnalysis.vue'),
        meta: { title: '学习分析' },
      },
      {
        path: 'wrong-questions',
        name: 'WrongQuestions',
        component: () => import('@/views/student/WrongQuestions.vue'),
        meta: { title: '错题本' },
      },
      {
        path: 'ai-assistant',
        name: 'AIAssistant',
        component: () => import('@/views/student/AIAssistant.vue'),
        meta: { title: 'AI学习助手' },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/login',
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 路由守卫
router.beforeEach(async (to, from, next) => {
  // 设置页面标题
  document.title = to.meta.title ? `${to.meta.title} - 智能在线考试系统` : '智能在线考试系统'

  const token = Cookies.get('token')

  // 不需要认证的页面
  if (to.meta.requiresAuth === false) {
    if (token) {
      // 有 token，尝试获取用户信息判断角色
      try {
        const userStore = useUserStore()
        if (!userStore.userInfoLoaded) {
          await userStore.fetchUserInfo()
        }
        const redirectPath = userStore.role === 'TEACHER' ? '/teacher' : '/student'
        next(redirectPath)
        return
      } catch {
        // 获取失败，清除 token 重新登录
        Cookies.remove('token')
        next()
        return
      }
    }
    next()
    return
  }

  // 需要认证但无 token
  if (!token) {
    next('/login')
    return
  }

  // 有 token，确保用户信息已加载
  const userStore = useUserStore()
  if (!userStore.userInfoLoaded) {
    try {
      await userStore.fetchUserInfo()
    } catch {
      Cookies.remove('token')
      next('/login')
      return
    }
  }

  // 检查角色权限
  if (to.meta.role && to.meta.role !== userStore.role) {
    const redirectPath = userStore.role === 'TEACHER' ? '/teacher' : '/student'
    next(redirectPath)
    return
  }

  next()
})

export default router
