<template>
  <div class="question-manage">
    <div class="page-header">
      <div>
        <h1 class="page-title">题库管理</h1>
        <p class="page-subtitle">管理题库中的所有题目</p>
      </div>
      <div class="header-actions">
        <el-button type="warning" @click="showBatchAIDialog">
          <el-icon><MagicStick /></el-icon>
          批量AI出题
        </el-button>
        <el-button @click="showAIDialog">
          <el-icon><MagicStick /></el-icon>
          AI 出题
        </el-button>
        <el-button @click="importVisible = true">
          <el-icon><Upload /></el-icon>
          批量导入
        </el-button>
        <el-button type="primary" @click="showAddDialog">
          <el-icon><Plus /></el-icon>
          新增题目
        </el-button>
      </div>
    </div>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input
        v-model="searchKeyword"
        placeholder="搜索题目内容"
        clearable
        @clear="fetchQuestions"
        @keyup.enter="fetchQuestions"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>
      <el-select v-model="searchType" placeholder="题型" clearable @change="fetchQuestions">
        <el-option label="单选题" value="SINGLE" />
        <el-option label="多选题" value="MULTIPLE" />
        <el-option label="判断题" value="JUDGE" />
        <el-option label="填空题" value="FILL" />
        <el-option label="简答题" value="SHORT_ANSWER" />
      </el-select>
      <el-select v-model="searchDifficulty" placeholder="难度" clearable @change="fetchQuestions">
        <el-option label="简单" value="EASY" />
        <el-option label="中等" value="MEDIUM" />
        <el-option label="困难" value="HARD" />
      </el-select>
      <el-button @click="fetchQuestions">搜索</el-button>
    </div>

    <!-- 表格 -->
    <div class="table-container">
      <el-table :data="questions" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="content" label="题干" show-overflow-tooltip min-width="200" />
        <el-table-column prop="type" label="题型" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ typeMap[row.type] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="difficulty" label="难度" width="100">
          <template #default="{ row }">
            <el-tag :type="difficultyTag[row.difficulty]" size="small">
              {{ difficultyMap[row.difficulty] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="score" label="分值" width="80" />
        <el-table-column prop="answer" label="答案" width="120" show-overflow-tooltip />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="showEditDialog(row)">编辑</el-button>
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
        @size-change="fetchQuestions"
        @current-change="fetchQuestions"
      />
    </div>

    <!-- 新增/编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑题目' : '新增题目'"
      width="700px"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="题型" prop="type">
          <el-select v-model="form.type" placeholder="请选择题型" @change="handleTypeChange">
            <el-option label="单选题" value="SINGLE" />
            <el-option label="多选题" value="MULTIPLE" />
            <el-option label="判断题" value="JUDGE" />
            <el-option label="填空题" value="FILL" />
            <el-option label="简答题" value="SHORT_ANSWER" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度" prop="difficulty">
          <el-select v-model="form.difficulty" placeholder="请选择难度">
            <el-option label="简单" value="EASY" />
            <el-option label="中等" value="MEDIUM" />
            <el-option label="困难" value="HARD" />
          </el-select>
        </el-form-item>
        <el-form-item label="题干" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="3" placeholder="请输入题干内容" />
        </el-form-item>
        <el-form-item label="选项" v-if="showOptions">
          <div class="options-list">
            <div v-for="(option, index) in form.options" :key="index" class="option-item">
              <span class="option-label">{{ String.fromCharCode(65 + index) }}.</span>
              <el-input v-model="form.options[index]" placeholder="请输入选项内容" />
              <el-button
                v-if="form.options.length > 2"
                type="danger"
                link
                @click="removeOption(index)"
              >
                删除
              </el-button>
            </div>
            <el-button v-if="form.options.length < 6" type="primary" link @click="addOption">
              + 添加选项
            </el-button>
          </div>
        </el-form-item>
        <el-form-item label="答案" prop="answer">
          <el-input v-model="form.answer" :placeholder="answerPlaceholder" />
        </el-form-item>
        <el-form-item label="解析">
          <el-input v-model="form.analysis" type="textarea" :rows="2" placeholder="请输入解析（选填）" />
        </el-form-item>
        <el-form-item label="分值" prop="score">
          <el-input-number v-model="form.score" :min="1" :max="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitting">确定</el-button>
      </template>
    </el-dialog>

    <!-- 批量 AI 出题对话框 -->
    <el-dialog
      v-model="batchAiVisible"
      title="批量 AI 出题 — 一键扩充题库"
      width="650px"
      @closed="resetBatchAI"
    >
      <div class="batch-ai-body">
        <div class="batch-ai-intro">
          <el-icon :size="20" color="#f59e0b"><MagicStick /></el-icon>
          <span>输入课程名称，AI 将自动生成包含单选题、多选题、判断题、简答题的完整题目组合</span>
        </div>

        <el-form ref="batchAiFormRef" :model="batchAiForm" :rules="batchAiRules" label-width="100px">
          <el-form-item label="课程名称" prop="courseName">
            <el-input
              v-model="batchAiForm.courseName"
              placeholder="例如：Java程序设计、数据结构、计算机网络..."
              size="large"
            />
          </el-form-item>
          <el-form-item label="生成数量">
            <el-slider v-model="batchAiForm.count" :min="5" :max="30" :step="5" show-stops show-input />
          </el-form-item>
          <el-form-item label="题型配比">
            <div class="type-ratio-info">
              <el-tag size="small" type="primary">单选 ~{{ Math.round(batchAiForm.count * 0.4) }}道</el-tag>
              <el-tag size="small" type="success">多选 ~{{ Math.round(batchAiForm.count * 0.15) }}道</el-tag>
              <el-tag size="small" type="warning">判断 ~{{ Math.round(batchAiForm.count * 0.25) }}道</el-tag>
              <el-tag size="small" type="danger">简答 ~{{ batchAiForm.count - Math.round(batchAiForm.count * 0.4) - Math.round(batchAiForm.count * 0.15) - Math.round(batchAiForm.count * 0.25) }}道</el-tag>
            </div>
            <span class="type-ratio-hint">难度按 简单:中等:困难 ≈ 3:3:2 自动分配</span>
          </el-form-item>
        </el-form>

        <!-- 生成进度 -->
        <div v-if="batchAiGenerating" class="batch-ai-progress">
          <el-progress :percentage="100" :indeterminate="true" :duration="2" />
          <p>AI 正在逐题生成中，请耐心等待...</p>
          <p class="progress-hint">生成 {{ batchAiForm.count }} 道题目预计需要 {{ Math.ceil(batchAiForm.count * 3) }} 秒</p>
        </div>

        <!-- 生成结果 -->
        <div v-if="batchAiResult" class="batch-ai-result">
          <el-alert
            :title="`✅ 成功生成 ${batchAiResult.successCount} 道题目！`"
            :type="batchAiResult.failCount > 0 ? 'warning' : 'success'"
            :closable="false"
            show-icon
          />
          <div class="batch-result-list" v-if="batchAiResult.generatedQuestions?.length">
            <div
              v-for="(q, i) in batchAiResult.generatedQuestions"
              :key="i"
              class="batch-result-item"
            >
              <div class="br-header">
                <el-tag :type="getTypeTag(q.type)" size="small">{{ typeMap[q.type] }}</el-tag>
                <el-tag :type="difficultyTag[q.difficulty]" size="small">{{ difficultyMap[q.difficulty] }}</el-tag>
                <span class="br-score">{{ q.score }}分</span>
              </div>
              <p class="br-content">{{ q.content }}</p>
            </div>
          </div>
        </div>
      </div>

      <template #footer>
        <el-button @click="batchAiVisible = false">{{ batchAiResult ? '关闭' : '取消' }}</el-button>
        <el-button
          v-if="!batchAiResult"
          type="warning"
          @click="handleBatchAISubmit"
          :loading="batchAiGenerating"
        >
          <el-icon><MagicStick /></el-icon>
          开始批量生成
        </el-button>
        <el-button
          v-else
          type="primary"
          @click="batchAiVisible = false; fetchQuestions()"
        >
          完成，刷新列表
        </el-button>
      </template>
    </el-dialog>

    <!-- AI 出题对话框 -->
    <el-dialog v-model="aiVisible" title="AI 智能出题" width="600px">
      <el-form label-width="80px">
        <el-form-item label="主题">
          <el-input v-model="aiForm.topic" placeholder="例如：Java继承与多态、计算机网络基础..." />
        </el-form-item>
        <el-form-item label="题型">
          <el-select v-model="aiForm.type" style="width: 100%">
            <el-option label="单选题" value="SINGLE" />
            <el-option label="多选题" value="MULTIPLE" />
            <el-option label="判断题" value="JUDGE" />
            <el-option label="填空题" value="FILL" />
            <el-option label="简答题" value="SHORT_ANSWER" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="aiForm.difficulty" style="width: 100%">
            <el-option label="简单" value="EASY" />
            <el-option label="中等" value="MEDIUM" />
            <el-option label="困难" value="HARD" />
          </el-select>
        </el-form-item>
      </el-form>

      <!-- AI 生成结果 -->
      <div v-if="aiResult" class="ai-result-card">
        <div class="ai-result-header">
          <el-icon :size="18"><MagicStick /></el-icon>
          <span>AI 生成题目</span>
        </div>
        <div class="ai-result-item">
          <span class="ai-r-label">题干</span>
          <p>{{ aiResult.content }}</p>
        </div>
        <div class="ai-result-item" v-if="aiResult.options?.length">
          <span class="ai-r-label">选项</span>
          <p v-for="(opt, i) in aiResult.options" :key="i">{{ opt }}</p>
        </div>
        <div class="ai-result-item">
          <span class="ai-r-label">答案</span>
          <p class="ai-r-answer">{{ aiResult.answer }}</p>
        </div>
        <div class="ai-result-item">
          <span class="ai-r-label">解析</span>
          <p>{{ aiResult.analysis }}</p>
        </div>
      </div>

      <template #footer>
        <el-button @click="aiVisible = false">取消</el-button>
        <el-button type="primary" @click="aiGenerate" :loading="aiGenerating">生成题目</el-button>
        <el-button v-if="aiResult?.content" type="success" @click="useAIGenerated">填入表单</el-button>
      </template>
    </el-dialog>

    <!-- 批量导入对话框 -->
    <el-dialog v-model="importVisible" title="批量导入题目" width="800px" @closed="resetImport">
      <el-steps :active="importStep" finish-status="success" align-center style="margin-bottom: 24px;">
        <el-step title="上传文件" />
        <el-step title="预览确认" />
        <el-step title="导入完成" />
      </el-steps>

      <!-- Step 1: 上传文件 -->
      <div v-if="importStep === 0" class="import-step">
        <div class="upload-area">
          <el-upload
            ref="uploadRef"
            drag
            :auto-upload="false"
            :limit="1"
            accept=".xlsx,.xls"
            :on-change="handleFileChange"
            :on-exceed="handleExceed"
          >
            <el-icon class="el-icon--upload" :size="48" color="#c0c4cc"><UploadFilled /></el-icon>
            <div class="el-upload__text">
              将文件拖到此处，或<em>点击上传</em>
            </div>
            <template #tip>
              <div class="el-upload__tip">
                仅支持 .xlsx / .xls 格式，文件大小不超过 10MB
              </div>
            </template>
          </el-upload>
        </div>
        <div class="template-link">
          <el-button type="primary" link @click="handleDownloadTemplate">
            <el-icon><Download /></el-icon>
            下载导入模板
          </el-button>
        </div>
      </div>

      <!-- Step 2: 预览确认 -->
      <div v-if="importStep === 1" class="import-step">
        <div class="preview-summary">
          <span>共 <b>{{ previewData.totalRows }}</b> 条</span>
          <span class="success-text">成功 <b>{{ previewData.validCount }}</b> 条</span>
          <span v-if="previewData.errorCount > 0" class="error-text">
            失败 <b>{{ previewData.errorCount }}</b> 条
          </span>
        </div>
        <el-table :data="previewData.rows" stripe size="small" max-height="400" style="margin-top: 12px;">
          <el-table-column prop="rowNum" label="行号" width="60" />
          <el-table-column prop="type" label="题型" width="100">
            <template #default="{ row }">
              <el-tag size="small" v-if="row.type">{{ typeMap[row.type] || row.type }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="content" label="题干" show-overflow-tooltip min-width="180" />
          <el-table-column prop="answer" label="答案" width="100" />
          <el-table-column prop="score" label="分值" width="60" />
          <el-table-column label="状态" width="80">
            <template #default="{ row }">
              <el-tag v-if="row.valid" type="success" size="small">通过</el-tag>
              <el-tag v-else type="danger" size="small">错误</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="错误原因" min-width="200">
            <template #default="{ row }">
              <span v-if="row.errors && row.errors.length" class="error-msg">
                {{ row.errors.join('；') }}
              </span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- Step 3: 完成 -->
      <div v-if="importStep === 2" class="import-step import-result">
        <el-icon :size="64" color="#67c23a"><CircleCheck /></el-icon>
        <h3>导入完成</h3>
        <p>成功导入 <b>{{ importedCount }}</b> 道题目</p>
      </div>

      <template #footer>
        <template v-if="importStep === 0">
          <el-button @click="importVisible = false">取消</el-button>
          <el-button type="primary" @click="handleUploadPreview" :loading="previewLoading" :disabled="!uploadFile">
            下一步
          </el-button>
        </template>
        <template v-else-if="importStep === 1">
          <el-button @click="importStep = 0">上一步</el-button>
          <el-button type="primary" @click="handleConfirmImport" :loading="importing" :disabled="previewData.errorCount > 0">
            确认导入
          </el-button>
        </template>
        <template v-else>
          <el-button type="primary" @click="importVisible = false">完成</el-button>
        </template>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import {
  getQuestionList,
  createQuestion,
  updateQuestion,
  deleteQuestion,
  downloadTemplate,
  previewImport,
  confirmImport,
} from '@/api/question'
import { aiBatchGenerateQuestions } from '@/api/common'

const loading = ref(false)
const submitting = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const editId = ref(null)

const questions = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

const searchKeyword = ref('')
const searchType = ref('')
const searchDifficulty = ref('')

const formRef = ref(null)

// ========== 批量导入相关 ==========
// AI 出题
const aiVisible = ref(false)
const aiGenerating = ref(false)
const aiResult = ref(null)
const aiForm = ref({ topic: '', type: 'SINGLE', difficulty: 'MEDIUM' })

// 批量AI出题
const batchAiVisible = ref(false)
const batchAiGenerating = ref(false)
const batchAiResult = ref(null)
const batchAiFormRef = ref(null)
const batchAiForm = reactive({
  courseName: '',
  count: 10,
})
const batchAiRules = {
  courseName: [{ required: true, message: '请输入课程名称', trigger: 'blur' }],
}

const showBatchAIDialog = () => {
  batchAiResult.value = null
  batchAiForm.courseName = ''
  batchAiForm.count = 10
  batchAiVisible.value = true
}

const resetBatchAI = () => {
  batchAiResult.value = null
  batchAiForm.courseName = ''
  batchAiForm.count = 10
  batchAiFormRef.value?.resetFields()
}

const handleBatchAISubmit = async () => {
  if (!batchAiFormRef.value) return
  await batchAiFormRef.value.validate(async (valid) => {
    if (!valid) return
    batchAiGenerating.value = true
    batchAiResult.value = null
    try {
      const res = await aiBatchGenerateQuestions({
        courseName: batchAiForm.courseName,
        count: String(batchAiForm.count),
      })
      batchAiResult.value = res.data
      ElMessage.success(res.message || '批量出题完成！')
    } catch (e) {
      console.error('批量AI出题失败:', e)
      ElMessage.error('批量出题失败，请稍后重试')
    } finally {
      batchAiGenerating.value = false
    }
  })
}

const getTypeTag = (type) => {
  const map = { SINGLE: 'primary', MULTIPLE: 'success', JUDGE: 'warning', FILL: 'info', SHORT_ANSWER: 'danger' }
  return map[type] || 'info'
}

const showAIDialog = () => {
  aiResult.value = null
  aiForm.value = { topic: '', type: 'SINGLE', difficulty: 'MEDIUM' }
  aiVisible.value = true
}

const aiGenerate = async () => {
  if (!aiForm.value.topic.trim()) {
    ElMessage.warning('请输入出题主题')
    return
  }
  aiGenerating.value = true
  try {
    const res = await request.post('/ai/generate-question', aiForm.value)
    aiResult.value = res.data
    ElMessage.success('题目生成成功')
  } catch (error) {
    console.error('AI 出题失败:', error)
    ElMessage.error('AI 出题失败')
  } finally {
    aiGenerating.value = false
  }
}

const useAIGenerated = () => {
  if (!aiResult.value?.content) return
  isEdit.value = false
  Object.assign(form, {
    type: aiResult.value.type || 'SINGLE',
    difficulty: aiResult.value.difficulty || 'MEDIUM',
    content: aiResult.value.content || '',
    options: aiResult.value.options?.length ? [...aiResult.value.options] : ['', '', '', ''],
    answer: aiResult.value.answer || '',
    analysis: aiResult.value.analysis || '',
    score: 5,
  })
  aiVisible.value = false
  dialogVisible.value = true
}

const importVisible = ref(false)
const importStep = ref(0)
const uploadRef = ref(null)
const uploadFile = ref(null)
const previewLoading = ref(false)
const importing = ref(false)
const importedCount = ref(0)
const previewData = reactive({
  totalRows: 0,
  validCount: 0,
  errorCount: 0,
  rows: [],
})

const typeMap = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  JUDGE: '判断题',
  FILL: '填空题',
  SHORT_ANSWER: '简答题',
}

const difficultyMap = {
  EASY: '简单',
  MEDIUM: '中等',
  HARD: '困难',
}

const difficultyTag = {
  EASY: 'success',
  MEDIUM: 'warning',
  HARD: 'danger',
}

const form = reactive({
  type: '',
  difficulty: '',
  content: '',
  options: ['', ''],
  answer: '',
  analysis: '',
  score: 5,
})

const rules = {
  type: [{ required: true, message: '请选择题型', trigger: 'change' }],
  difficulty: [{ required: true, message: '请选择难度', trigger: 'change' }],
  content: [{ required: true, message: '请输入题干', trigger: 'blur' }],
  answer: [{ required: true, message: '请输入答案', trigger: 'blur' }],
  score: [{ required: true, message: '请输入分值', trigger: 'change' }],
}

const showOptions = computed(() => {
  return ['SINGLE', 'MULTIPLE'].includes(form.type)
})

const answerPlaceholder = computed(() => {
  if (form.type === 'JUDGE') return '请输入"正确"或"错误"'
  if (form.type === 'FILL') return '请输入填空答案'
  if (form.type === 'SHORT_ANSWER') return '请输入简答要点'
  if (form.type === 'SINGLE') return '请输入正确选项，如: A'
  if (form.type === 'MULTIPLE') return '请输入正确选项，如: AC'
  return '请输入答案'
})

const fetchQuestions = async () => {
  loading.value = true
  try {
    const res = await getQuestionList({
      page: currentPage.value,
      size: pageSize.value,
      type: searchType.value,
      difficulty: searchDifficulty.value,
      keyword: searchKeyword.value,
    })
    questions.value = res.data.records
    total.value = res.data.total
  } catch (error) {
    console.error('获取题目列表失败:', error)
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
  Object.assign(form, {
    type: row.type,
    difficulty: row.difficulty,
    content: row.content,
    options: row.options || ['', ''],
    answer: row.answer,
    analysis: row.analysis || '',
    score: row.score,
  })
  dialogVisible.value = true
}

const handleTypeChange = () => {
  if (!showOptions.value) {
    form.options = []
  } else if (form.options.length < 2) {
    form.options = ['', '']
  }
}

const addOption = () => {
  form.options.push('')
}

const removeOption = (index) => {
  form.options.splice(index, 1)
}

const resetForm = () => {
  form.type = ''
  form.difficulty = ''
  form.content = ''
  form.options = ['', '']
  form.answer = ''
  form.analysis = ''
  form.score = 5
  formRef.value?.resetFields()
}

const handleSubmit = async () => {
  if (!formRef.value) return

  await formRef.value.validate(async (valid) => {
    if (!valid) return

    submitting.value = true
    try {
      const data = { ...form }
      if (!showOptions.value) {
        data.options = null
      }

      if (isEdit.value) {
        await updateQuestion(editId.value, data)
        ElMessage.success('更新成功')
      } else {
        await createQuestion(data)
        ElMessage.success('创建成功')
      }

      dialogVisible.value = false
      fetchQuestions()
    } catch (error) {
      console.error('操作失败:', error)
    } finally {
      submitting.value = false
    }
  })
}

const handleDelete = (id) => {
  ElMessageBox.confirm('确定要删除这道题目吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      await deleteQuestion(id)
      ElMessage.success('删除成功')
      fetchQuestions()
    } catch (error) {
      console.error('删除失败:', error)
    }
  })
}

// ========== 批量导入方法 ==========

const handleDownloadTemplate = async () => {
  try {
    const response = await downloadTemplate()
    const blob = new Blob([response.data], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = '题目导入模板.xlsx'
    link.click()
    window.URL.revokeObjectURL(url)
  } catch (error) {
    console.error('下载模板失败:', error)
    ElMessage.error('下载模板失败')
  }
}

const handleFileChange = (file) => {
  uploadFile.value = file.raw
}

const handleExceed = () => {
  ElMessage.warning('只能上传一个文件，请先移除已选文件')
}

const handleUploadPreview = async () => {
  if (!uploadFile.value) {
    ElMessage.warning('请先选择文件')
    return
  }

  if (uploadFile.value.size > 10 * 1024 * 1024) {
    ElMessage.warning('文件大小不能超过 10MB')
    return
  }

  previewLoading.value = true
  try {
    const res = await previewImport(uploadFile.value)
    Object.assign(previewData, res)
    importStep.value = 1
  } catch (error) {
    console.error('预览失败:', error)
    ElMessage.error('文件解析失败，请检查格式')
  } finally {
    previewLoading.value = false
  }
}

const handleConfirmImport = async () => {
  importing.value = true
  try {
    const validRows = previewData.rows.filter((r) => r.valid)
    const res = await confirmImport(validRows)
    importedCount.value = res.importedCount || validRows.length
    importStep.value = 2
    ElMessage.success(`成功导入 ${importedCount.value} 道题目`)
    fetchQuestions()
  } catch (error) {
    console.error('导入失败:', error)
    ElMessage.error('导入失败')
  } finally {
    importing.value = false
  }
}

const resetImport = () => {
  importStep.value = 0
  uploadFile.value = null
  previewLoading.value = false
  importing.value = false
  importedCount.value = 0
  Object.assign(previewData, { totalRows: 0, validCount: 0, errorCount: 0, rows: [] })
  if (uploadRef.value) {
    uploadRef.value.clearFiles()
  }
}

onMounted(() => {
  fetchQuestions()
})
</script>

<style scoped>
.question-manage {
  max-width: 1200px;
}

.header-actions {
  display: flex;
  gap: 12px;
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

.options-list {
  width: 100%;
}

.option-item {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.option-label {
  font-weight: 500;
  color: var(--gray-600);
  width: 24px;
}

.option-item .el-input {
  flex: 1;
}

/* 批量导入样式 */
.import-step {
  min-height: 200px;
}

.upload-area {
  display: flex;
  justify-content: center;
}

.upload-area :deep(.el-upload-dragger) {
  width: 400px;
  padding: 32px;
}

.template-link {
  text-align: center;
  margin-top: 16px;
}

.preview-summary {
  display: flex;
  gap: 24px;
  font-size: 14px;
  color: #606266;
}

.success-text {
  color: #67c23a;
}

.error-text {
  color: #f56c6c;
}

.error-msg {
  color: #f56c6c;
  font-size: 12px;
}

.import-result {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
}

.import-result h3 {
  margin: 0;
  color: #303133;
}

.import-result p {
  margin: 0;
  color: #606266;
}

/* 批量AI出题 */
.batch-ai-body {
  padding: 4px 0;
}
.batch-ai-intro {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 14px 16px;
  background: linear-gradient(135deg, #fffbeb, #fef3c7);
  border-radius: 10px;
  border: 1px solid #fde68a;
  margin-bottom: 24px;
  font-size: 14px;
  color: #92400e;
  line-height: 1.6;
}
.batch-ai-intro .el-icon {
  flex-shrink: 0;
  margin-top: 1px;
}
.type-ratio-info {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.type-ratio-hint {
  display: block;
  margin-top: 8px;
  font-size: 12px;
  color: var(--gray-400);
}
.batch-ai-progress {
  text-align: center;
  padding: 24px 0;
}
.batch-ai-progress p {
  margin: 12px 0 0 0;
  font-size: 14px;
  color: var(--gray-500);
}
.progress-hint {
  font-size: 12px !important;
  color: var(--gray-400) !important;
}
.batch-ai-result {
  margin-top: 20px;
}
.batch-result-list {
  margin-top: 16px;
  max-height: 360px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.batch-result-item {
  padding: 12px 14px;
  background: var(--gray-50);
  border-radius: 8px;
  border: 1px solid var(--gray-100);
}
.br-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.br-score {
  font-size: 12px;
  color: var(--gray-400);
  margin-left: auto;
}
.br-content {
  font-size: 13px;
  color: var(--gray-700);
  line-height: 1.6;
  margin: 0;
}
/* AI 出题结果 */
.ai-result-card {
  margin-top: 20px;
  background: linear-gradient(135deg, #f0f9ff, #faf5ff);
  border: 1px solid #e0e7ff;
  border-radius: 10px;
  padding: 16px;
}
.ai-result-header {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  color: #7c3aed;
  font-size: 14px;
  margin-bottom: 12px;
}
.ai-result-item {
  margin-bottom: 10px;
}
.ai-result-item:last-child { margin-bottom: 0; }
.ai-r-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--gray-500);
  margin-bottom: 4px;
  display: block;
}
.ai-result-item p {
  margin: 2px 0;
  font-size: 14px;
  color: var(--gray-700);
  line-height: 1.6;
}
.ai-r-answer {
  color: var(--success) !important;
  font-weight: 600;
}
</style>
