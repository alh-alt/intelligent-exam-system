<template>
  <div class="login-container">
    <div class="login-bg"></div>

    <div class="login-content">
      <div class="feature-panel">
        <div class="feature-list">
          <div class="feature-item">
            <div class="feature-icon">
              <el-icon :size="28" color="#3b82f6"><Document /></el-icon>
            </div>
            <div class="feature-text">
              <h3>智能组卷</h3>
              <p>支持手动组卷和随机组卷，灵活配置题型与分值</p>
            </div>
          </div>
          <div class="feature-item">
            <div class="feature-icon">
              <el-icon :size="28" color="#8b5cf6"><Monitor /></el-icon>
            </div>
            <div class="feature-text">
              <h3>在线考试</h3>
              <p>在线答题、倒计时、自动交卷，流畅的考试体验</p>
            </div>
          </div>
          <div class="feature-item">
            <div class="feature-icon">
              <el-icon :size="28" color="#06b6d4"><CircleCheck /></el-icon>
            </div>
            <div class="feature-text">
              <h3>智能批改</h3>
              <p>客观题自动批改，主观题教师手动评分</p>
            </div>
          </div>
        </div>
      </div>

      <div class="login-panel">
        <div class="login-card">
          <h1 class="login-title">{{ isRegister ? '创建账号' : '在线考试系统' }}</h1>

          <!-- 登录表单 -->
          <template v-if="!isRegister">
            <el-form
              ref="loginFormRef"
              :model="loginForm"
              :rules="loginRules"
              class="login-form"
              @keyup.enter="handleLogin"
            >
              <el-form-item prop="username">
                <el-input
                  v-model="loginForm.username"
                  placeholder="请输入用户名"
                  size="large"
                  :prefix-icon="User"
                />
              </el-form-item>
              <el-form-item prop="password">
                <el-input
                  v-model="loginForm.password"
                  type="password"
                  placeholder="请输入密码"
                  size="large"
                  :prefix-icon="Lock"
                  show-password
                />
              </el-form-item>
              <el-form-item>
                <el-button
                  type="primary"
                  size="large"
                  class="submit-btn"
                  :loading="loading"
                  @click="handleLogin"
                >
                  立即体验
                </el-button>
              </el-form-item>
            </el-form>
            <div class="form-footer">
              <span class="footer-text">还没有账号？</span>
              <a href="javascript:;" class="footer-link" @click="switchToRegister">立即注册</a>
            </div>
          </template>

          <!-- 注册表单 -->
          <template v-else>
            <el-form
              ref="registerFormRef"
              :model="registerForm"
              :rules="registerRules"
              class="login-form"
              @keyup.enter="handleRegister"
            >
              <el-form-item prop="username">
                <el-input
                  v-model="registerForm.username"
                  placeholder="请输入用户名"
                  size="large"
                  :prefix-icon="User"
                />
              </el-form-item>
              <el-form-item prop="realName">
                <el-input
                  v-model="registerForm.realName"
                  placeholder="请输入真实姓名"
                  size="large"
                />
              </el-form-item>
              <el-form-item prop="password">
                <el-input
                  v-model="registerForm.password"
                  type="password"
                  placeholder="请输入密码（至少6位）"
                  size="large"
                  :prefix-icon="Lock"
                  show-password
                />
              </el-form-item>
              <el-form-item prop="confirmPassword">
                <el-input
                  v-model="registerForm.confirmPassword"
                  type="password"
                  placeholder="请确认密码"
                  size="large"
                  :prefix-icon="Lock"
                  show-password
                />
              </el-form-item>
              <el-form-item prop="role">
                <el-radio-group v-model="registerForm.role" class="role-group">
                  <el-radio value="STUDENT" size="large">学生</el-radio>
                  <el-radio value="TEACHER" size="large">教师</el-radio>
                </el-radio-group>
              </el-form-item>
              <el-form-item>
                <el-button
                  type="primary"
                  size="large"
                  class="submit-btn"
                  :loading="registerLoading"
                  @click="handleRegister"
                >
                  注册
                </el-button>
              </el-form-item>
            </el-form>
            <div class="form-footer">
              <span class="footer-text">已有账号？</span>
              <a href="javascript:;" class="footer-link" @click="switchToLogin">去登录</a>
            </div>
          </template>

          <div class="demo-section" v-if="!isRegister">
            <p class="demo-title">演示账号</p>
            <div class="demo-list">
              <el-tag class="demo-tag" @click="fillDemo('teacher1', '123456')">
                教师端: teacher1
              </el-tag>
              <el-tag class="demo-tag" type="success" @click="fillDemo('student1', '123456')">
                学生端: student1
              </el-tag>
            </div>
            <p class="demo-hint">密码均为: 123456</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { User, Lock } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import request from '@/utils/request'

const router = useRouter()
const userStore = useUserStore()
const loginFormRef = ref(null)
const registerFormRef = ref(null)
const loading = ref(false)
const registerLoading = ref(false)
const isRegister = ref(false)

const loginForm = reactive({
  username: '',
  password: '',
})

const loginRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于6位', trigger: 'blur' },
  ],
}

const registerForm = reactive({
  username: '',
  realName: '',
  password: '',
  confirmPassword: '',
  role: 'STUDENT',
})

const validateConfirmPassword = (rule, value, callback) => {
  if (value !== registerForm.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const registerRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, message: '用户名至少3位', trigger: 'blur' },
  ],
  realName: [
    { required: true, message: '请输入真实姓名', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少6位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' },
  ],
  role: [
    { required: true, message: '请选择角色', trigger: 'change' },
  ],
}

const fillDemo = (username, password) => {
  loginForm.username = username
  loginForm.password = password
}

const switchToRegister = () => {
  isRegister.value = true
  registerForm.username = ''
  registerForm.realName = ''
  registerForm.password = ''
  registerForm.confirmPassword = ''
  registerForm.role = 'STUDENT'
}

const switchToLogin = () => {
  isRegister.value = false
  loginForm.username = ''
  loginForm.password = ''
}

const handleLogin = async () => {
  if (!loginFormRef.value) return
  await loginFormRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      const res = await userStore.login(loginForm)
      ElMessage.success('登录成功')
      const role = res.data.user.role
      if (role === 'TEACHER') {
        router.push('/teacher')
      } else {
        router.push('/student')
      }
    } catch (error) {
      console.error('登录失败:', error)
    } finally {
      loading.value = false
    }
  })
}

const handleRegister = async () => {
  if (!registerFormRef.value) return
  await registerFormRef.value.validate(async (valid) => {
    if (!valid) return
    registerLoading.value = true
    try {
      await request.post('/auth/register', {
        username: registerForm.username,
        realName: registerForm.realName,
        password: registerForm.password,
        role: registerForm.role,
      })
      ElMessage.success('注册成功，请登录')
      switchToLogin()
    } catch (error) {
      console.error('注册失败:', error)
    } finally {
      registerLoading.value = false
    }
  })
}
</script>

<style scoped>
.login-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
  background: #f0f4f8;
}

.login-bg {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: linear-gradient(135deg, #e8f4fd 0%, #f0e6ff 50%, #fef3e6 100%);
  z-index: 0;
}

.login-bg::before {
  content: '';
  position: absolute;
  top: -50%;
  right: -20%;
  width: 800px;
  height: 800px;
  background: radial-gradient(circle, rgba(59, 130, 246, 0.08) 0%, transparent 70%);
  border-radius: 50%;
}

.login-bg::after {
  content: '';
  position: absolute;
  bottom: -30%;
  left: -10%;
  width: 600px;
  height: 600px;
  background: radial-gradient(circle, rgba(139, 92, 246, 0.06) 0%, transparent 70%);
  border-radius: 50%;
}

.login-content {
  display: flex;
  width: 900px;
  min-height: 560px;
  background: white;
  border-radius: 20px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.1);
  overflow: hidden;
  position: relative;
  z-index: 1;
}

.feature-panel {
  flex: 1;
  padding: 48px 40px;
  display: flex;
  align-items: center;
  background: linear-gradient(135deg, #f8faff 0%, #f0f4ff 100%);
  border-right: 1px solid #eef2f7;
}

.feature-list {
  display: flex;
  flex-direction: column;
  gap: 32px;
}

.feature-item {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.feature-icon {
  width: 52px;
  height: 52px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: white;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
  flex-shrink: 0;
}

.feature-text h3 {
  font-size: 16px;
  font-weight: 600;
  color: #1e293b;
  margin: 0 0 6px 0;
}

.feature-text p {
  font-size: 13px;
  color: #94a3b8;
  margin: 0;
  line-height: 1.5;
}

.login-panel {
  width: 380px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 40px;
}

.login-card {
  width: 100%;
}

.login-title {
  font-size: 24px;
  font-weight: 700;
  color: #1e293b;
  text-align: center;
  margin: 0 0 28px 0;
}

.login-form {
  margin-bottom: 16px;
}

.login-form :deep(.el-input__wrapper) {
  border-radius: 10px;
  padding: 4px 14px;
  box-shadow: 0 0 0 1px #e2e8f0 inset;
  height: 44px;
}

.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #cbd5e1 inset;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 2px #3b82f6 inset;
}

.submit-btn {
  width: 100%;
  height: 44px;
  border-radius: 10px;
  font-size: 15px;
  font-weight: 600;
  margin-top: 4px;
}

.role-group {
  display: flex;
  gap: 24px;
  justify-content: center;
  width: 100%;
}

.form-footer {
  text-align: center;
  margin-bottom: 20px;
}

.footer-text {
  font-size: 13px;
  color: #94a3b8;
}

.footer-link {
  font-size: 13px;
  color: #3b82f6;
  text-decoration: none;
  font-weight: 500;
}

.footer-link:hover {
  color: #2563eb;
}

.demo-section {
  border-top: 1px solid #f1f5f9;
  padding-top: 20px;
  text-align: center;
}

.demo-title {
  font-size: 12px;
  color: #94a3b8;
  margin: 0 0 10px 0;
}

.demo-list {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-bottom: 8px;
}

.demo-tag {
  cursor: pointer;
  transition: all 0.2s ease;
  font-size: 12px;
}

.demo-tag:hover {
  transform: scale(1.05);
}

.demo-hint {
  font-size: 11px;
  color: #cbd5e1;
  margin: 0;
}

@media (max-width: 768px) {
  .login-content {
    flex-direction: column;
    width: calc(100% - 32px);
    min-height: auto;
    margin: 16px;
  }

  .feature-panel {
    padding: 32px 24px;
    border-right: none;
    border-bottom: 1px solid #eef2f7;
  }

  .login-panel {
    width: 100%;
    padding: 32px 24px;
  }
}
</style>
