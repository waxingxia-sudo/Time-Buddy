<script setup>
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api'
import { PLAN_STATUS } from '@/utils/format'

const router = useRouter()

const llmAvailable = ref(true)
const goal = ref('')
const replan = ref(false)
const starting = ref(false)

const sessionId = ref(null)
const session = ref(null)
const messages = ref([])
const plan = ref(null) // { plan, content }
const pendingList = ref([])
const history = ref([])
let timer = null

const ROLES = [
  { key: 'ORCHESTRATOR', name: '总控 Agent', desc: '组织上下文、调度与汇总' },
  { key: 'DEADLINE', name: 'Deadline Agent', desc: 'DDL 风险评估' },
  { key: 'STUDY', name: 'Study Agent', desc: '任务拆解与学习建议' },
  { key: 'TIME', name: 'Time Agent', desc: '时间安排与冲突检测' },
  { key: 'DECISION', name: 'Decision Agent', desc: '方案权衡与建议' },
]

function roleMessage(role) {
  const list = messages.value.filter((m) => m.agentRole === role)
  return list.length ? list[list.length - 1] : null
}

async function loadMeta() {
  try {
    const s = await api.agentStatus()
    llmAvailable.value = !!s.data.llmAvailable
  } catch (e) {
    llmAvailable.value = false
  }
  const p = await api.pendingPlans()
  pendingList.value = p.data
  const h = await api.agentSessions()
  history.value = h.data
}

async function start(replanFlag = false) {
  if (!goal.value.trim()) {
    ElMessage.warning('请描述你的规划目标')
    return
  }
  starting.value = true
  plan.value = null
  session.value = null
  messages.value = []
  try {
    const res = await api.planning(goal.value.trim(), replanFlag)
    sessionId.value = res.data.sessionId
    poll()
  } finally {
    starting.value = false
  }
}

async function poll() {
  stopTimer()
  timer = setInterval(async () => {
    if (!sessionId.value) return
    const res = await api.agentSession(sessionId.value)
    session.value = res.data.session
    messages.value = res.data.messages
    if (session.value.status !== 'RUNNING') {
      stopTimer()
      if (res.data.planId) {
        await loadPlan(res.data.planId)
      } else {
        ElMessage.error('规划失败：' + (messages.value.filter((m) => m.messageType === 'ERROR')[0]?.content || '未知错误'))
      }
    }
  }, 1500)
}

function stopTimer() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

async function loadPlan(planId) {
  const res = await api.agentPlan(planId)
  plan.value = res.data
}

function viewPending(p) {
  loadPlan(p.id)
  goal.value = p.planTitle
}

async function confirmPlan() {
  if (!plan.value) return
  await ElMessageBox.confirm('确认将方案写入正式日历吗？写入后可在日历中查看。', '确认方案', { type: 'warning' })
  await api.planConfirm(plan.value.plan.id)
  ElMessage.success('方案已写入日程！成长之旅继续～')
  router.push('/calendar')
}

async function rejectPlan() {
  if (!plan.value) return
  await api.planReject(plan.value.plan.id)
  ElMessage.info('已拒绝方案，正式日程保持不变')
  plan.value = null
  loadMeta()
}

async function viewSession(id) {
  stopTimer()
  plan.value = null
  sessionId.value = id
  const res = await api.agentSession(id)
  session.value = res.data.session
  messages.value = res.data.messages
  if (res.data.planId) await loadPlan(res.data.planId)
}

onMounted(async () => {
  await loadMeta()
})
onUnmounted(stopTimer)
</script>

<template>
  <div>
    <el-alert
      v-if="!llmAvailable"
      type="warning"
      :closable="false"
      title="未配置 DEEPSEEK_API_KEY 环境变量，AI 规划不可用。配置后重启后端即可使用。"
      class="page-card"
    />

    <!-- 发起规划 -->
    <el-card class="page-card">
      <template #header><b>发起 AI 规划</b></template>
      <el-input
        v-model="goal"
        type="textarea"
        :rows="3"
        placeholder="用自然语言描述你的目标，例如：下周有软件工程考试和高数作业要交，帮我安排未来一周的复习计划"
      />
      <div class="opts">
        <el-checkbox v-model="replan">基于反馈重规划（REPLAN）</el-checkbox>
        <div class="spacer" />
        <el-button type="primary" size="large" :loading="starting" :disabled="!llmAvailable" @click="start(replan)">
          <el-icon><MagicStick /></el-icon>开始规划
        </el-button>
      </div>
    </el-card>

    <!-- Agent 执行进度 -->
    <el-card v-if="session" class="page-card">
      <template #header>
        <b>Agent 执行进度</b>
        <el-tag class="ml8" :type="session.status === 'RUNNING' ? 'primary' : session.status === 'FINISHED' ? 'success' : 'danger'" size="small">
          {{ session.status === 'RUNNING' ? '执行中…' : session.status === 'FINISHED' ? '已完成' : '失败' }}
        </el-tag>
      </template>
      <el-row :gutter="12">
        <el-col :span="4" v-for="r in ROLES" :key="r.key" v-show="r.key !== 'ORCHESTRATOR' || roleMessage('ORCHESTRATOR')">
          <div class="agent-card" :class="{ done: roleMessage(r.key) }">
            <div class="agent-name">{{ r.name }}</div>
            <div class="agent-desc">{{ r.desc }}</div>
            <div class="agent-summary" v-if="roleMessage(r.key)">{{ roleMessage(r.key).content }}</div>
            <div class="agent-wait" v-else-if="session.status === 'RUNNING'">等待中…</div>
          </div>
        </el-col>
      </el-row>
    </el-card>

    <!-- 方案预览 -->
    <el-card v-if="plan" class="page-card">
      <template #header>
        <b>规划方案</b>
        <el-tag class="ml8" size="small" :type="plan.plan.status === 'PENDING' ? 'warning' : plan.plan.status === 'APPLIED' ? 'success' : 'info'">
          {{ PLAN_STATUS[plan.plan.status] }}
        </el-tag>
      </template>

      <h3 class="plan-title">{{ plan.content.planTitle }}</h3>
      <p v-if="plan.content.advice" class="advice">💡 {{ plan.content.advice }}</p>
      <el-alert
        v-if="plan.content.warnings?.length"
        type="warning"
        :closable="false"
        class="mb16"
        :title="'校验提示：' + plan.content.warnings.join('；')"
      />

      <el-descriptions v-if="plan.content.evaluation" :column="1" border size="small" class="mb16">
        <el-descriptions-item label="方案评估">{{ plan.content.evaluation }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-head"><b>日程安排草案（{{ plan.content.scheduleItems?.length || 0 }} 条）</b></div>
      <el-table :data="plan.content.scheduleItems || []" size="small" border>
        <el-table-column label="时间" width="300">
          <template #default="{ row }">{{ row.startTime }} ~ {{ row.endTime.slice(11) }}</template>
        </el-table-column>
        <el-table-column prop="title" label="安排" />
        <el-table-column prop="scheduleDate" label="日期" width="110" />
      </el-table>

      <template v-if="plan.content.subtaskDrafts?.length">
        <div class="section-head"><b>子任务拆解草案</b></div>
        <div v-for="d in plan.content.subtaskDrafts" :key="d.taskId" class="draft-group">
          <div class="draft-task">「{{ d.taskTitle }}」的子任务（确认后写入）</div>
          <el-tag v-for="(s, i) in d.subtasks" :key="i" size="small" class="ml4 mr4" type="info">
            {{ s.title }}（{{ s.estimatedMinutes }}min）
          </el-tag>
        </div>
      </template>

      <template v-if="plan.content.risks?.length">
        <div class="section-head"><b>DDL 风险提示（AI 只解释不改分）</b></div>
        <div v-for="r in plan.content.risks" :key="r.taskId" class="risk-line">
          <el-tag size="small" type="danger">{{ Number(r.riskScore).toFixed(0) }} 分</el-tag>
          {{ r.title }}<span v-if="r.reason" class="reason">——{{ r.reason }}</span>
        </div>
      </template>

      <div class="actions" v-if="plan.plan.status === 'PENDING'">
        <el-button type="primary" size="large" @click="confirmPlan">✓ 确认并写入日程</el-button>
        <el-button size="large" type="danger" plain @click="rejectPlan">✗ 拒绝方案</el-button>
        <el-button size="large" :disabled="!llmAvailable" @click="start(true)">↻ 调整后重新规划</el-button>
      </div>
    </el-card>

    <!-- 待确认方案 -->
    <el-card class="page-card" v-if="pendingList.length">
      <template #header><b>待确认方案（{{ pendingList.length }}）</b></template>
      <div v-for="p in pendingList" :key="p.id" class="pending-item" @click="viewPending(p)">
        <span>{{ p.planTitle }}</span>
        <span class="time">{{ p.createTime?.replace('T', ' ').slice(0, 16) }}</span>
      </div>
    </el-card>

    <!-- 历史会话 -->
    <el-card class="page-card">
      <template #header><b>规划历史</b></template>
      <el-table :data="history" size="small">
        <el-table-column prop="title" label="目标" min-width="240" />
        <el-table-column prop="sessionType" label="类型" width="100" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'FINISHED' ? 'success' : row.status === 'RUNNING' ? 'primary' : 'danger'">
              {{ row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">{{ row.createTime?.replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button size="small" text type="primary" @click="viewSession(row.id)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.opts { display: flex; align-items: center; margin-top: 12px; }
.spacer { flex: 1; }
.ml8 { margin-left: 8px; }
.mb16 { margin-bottom: 16px; }
.ml4 { margin-left: 4px; }
.mr4 { margin-right: 4px; }
.agent-card {
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  padding: 10px;
  min-height: 110px;
  background: #fafafa;
}
.agent-card.done { border-color: #5b5bd6; background: #f0effc; }
.agent-name { font-weight: 700; font-size: 13px; color: #5b5bd6; }
.agent-desc { font-size: 11px; color: #94a3b8; margin: 4px 0; }
.agent-summary {
  font-size: 12px;
  color: #334155;
  line-height: 1.5;
  max-height: 60px;
  overflow: hidden;
}
.agent-wait { font-size: 12px; color: #cbd5e1; }
.plan-title { margin: 4px 0 8px; font-size: 18px; }
.advice { color: #64748b; margin-bottom: 12px; }
.section-head { margin: 16px 0 8px; font-size: 14px; }
.draft-group { margin-bottom: 10px; }
.draft-task { font-size: 13px; color: #334155; margin-bottom: 6px; }
.risk-line { padding: 4px 0; font-size: 13px; }
.reason { color: #64748b; }
.actions { margin-top: 20px; display: flex; gap: 12px; }
.pending-item {
  display: flex;
  justify-content: space-between;
  padding: 10px 6px;
  border-bottom: 1px dashed #e5e7eb;
  cursor: pointer;
}
.pending-item:hover { background: #f8fafc; }
.pending-item .time { color: #94a3b8; font-size: 12px; }
</style>
