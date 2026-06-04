<template>
  <div class="course-manage">
    <div class="page-header">
      <div>
        <h1 class="page-title">课程管理</h1>
        <p class="page-subtitle">管理所有课程</p>
      </div>
      <el-button type="primary" @click="showAddDialog">
        <el-icon><Plus /></el-icon>
        新增课程
      </el-button>
    </div>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input
        v-model="searchKeyword"
        placeholder="搜索课程名称"
        clearable
        @clear="fetchCourses"
        @keyup.enter="fetchCourses"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>
      <el-button @click="fetchCourses">搜索</el-button>
    </div>

    <!-- 表格 -->
    <div class="table-container">
      <el-table :data="courses" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="name" label="课程名称" min-width="150" />
        <el-table-column prop="description" label="课程描述" show-overflow-tooltip min-width="200" />
        <el-table-column prop="createdAt" label="创建时间" width="180" />
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="showEditDialog(row)">编辑</el-button>
            <el-button type="success" link @click="showStudentDialog(row)">学生管理</el-button>
            <el-button type="danger" link @click="handleDelete(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="[10, 20, 50]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @size-change="fetchCourses"
        @current-change="fetchCourses"
      />
    </div>

    <!-- 新增/编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑课程' : '新增课程'"
      width="500px"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="课程名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入课程名称" />
        </el-form-item>
        <el-form-item label="课程描述" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="请输入课程描述" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitting">确定</el-button>
      </template>
    </el-dialog>

    <!-- 学生管理对话框 -->
    <el-dialog
      v-model="studentDialogVisible"
      :title="currentCourse?.name + ' - 学生管理'"
      width="700px"
    >
      <div class="student-manage">
        <div class="add-student">
          <el-select
            v-model="selectedStudentIds"
            multiple
            filterable
            remote
            reserve-keyword
            placeholder="搜索并添加学生"
            :remote-method="searchStudents"
            :loading="studentSearchLoading"
          >
            <el-option
              v-for="student in studentOptions"
              :key="student.id"
              :label="student.realName + ' (' + student.username + ')'"
              :value="student.id"
            />
          </el-select>
          <el-button type="primary" @click="handleAddStudents" :disabled="selectedStudentIds.length === 0">
            添加选中学生
          </el-button>
        </div>

        <el-table :data="courseStudents" stripe style="margin-top: 16px;">
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="username" label="用户名" width="120" />
          <el-table-column prop="realName" label="姓名" width="120" />
          <el-table-column prop="email" label="邮箱" />
          <el-table-column label="操作" width="100">
            <template #default="{ row }">
              <el-button type="danger" link @click="handleRemoveStudent(row.id)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getCourseList, createCourse, updateCourse, deleteCourse,
  getCourseStudents, addCourseStudents, removeCourseStudent
} from '@/api/course'
import request from '@/utils/request'

const loading = ref(false)
const submitting = ref(false)
const dialogVisible = ref(false)
const studentDialogVisible = ref(false)
const isEdit = ref(false)
const editId = ref(null)

const courses = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

const searchKeyword = ref('')

const formRef = ref(null)

const currentCourse = ref(null)
const courseStudents = ref([])
const studentOptions = ref([])
const selectedStudentIds = ref([])
const studentSearchLoading = ref(false)

const form = reactive({
  name: '',
  description: '',
})

const rules = {
  name: [{ required: true, message: '请输入课程名称', trigger: 'blur' }],
}

const fetchCourses = async () => {
  loading.value = true
  try {
    const res = await getCourseList({
      page: currentPage.value,
      size: pageSize.value,
      keyword: searchKeyword.value,
    })
    courses.value = res.data.records
    total.value = res.data.total
  } catch (error) {
    console.error('获取课程列表失败:', error)
  } finally {
    loading.value = false
  }
}

const showAddDialog = () => {
  isEdit.value = false
  editId.value = null
  dialogVisible.value = true
}

const showEditDialog = (row) => {
  isEdit.value = true
  editId.value = row.id
  form.name = row.name
  form.description = row.description || ''
  dialogVisible.value = true
}

const showStudentDialog = async (row) => {
  currentCourse.value = row
  studentDialogVisible.value = true
  await fetchCourseStudents(row.id)
}

const fetchCourseStudents = async (courseId) => {
  try {
    const res = await getCourseStudents(courseId)
    courseStudents.value = res.data
  } catch (error) {
    console.error('获取学生列表失败:', error)
  }
}

const searchStudents = async (query) => {
  if (!query) return
  studentSearchLoading.value = true
  try {
    const res = await request.get('/users/search', {
      params: { keyword: query, role: 'STUDENT' }
    })
    studentOptions.value = res.data || []
  } catch (error) {
    console.error('搜索学生失败:', error)
  } finally {
    studentSearchLoading.value = false
  }
}

const handleAddStudents = async () => {
  try {
    await addCourseStudents(currentCourse.value.id, selectedStudentIds.value)
    ElMessage.success('添加成功')
    selectedStudentIds.value = []
    await fetchCourseStudents(currentCourse.value.id)
  } catch (error) {
    console.error('添加学生失败:', error)
  }
}

const handleRemoveStudent = (studentId) => {
  ElMessageBox.confirm('确定要移除该学生吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      await removeCourseStudent(currentCourse.value.id, studentId)
      ElMessage.success('移除成功')
      await fetchCourseStudents(currentCourse.value.id)
    } catch (error) {
      console.error('移除学生失败:', error)
    }
  })
}

const resetForm = () => {
  form.name = ''
  form.description = ''
  formRef.value?.resetFields()
}

const handleSubmit = async () => {
  if (!formRef.value) return

  await formRef.value.validate(async (valid) => {
    if (!valid) return

    submitting.value = true
    try {
      if (isEdit.value) {
        await updateCourse(editId.value, form)
        ElMessage.success('更新成功')
      } else {
        await createCourse(form)
        ElMessage.success('创建成功')
      }
      dialogVisible.value = false
      fetchCourses()
    } catch (error) {
      console.error('操作失败:', error)
    } finally {
      submitting.value = false
    }
  })
}

const handleDelete = (id) => {
  ElMessageBox.confirm('确定要删除这课程吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      await deleteCourse(id)
      ElMessage.success('删除成功')
      fetchCourses()
    } catch (error) {
      console.error('删除失败:', error)
    }
  })
}

onMounted(() => {
  fetchCourses()
})
</script>

<style scoped>
.course-manage {
  max-width: 1200px;
}

.search-bar {
  display: flex;
  gap: 12px;
  margin-bottom: 24px;
  flex-wrap: wrap;
}

.search-bar .el-input {
  width: 240px;
}

.student-manage {
  padding: 0;
}

.add-student {
  display: flex;
  gap: 12px;
}

.add-student .el-select {
  flex: 1;
}
</style>
