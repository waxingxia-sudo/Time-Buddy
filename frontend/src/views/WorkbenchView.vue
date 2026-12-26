<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api'
import { TASK_TYPES, PRIORITY, riskLevel, riskTag, fmt } from '@/utils/format'

const router = useRouter()
const data = ref(null)
const advice = ref('')
const adviceSource = ref('')
const adviceLoading = ref(false)
const nlText = ref('')
const nlLoading = ref(false)
const llmAvailable = ref(true)

const draftDialog = reactive({
  visible: false,
  form: { title: '', taskType: 'ASSIGNMENT', priority: 2, deadline: null, estimatedMinutes: 60, description: '' },
})

async function load() {
  const res = await api.workbenchToday()
  data.value = res.data
}
async function loadAgentStatus() {
  try {
    const res = await api.agentStatus()
    llmAvailable.value = !!res.data.llmAvailable
  } catch (e) {
    llmAvailable.value = false
  }
}

async function getAdvice() {
  adviceLoading.value = true
  try {
    const res = await api.dailyAdvice()
    advice.value = res.data.advice
    adviceSource.value = res.data.source
  } finally {
    adviceLoading.value = false
  }
}

async function parseTask() {
  if (!nlText.value.trim()) return
  nlLoading.value = true
  try {
    const res = await api.parseTask(nlText.value)
    Object.assign(draftDialog.form, {
      title: res.data.draft.title,
      taskType: res.data.draft.taskType,
      priority: res.data.draft.priority,
      deadline: res.data.draft.deadline,
      estimatedMinutes: res.data.draft.estimatedMinutes,
      description: res.data.draft.description || '',
    })
    draftDialog.visible = true
  } catch (e) {
    ElMessage.info('AI 解析不可用，请手动填写任务')
    Object.assign(draftDialog.form, { title: nlText.value, taskType: 'ASSIGNMENT', priority: 2, deadline: null, estimatedMinutes: 60, description: '' })
    draftDialog.visible = true
  } finally {
    nlLoading.value = false
  }
}

async function saveDraft() {
  if (!draftDialog.form.title.trim()) {
    ElMessage.warning('请填写任务标题')
    return
  }
  const f = draftDialog.form
  await api.taskCreate({
    title: f.title,
    taskType: f.taskType,
    priority: f.priority,
    deadline: f.deadline,
    estimatedMinutes: f.estimatedMinutes || null,
    description: f.description || null,
    source: 'AI',
  })
  ElMessage.success('任务已创建')
  draftDialog.visible = false
  nlText.value = ''
  await load()
}

function quickComplete(task) {
  api.taskStatus(task.id, 'COMPLETED').then(() => {
    ElMessage.success('已完成，成长积分 +5')
    load()
  })
}

onMounted(() => {
  load()
  loadAgentStatus()
})
</script>

<template>
  <div v-if="data">
    <!-- 统计卡 -->
    <el-row :gutter="16">
      <el-col :span="6">
        <el-card class="page-card stat">
          <div class="stat-row">
            <div class="chip chip-warn">📋</div>
            <div>
              <div class="num warn">{{ data.stats.todoCount }}</div>
              <div class="label">待开始任务</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="page-card stat">
          <div class="stat-row">
            <div class="chip chip-info">⚡</div>
            <div>
              <div class="num info">{{ data.stats.inProgressCount }}</div>
              <div class="label">进行中任务</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="page-card stat">
          <div class="stat-row">
            <div class="chip chip-danger">🔥</div>
            <div>
              <div class="num danger">{{ data.stats.highRiskCount }}</div>
              <div class="label">高风险 DDL</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="page-card stat">
          <div class="stat-row">
            <div class="chip chip-ok">⏱️</div>
            <div>
              <div class="num ok">{{ data.stats.plannedMinutesToday }}</div>
              <div class="label">今日已安排（分钟）</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :span="14">
        <!-- 自然语言快捷创建 -->
        <el-card class="page-card">
          <template #header><b>自然语言快捷创建任务</b></template>
          <div class="nl-row">
            <el-input
              v-model="nlText"
              placeholder="例如：周五前交软件工程需求规格说明书，预计 3 小时"
              clearable
              @keyup.enter="parseTask"
            />
            <el-button type="primary" :loading="nlLoading" @click="parseTask">AI 解析</el-button>
          </div>
          <div v-if="!llmAvailable" class="llm-hint">
            当前未配置 DEEPSEEK_API_KEY，AI 解析不可用，点击后将打开手动表单
          </div>
        </el-card>

        <!-- 今日任务 -->
        <el-card class="page-card">
          <template #header><b>今日截止任务</b></template>
          <el-empty v-if="!data.dueToday.length" description="今天没有截止任务，轻松一天" :image-size="60" />
          <div v-else class="task-item" v-for="t in data.dueToday" :key="t.id">
            <div class="task-main">
              <el-tag :type="riskTag(t.riskScore)" size="small">{{ riskLevel(t.riskScore) }}</el-tag>
              <span class="title">{{ t.title }}</span>
              <el-tag size="small" type="info">{{ TASK_TYPES[t.taskType] || t.taskType }}</el-tag>
            </div>
            <div class="task-side">
              <span class="ddl">{{ fmt(t.deadline) }} 截止</span>
              <el-button size="small" type="success" plain @click="quickComplete(t)">完成</el-button>
            </div>
          </div>
        </el-card>

        <!-- 今日时间轴 -->
        <el-card class="page-card">
          <template #header><b>今日时间轴</b></template>
          <el-empty v-if="!data.schedules.length" description="今天暂无日程安排" :image-size="60" />
          <el-timeline v-else>
            <el-timeline-item
              v-for="s in data.schedules"
              :key="s.id"
              :timestamp="fmt(s.startTime)"
              :type="s.source === 'AI_PLAN' ? 'primary' : 'success'"
            >
              {{ s.title }}
              <el-tag size="small" :type="s.source === 'AI_PLAN' ? 'primary' : 'info'">
                {{ s.source === 'AI_PLAN' ? 'AI 规划' : '手动' }}
              </el-tag>
            </el-timeline-item>
          </el-timeline>
        </el-card>
      </el-col>

      <el-col :span="10">
        <!-- AI 每日建议 -->
        <el-card class="page-card">
          <template #header><b>AI 每日建议</b></template>
          <div v-if="advice" class="advice">{{ advice }}</div>
          <el-empty v-else description="点击按钮获取今日建议" :image-size="60" />
          <el-button type="primary" :loading="adviceLoading" @click="getAdvice">
            {{ advice ? '刷新建议' : '获取今日建议' }}
          </el-button>
          <div v-if="advice && adviceSource === 'RULE'" class="llm-hint">（来自规则算法）</div>
        </el-card>

        <!-- 高风险 DDL -->
        <el-card class="page-card">
          <template #header><b>高风险 DDL（≥40 分）</b></template>
          <el-empty v-if="!data.highRisk.length" description="暂无高风险任务" :image-size="60" />
          <div v-else class="task-item" v-for="t in data.highRisk" :key="t.id" @click="router.push('/tasks')">
            <div class="task-main">
              <el-tag :type="riskTag(t.riskScore)" size="small">{{ riskLevel(t.riskScore) }} {{ Number(t.riskScore).toFixed(1) }}</el-tag>
              <span class="title">{{ t.title }}</span>
            </div>
            <div class="task-side">
              <span class="ddl">{{ fmt(t.deadline) }}</span>
            </div>
          </div>
        </el-card>

        <!-- 近期 DDL -->
        <el-card class="page-card">
          <template #header><b>未来 7 天截止</b></template>
          <el-empty v-if="!data.upcomingDdl.length" description="未来 7 天没有截止任务" :image-size="60" />
          <div v-else class="task-item" v-for="t in data.upcomingDdl" :key="t.id">
            <div class="task-main">
              <span class="title">{{ t.title }}</span>
              <el-tag size="small" :type="PRIORITY[t.priority] === '高' ? 'danger' : 'info'">{{ PRIORITY[t.priority] }}</el-tag>
            </div>
            <div class="task-side">
              <span class="ddl">{{ fmt(t.deadline) }}</span>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 任务草案对话框 -->
    <el-dialog v-model="draftDialog.visible" title="任务确认（AI 产物需确认后才保存）" width="520px">
      <el-form :model="draftDialog.form" label-width="90px">
        <el-form-item label="标题">
          <el-input v-model="draftDialog.form.title" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="draftDialog.form.taskType">
            <el-option v-for="(label, key) in TASK_TYPES" :key="key" :label="label" :value="key" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-radio-group v-model="draftDialog.form.priority">
            <el-radio :value="1">高</el-radio>
            <el-radio :value="2">中</el-radio>
            <el-radio :value="3">低</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="截止时间">
          <el-date-picker v-model="draftDialog.form.deadline" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="选择截止时间" />
        </el-form-item>
        <el-form-item label="预计耗时">
          <el-input-number v-model="draftDialog.form.estimatedMinutes" :min="10" :max="1440" :step="15" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="draftDialog.form.description" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="draftDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="saveDraft">确认创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.stat {
  text-align: left;
  cursor: default;
}
.stat:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-card-hover);
}
.stat-row {
  display: flex;
  align-items: center;
  gap: 14px;
}
.chip {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  flex-shrink: 0;
}
.chip-warn { background: #fef3c7; }
.chip-info { background: #e0e7ff; }
.chip-danger { background: #fee2e2; }
.chip-ok { background: #dcfce7; }
.stat .num {
  font-size: 28px;
  font-weight: 800;
  line-height: 1.15;
}
.stat .label {
  color: #64748b;
  font-size: 13px;
}
.num.ok { color: #16a34a; }
.num.warn { color: #d97706; }
.num.info { color: #5b5bd6; }
.num.danger { color: #dc2626; }
.nl-row {
  display: flex;
  gap: 10px;
}
.llm-hint {
  margin-top: 8px;
  font-size: 12px;
  color: #94a3b8;
}
.advice {
  white-space: pre-wrap;
  line-height: 1.7;
  margin-bottom: 12px;
  color: #334155;
}
.task-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 9px 4px;
  border-bottom: 1px dashed #e5e7eb;
  cursor: pointer;
}
.task-item:last-child {
  border-bottom: none;
}
.task-main {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.task-main .title {
  color: #1e293b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.task-side {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.ddl {
  font-size: 12px;
  color: #64748b;
}
</style>
