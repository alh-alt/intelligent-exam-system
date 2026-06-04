<template>
  <div class="student-layout">
    <!-- 顶部导航 -->
    <header class="header">
      <div class="header-left">
        <div class="logo">
          <el-icon :size="28" color="#06b6d4"><Monitor /></el-icon>
          <span class="logo-text">在线考试系统</span>
        </div>

        <nav class="nav-menu">
          <router-link to="/student/dashboard" class="nav-item" :class="{ active: isActive('/student/dashboard') }">
            <el-icon><HomeFilled /></el-icon>
            <span>学习概览</span>
          </router-link>
          <router-link to="/student/courses" class="nav-item" :class="{ active: isActive('/student/courses') }">
            <el-icon><Reading /></el-icon>
            <span>我的课程</span>
          </router-link>
          <router-link to="/student/exams" class="nav-item" :class="{ active: isActive('/student/exams') }">
            <el-icon><Tickets /></el-icon>
            <span>在线考试</span>
          </router-link>
          <router-link to="/student/scores" class="nav-item" :class="{ active: isActive('/student/scores') }">
            <el-icon><TrendCharts /></el-icon>
            <span>我的成绩</span>
          </router-link>
          <router-link to="/student/wrong-questions" class="nav-item" :class="{ active: isActive('/student/wrong-questions') }">
            <el-icon><Notebook /></el-icon>
            <span>错题本</span>
          </router-link>
          <router-link to="/student/ai-assistant" class="nav-item" :class="{ active: isActive('/student/ai-assistant') }">
            <el-icon><ChatDotRound /></el-icon>
            <span>AI助手</span>
          </router-link>
        </nav>
      </div>

      <div class="header-right">
        <el-dropdown trigger="click" @command="handleCommand">
          <div class="user-info">
            <el-avatar :size="32" class="user-avatar">
              {{ userStore.realName?.charAt(0) || 'S' }}
            </el-avatar>
            <span class="user-name">{{ userStore.realName || '学生' }}</span>
            <el-icon><ArrowDown /></el-icon>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">
                <el-icon><User /></el-icon>个人中心
              </el-dropdown-item>
              <el-dropdown-item divided command="logout">
                <el-icon><SwitchButton /></el-icon>退出登录
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </header>

    <!-- 页面内容 -->
    <main class="main-content" :class="{ 'full-screen': isFullScreen }">
      <router-view v-slot="{ Component }">
        <transition name="fade" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { ElMessageBox } from 'element-plus'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const isFullScreen = computed(() => route.meta.hideMenu)

const isActive = (path) => {
  return route.path.startsWith(path)
}

const handleCommand = (command) => {
  if (command === 'logout') {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    }).then(() => {
      userStore.logout()
      router.push('/login')
    })
  }
}
</script>

<style scoped>
.student-layout {
  min-height: 100vh;
  background-color: var(--gray-50);
}

.header {
  height: 64px;
  background: white;
  border-bottom: 1px solid var(--gray-100);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 32px;
  position: sticky;
  top: 0;
  z-index: 100;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 48px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 12px;
}

.logo-text {
  font-size: 18px;
  font-weight: 600;
  color: var(--gray-800);
}

.nav-menu {
  display: flex;
  align-items: center;
  gap: 8px;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border-radius: var(--radius-md);
  color: var(--gray-600);
  font-size: var(--text-sm);
  font-weight: 500;
  text-decoration: none;
  transition: all var(--transition-fast);
}

.nav-item:hover {
  background-color: var(--gray-50);
  color: var(--gray-800);
}

.nav-item.active {
  background-color: rgba(6, 182, 212, 0.1);
  color: var(--student-500);
}

.header-right {
  display: flex;
  align-items: center;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: var(--radius-md);
  transition: background-color var(--transition-fast);
}

.user-info:hover {
  background-color: var(--gray-50);
}

.user-avatar {
  background-color: var(--student-500);
  color: white;
  font-weight: 600;
}

.user-name {
  font-size: var(--text-sm);
  color: var(--gray-700);
}

.main-content {
  padding: 24px 32px;
  max-width: 1400px;
  margin: 0 auto;
}

.main-content.full-screen {
  padding: 0;
  max-width: 100%;
}

/* 页面切换动画 */
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
