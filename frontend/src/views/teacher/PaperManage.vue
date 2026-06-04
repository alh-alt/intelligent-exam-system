<template>
  <div class="paper-manage">
    <div class="page-header">
      <div>
        <h1 class="page-title">试卷管理</h1>
        <p class="page-subtitle">管理所有试卷</p>
      </div>
      <div class="button-group">
        <el-button type="warning" @click="showAIDialog">
          <el-icon><MagicStick /></el-icon>
          AI 智能组卷
        </el-button>
        <el-button @click="showRandomDialog">
          <el-icon><Refresh /></el-icon>
          随机组卷
        </el-button>
        <el-button type="primary" @click="showAddDialog">
          <el-icon><Plus /></el-icon>
          手动组卷
        </el-button>
      </div>
    </div>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input
        v-model="searchKeyword"
        placeholder="搜索试卷标题"
        clearable
        @clear="fetchPapers"
        @keyup.enter="fetchPapers"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>
      <el-select v-model="searchStatus" placeholder="状态" clearable @change="fetchPapers">
        <el-option label="草稿" value="DRAFT" />
        <el-option label="已发布" value="PUBLISHED" />
      </el-select>
      <el-button @click="fetchPapers">搜索</el-button>
    </div>

    <!-- 表格 -->
    <div class="table-container">
      <el-table :data="papers" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="title" label="试卷标题" min-width="200" />
        <el-table-column prop="totalScore" label="总分" width="100" />
        <el-table-column prop="duration" label="时长(分钟)" width="100" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PUBLISHED' ? 'success' : 'info'" size="small">
              {{ row.status === 'PUBLISHED' ? '已发布' : '草稿' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="180" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'DRAFT'"
              type="success"
              link
              @click="handlePublish(row.id)"
            >
              发布
            </el-button>
            <el-button type="primary" link @click="showDetail(row.id)">详情</el-button>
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
        @size-change="fetchPapers"
        @current-change="fetchPapers"
      />
    </div>

    <!-- 手动组卷对话框 -->
    <el-dialog
      v-model="addDialogVisible"
      title="手动组卷"
      width="800px"
      @closed="resetAddForm"
    >
      <el-form ref="addFormRef" :model="addForm" :rules="addRules" label-width="100px">
        <el-form-item label="试卷标题" prop="title">
          <el-input v-model="addForm.title" placeholder="请输入试卷标题" />
        </el-form-item>
        <el-form-item label="考试时长" prop="duration">
          <el-input-number v-model="addForm.duration" :min="10" :max="300" />
          <span style="margin-left: 8px; color: var(--gray-500);">分钟</span>
        </el-form-item>
        <el-form-item label="选择题目" prop="questionIds">
          <div class="selected-questions">
            <el-button type="primary" link @click="showQuestionSelect">
              <el-icon><Plus /></el-icon> 选择题目
            </el-button>
            <div class="question-tags" v-if="addForm.questionIds.length > 0">
              <el-tag
                v-for="(id, index) in addForm.questionIds"
                :key="id"
                closable
                @close="removeQuestion(index)"
              >
                题目{{ id }} ({{ addForm.scores[index] }}分)
              </el-tag>
            </div>
            <div v-else class="empty-hint">请选择题目</div>
          </div>
        </el-form-item>
        <el-form-item label="总分">
          <span class="total-score">{{ totalScore }}分</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleAddSubmit" :loading="submitting">确定</el-button>
      </template>
    </el-dialog>

    <!-- 随机组卷对话框 -->
    <el-dialog
      v-model="randomDialogVisible"
      title="随机组卷"
      width="600px"
      @closed="resetRandomForm"
    >
      <el-form ref="randomFormRef" :model="randomForm" :rules="randomRules" label-width="100px">
        <el-form-item label="试卷标题" prop="title">
          <el-input v-model="randomForm.title" placeholder="请输入试卷标题" />
        </el-form-item>
        <el-form-item label="考试时长" prop="duration">
          <el-input-number v-model="randomForm.duration" :min="10" :max="300" />
          <span style="margin-left: 8px; color: var(--gray-500);">分钟</span>
        </el-form-item>
        <el-form-item label="组卷规则">
          <div class="rules-list">
            <div v-for="(rule, index) in randomForm.rules" :key="index" class="rule-item">
              <el-select v-model="rule.type" placeholder="题型">
                <el-option label="单选题" value="SINGLE" />
                <el-option label="多选题" value="MULTIPLE" />
                <el-option label="判断题" value="JUDGE" />
                <el-option label="填空题" value="FILL" />
              </el-select>
              <el-input-number v-model="rule.count" :min="1" :max="50" placeholder="数量" />
              <el-input-number v-model="rule.score" :min="1" :max="100" placeholder="分值" />
              <el-button
                v-if="randomForm.rules.length > 1"
                type="danger"
                link
                @click="removeRule(index)"
              >
                删除
              </el-button>
            </div>
            <el-button type="primary" link @click="addRule">+ 添加规则</el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="randomDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleRandomSubmit" :loading="submitting">确定</el-button>
      </template>
    </el-dialog>

    <!-- AI 智能组卷对话框 -->
    <el-dialog
      v-model="aiDialogVisible"
      title="AI 智能组卷"
      width="550px"
      @closed="resetAIForm"
    >
      <div class="ai-generate-body">
        <div class="ai-generate-intro">
          <el-icon :size="20" color="#f59e0b"><MagicStick /></el-icon>
          <span>输入课程名称，AI 将自动从题库中选题并生成一套完整的试卷</span>
        </div>

        <el-form ref="aiFormRef" :model="aiForm" :rules="aiRules" label-width="100px">
          <el-form-item label="课程名称" prop="courseName">
            <el-input
              v-model="aiForm.courseName"
              placeholder="例如：Java程序设计、数据结构、计算机网络..."
              size="large"
              clearable
            />
          </el-form-item>
          <el-form-item label="考试时长">
            <el-input-number v-model="aiForm.duration" :min="30" :max="300" :step="10" />
            <span style="margin-left: 8px; color: var(--gray-500);">分钟</span>
          </el-form-item>
          <el-form-item label="总分">
            <el-input-number v-model="aiForm.totalScore" :min="50" :max="200" :step="10" />
            <span style="margin-left: 8px; color: var(--gray-500);">分</span>
          </el-form-item>
        </el-form>

        <!-- AI 生成结果反馈 -->
        <div v-if="aiResult" class="ai-result-card">
          <el-alert
            :title="'✅ 试卷「' + aiResult.paperTitle + '」已生成！'"
            type="success"
            :closable="false"
            show-icon
          />
          <div class="ai-result-details">
            <div class="ai-result-item">
              <span class="label">试卷标题</span>
              <span class="value">{{ aiResult.paperTitle }}</span>
            </div>
            <div class="ai-result-item">
              <span class="label">总题数</span>
              <span class="value">{{ aiResult.questionCount }} 道</span>
            </div>
            <div class="ai-result-item" v-if="aiResult.plan?.sections">
              <span class="label">题型分布</span>
              <span class="value">
                <el-tag
                  v-for="(sec, i) in aiResult.plan.sections"
                  :key="i"
                  size="small"
                  style="margin-right: 6px; margin-bottom: 4px;"
                >
                  {{ typeMap[sec.type] || sec.type }} ×{{ sec.count }}
                </el-tag>
              </span>
            </div>
            <div class="ai-result-item" v-if="aiResult.plan?.advice">
              <span class="label">设计思路</span>
              <span class="value advice">{{ aiResult.plan.advice }}</span>
            </div>
          </div>
        </div>
      </div>

      <template #footer>
        <el-button @click="aiDialogVisible = false">{{ aiResult ? '关闭' : '取消' }}</el-button>
        <el-button
          v-if="!aiResult"
          type="warning"
          @click="handleAISubmit"
          :loading="aiSubmitting"
        >
          <el-icon><MagicStick /></el-icon>
          开始生成
        </el-button>
        <el-button
          v-else
          type="primary"
          @click="aiDialogVisible = false; fetchPapers()"
        >
          完成，刷新列表
        </el-button>
      </template>
    </el-dialog>

    <!-- 试卷详情对话框 -->
    <el-dialog v-model="detailDialogVisible" title="试卷详情" width="700px">
      <div v-if="paperDetail" class="paper-detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="试卷标题">{{ paperDetail.paper.title }}</el-descriptions-item>
          <el-descriptions-item label="总分">{{ paperDetail.paper.totalScore }}分</el-descriptions-item>
          <el-descriptions-item label="时长">{{ paperDetail.paper.duration }}分钟</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="paperDetail.paper.status === 'PUBLISHED' ? 'success' : 'info'">
              {{ paperDetail.paper.status === 'PUBLISHED' ? '已发布' : '草稿' }}
            </el-tag>
          </el-descriptions-item>
        </el-descriptions>

        <h4 style="margin: 20px 0 12px;">题目列表</h4>
        <el-table :data="paperDetail.questions" stripe size="small">
          <el-table-column type="index" width="50" />
          <el-table-column prop="score" label="分值" width="80" />
          <el-table-column prop="questionId" label="题目ID" width="80" />
        </el-table>
      </div>
    </el-dialog>

    <!-- 选择题目对话框 -->
    <el-dialog v-model="questionSelectVisible" title="选择题目" width="800px">
      <el-table :data="availableQuestions" stripe @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="content" label="题干" show-overflow-tooltip />
        <el-table-column prop="type" label="题型" width="80">
          <template #default="{ row }">
            <el-tag size="small">{{ typeMap[row.type] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="score" label="分值" width="60" />
      </el-table>
      <template #footer>
        <el-button @click="questionSelectVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmQuestionSelect">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getPaperList, getPaper, createPaper, createRandomPaper,
  publishPaper, deletePaper, aiGeneratePaper
} from '@/api/paper'
import { getQuestionList } from '@/api/question'
import { MagicStick } from '@element-plus/icons-vue'

const loading = ref(false)
const submitting = ref(false)
const addDialogVisible = ref(false)
const randomDialogVisible = ref(false)
const detailDialogVisible = ref(false)
const questionSelectVisible = ref(false)

const papers = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

const searchKeyword = ref('')
const searchStatus = ref('')

const addFormRef = ref(null)
const randomFormRef = ref(null)
const aiFormRef = ref(null)

const paperDetail = ref(null)
const availableQuestions = ref([])
const selectedQuestions = ref([])
const aiDialogVisible = ref(false)
const aiSubmitting = ref(false)
const aiResult = ref(null)

const typeMap = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  JUDGE: '判断题',
  FILL: '填空题',
  SHORT_ANSWER: '简答题',
}

const addForm = reactive({
  title: '',
  duration: 60,
  questionIds: [],
  scores: [],
})

const addRules = {
  title: [{ required: true, message: '请输入试卷标题', trigger: 'blur' }],
  duration: [{ required: true, message: '请输入考试时长', trigger: 'change' }],
}

const randomForm = reactive({
  title: '',
  duration: 60,
  rules: [
    { type: 'SINGLE', count: 10, score: 2 },
    { type: 'JUDGE', count: 5, score: 2 },
  ],
})

const aiForm = reactive({
  courseName: '',
  duration: 120,
  totalScore: 100,
})

const aiRules = {
  courseName: [{ required: true, message: '请输入课程名称', trigger: 'blur' }],
}

const randomRules = {
  title: [{ required: true, message: '请输入试卷标题', trigger: 'blur' }],
  duration: [{ required: true, message: '请输入考试时长', trigger: 'change' }],
}

const totalScore = computed(() => {
  return addForm.scores.reduce((sum, score) => sum + score, 0)
})

const fetchPapers = async () => {
  loading.value = true
  try {
    const res = await getPaperList({
      page: currentPage.value,
      size: pageSize.value,
      status: searchStatus.value,
      keyword: searchKeyword.value,
    })
    papers.value = res.data.records
    total.value = res.data.total
  } catch (error) {
    console.error('获取试卷列表失败:', error)
  } finally {
    loading.value = false
  }
}

const showAddDialog = () => {
  addDialogVisible.value = true
}

const showRandomDialog = () => {
  randomDialogVisible.value = true
}

const showDetail = async (id) => {
  try {
    const res = await getPaper(id)
    paperDetail.value = res.data
    detailDialogVisible.value = true
  } catch (error) {
    console.error('获取试卷详情失败:', error)
  }
}

const showQuestionSelect = async () => {
  try {
    const res = await getQuestionList({ page: 1, size: 100 })
    availableQuestions.value = res.data.records
    questionSelectVisible.value = true
  } catch (error) {
    console.error('获取题目列表失败:', error)
  }
}

const handleSelectionChange = (selection) => {
  selectedQuestions.value = selection
}

const confirmQuestionSelect = () => {
  selectedQuestions.value.forEach(q => {
    if (!addForm.questionIds.includes(q.id)) {
      addForm.questionIds.push(q.id)
      addForm.scores.push(q.score || 5)
    }
  })
  questionSelectVisible.value = false
}

const removeQuestion = (index) => {
  addForm.questionIds.splice(index, 1)
  addForm.scores.splice(index, 1)
}

const addRule = () => {
  randomForm.rules.push({ type: 'SINGLE', count: 5, score: 2 })
}

const removeRule = (index) => {
  randomForm.rules.splice(index, 1)
}

const resetAddForm = () => {
  addForm.title = ''
  addForm.duration = 60
  addForm.questionIds = []
  addForm.scores = []
  addFormRef.value?.resetFields()
}

const resetRandomForm = () => {
  randomForm.title = ''
  randomForm.duration = 60
  randomForm.rules = [
    { type: 'SINGLE', count: 10, score: 2 },
    { type: 'JUDGE', count: 5, score: 2 },
  ]
  randomFormRef.value?.resetFields()
}

const handleAddSubmit = async () => {
  if (!addFormRef.value) return

  await addFormRef.value.validate(async (valid) => {
    if (!valid) return
    if (addForm.questionIds.length === 0) {
      ElMessage.warning('请选择题目')
      return
    }

    submitting.value = true
    try {
      await createPaper(addForm)
      ElMessage.success('创建成功')
      addDialogVisible.value = false
      fetchPapers()
    } catch (error) {
      console.error('创建失败:', error)
    } finally {
      submitting.value = false
    }
  })
}

const handleRandomSubmit = async () => {
  if (!randomFormRef.value) return

  await randomFormRef.value.validate(async (valid) => {
    if (!valid) return

    submitting.value = true
    try {
      await createRandomPaper(randomForm)
      ElMessage.success('组卷成功')
      randomDialogVisible.value = false
      fetchPapers()
    } catch (error) {
      console.error('组卷失败:', error)
    } finally {
      submitting.value = false
    }
  })
}

// ==================== AI 智能组卷 ====================

const showAIDialog = () => {
  aiResult.value = null
  aiDialogVisible.value = true
}

const resetAIForm = () => {
  aiForm.courseName = ''
  aiForm.duration = 120
  aiForm.totalScore = 100
  aiResult.value = null
  aiFormRef.value?.resetFields()
}

const handleAISubmit = async () => {
  if (!aiFormRef.value) return

  await aiFormRef.value.validate(async (valid) => {
    if (!valid) return

    aiSubmitting.value = true
    aiResult.value = null
    try {
      const res = await aiGeneratePaper({
        courseName: aiForm.courseName,
        duration: String(aiForm.duration),
        totalScore: String(aiForm.totalScore),
      })

      const data = res.data
      aiResult.value = {
        paperTitle: data.paper?.title || data.plan?.paperTitle || '',
        questionCount: data.questionCount || 0,
        plan: data.plan || {},
      }
      ElMessage.success('AI 组卷成功！试卷已自动保存到草稿箱')
    } catch (error) {
      console.error('AI 组卷失败:', error)
      ElMessage.error('AI 组卷失败，请检查题库是否充足或稍后重试')
    } finally {
      aiSubmitting.value = false
    }
  })
}

const handlePublish = (id) => {
  ElMessageBox.confirm('确定要发布这试卷吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      await publishPaper(id)
      ElMessage.success('发布成功')
      fetchPapers()
    } catch (error) {
      console.error('发布失败:', error)
    }
  })
}

const handleDelete = (id) => {
  ElMessageBox.confirm('确定要删除这试卷吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      await deletePaper(id)
      ElMessage.success('删除成功')
      fetchPapers()
    } catch (error) {
      console.error('删除失败:', error)
    }
  })
}

onMounted(() => {
  fetchPapers()
})
</script>

<style scoped>
.paper-manage {
  max-width: 1200px;
}

.button-group {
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

.selected-questions {
  width: 100%;
}

.question-tags {
  margin-top: 12px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.empty-hint {
  color: var(--gray-400);
  font-size: 14px;
}

.total-score {
  font-size: 18px;
  font-weight: 600;
  color: var(--primary-500);
}

.rules-list {
  width: 100%;
}

.rule-item {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.rule-item .el-select {
  width: 120px;
}

.paper-detail h4 {
  font-weight: 600;
  color: var(--gray-700);
}

/* AI 组卷 */
.ai-generate-body {
  padding: 4px 0;
}

.ai-generate-intro {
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

.ai-generate-intro .el-icon {
  flex-shrink: 0;
  margin-top: 1px;
}

.ai-result-card {
  margin-top: 20px;
  padding: 16px;
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  border-radius: 10px;
}

.ai-result-details {
  margin-top: 14px;
}

.ai-result-item {
  display: flex;
  gap: 12px;
  margin-bottom: 10px;
  font-size: 14px;
  align-items: flex-start;
}

.ai-result-item .label {
  color: var(--gray-500);
  white-space: nowrap;
  min-width: 60px;
  font-weight: 500;
}

.ai-result-item .value {
  color: var(--gray-700);
  font-weight: 500;
}

.ai-result-item .value.advice {
  font-style: italic;
  color: var(--gray-500);
  font-weight: 400;
}
</style>
