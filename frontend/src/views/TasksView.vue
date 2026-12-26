<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api'
import { TASK_TYPES, PRIORITY, PRIORITY_TAG, STATUS, STATUS_TAG, riskLevel, riskTag, fmt } from '@/utils/format'

const loading = ref(false)
const records = ref([])
const total = ref(0)
const onlyRisk = ref(false)
const query = reactive({ page: 1, size: 10, taskType: '', status: '', priority: null, keyword: '' })

const dialog = reactive({ visible: false, mode: 'create', id: null })
const form = reactive({
  title: '', taskType: 'ASSIGNMENT', priority: 2, status: 'TODO',
  startTime: null, deadline: null, estimatedMinutes: null, progress: 0, description: '',
})

const drawer = reactive({ visible: false, task: null, subtasks: [] })
const subForm = reactive({ visible: false, title: '', estimatedMinutes: 30 })
const aiDraft = reactive({ visible: false, list: [], loading: false })

async function load() {
  loading.value = true
  try {
    if (onlyRisk.value) {
      const res = await api.taskRisks(40)
      records.value = res.data
      total.value = res.data.length
    } else {
      const res = await api.taskPage({ ...query })
      records.value = res.data.records
      total.value = Number(res.data.total)
    }
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  Object.assign(query, { page: 1, taskType: '', status: '', priority: null, keyword: '' })
  onlyRisk.value = false
  load()
}

function openCreate() {
  dialog.mode = 'create'
  dialog.id = null
  Object.assign(form, {
    title: '', taskType: 'ASSIGNMENT', priority: 2, status: 'TODO',
    startTime: null, deadline: null, estimatedMinutes: null, progress: 0, description: '',
  })
  dialog.visible = true
}

function openEdit(row) {
  dialog.mode = 'edit'
  dialog.id = row.id
  Object.assign(form, {
    title: row.title, taskType: row.taskType, priority: row.priority, status: row.status,
    startTime: row.startTime, deadline: row.deadline, estimatedMinutes: row.estimatedMinutes,
    progress: row.progress, description: row.description || '',
  })
  dialog.visible = true
}

async function save() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写标题')
    return
  }
  const payload = { ...form, estimatedMinutes: form.estimatedMinutes || null }
  if (dialog.mode === 'create') {
    await api.taskCreate(payload)
    ElMessage.success('任务已创建')
  } else {
    await api.taskUpdate(dialog.id, payload)
    ElMessage.success('任务已更新')
  }
  dialog.visible = false
  load()
}

async function setStatus(row, status) {
  await api.taskStatus(row.id, status)
  ElMessage.success(status === 'COMPLETED' ? '已完成，成长积分 +5' : '状态已更新')
  load()
  if (drawer.visible && drawer.task?.id === row.id) openDetail(row.id)
}

function remove(row) {
  ElMessageBox.confirm(`确定删除任务「${row.title}」吗？`, '删除确认', { type: 'warning' })
    .then(async () => {
      await api.taskDelete(row.id)
      ElMessage.success('已删除')
      load()
    })
    .catch(() => {})
}

async function openDetail(id) {
  const res = await api.taskDetail(id)
  drawer.task = res.data.task
  drawer.subtasks = res.data.subtasks
  drawer.visible = true
}

async function addSubtask() {
  if (!subForm.title.trim()) return
  await api.subtaskAdd(drawer.task.id, { title: subForm.title, estimatedMinutes: subForm.estimatedMinutes })
  subForm.title = ''
  openDetail(drawer.task.id)
}

async function toggleSubtask(s) {
  const status = s.status === 'COMPLETED' ? 'TODO' : 'COMPLETED'
  await api.subtaskUpdate(drawer.task.id, s.id, { status })
  openDetail(drawer.task.id)
}

async function delSubtask(s) {
  await api.subtaskDelete(drawer.task.id, s.id)
  openDetail(drawer.task.id)
}

async function aiSplit() {
  aiDraft.loading = true
  aiDraft.list = []
  try {
    const res = await api.generateSubtasks(drawer.task.id)
    aiDraft.list = res.data.drafts || []
    aiDraft.visible = true
  } finally {
    aiDraft.loading = false
  }
}

async function applyDrafts() {
  const picked = aiDraft.list.filter((d) => d.__use !== false)
  if (!picked.length) return
  await api.subtaskBatch(drawer.task.id, picked.map((d) => ({
    title: d.title, description: d.description || null, estimatedMinutes: d.estimatedMinutes || null,
  })))
  ElMessage.success(`已应用 ${picked.length} 个子任务草案`)
  aiDraft.visible = false
  openDetail(drawer.task.id)
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <el-card class="page-card">
      <div class="filters">
        <el-input v-model="query.keyword" placeholder="搜索任务标题" clearable style="width: 200px" @keyup.enter="load" />
        <el-select v-model="query.taskType" placeholder="类型" clearable style="width: 110px" @change="load">
          <el-option v-for="(label, key) in TASK_TYPES" :key="key" :label="label" :value="key" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 110px" @change="load">
          <el-option v-for="(label, key) in STATUS" :key="key" :label="label" :value="key" />
        </el-select>
        <el-select v-model="query.priority" placeholder="优先级" clearable style="width: 100px" @change="load">
          <el-option label="高" :value="1" />
          <el-option label="中" :value="2" />
          <el-option label="低" :value="3" />
        </el-select>
        <el-checkbox v-model="onlyRisk" @change="load">只看高风险</el-checkbox>
        <div class="spacer" />
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新建任务
        </el-button>
      </div>
    </el-card>

    <el-card class="page-card">
      <div v-loading="loading" class="bars">
        <div
          v-for="row in records"
          :key="row.id"
          class="task-bar"
          :class="'st-' + row.status"
          @click="openDetail(row.id)"
        >
          <div class="bar-main">
            <div class="bar-title">
              <span class="t-title">{{ row.title }}</span>
              <el-tag v-if="row.source === 'AI_PLAN'" size="small" effect="plain">AI</el-tag>
            </div>
            <div class="bar-tags">
              <el-tag size="small" type="info" effect="plain">{{ TASK_TYPES[row.taskType] || row.taskType }}</el-tag>
              <el-tag size="small" :type="PRIORITY_TAG[row.priority]" effect="plain">{{ PRIORITY[row.priority] }}优先</el-tag>
              <el-tag size="small" :type="STATUS_TAG[row.status]" effect="plain">{{ STATUS[row.status] }}</el-tag>
            </div>
          </div>
          <div class="bar-side">
            <div class="risk-badge" :class="'rb-' + riskTag(row.riskScore)">
              <span class="rb-num">{{ Number(row.riskScore).toFixed(0) }}</span>
              <span class="rb-label">风险{{ riskLevel(row.riskScore) }}</span>
            </div>
            <div class="ddl">{{ fmt(row.deadline) || '无截止' }}</div>
            <div class="bar-ops" @click.stop>
              <el-button v-if="row.status === 'TODO'" size="small" text bg @click="setStatus(row, 'IN_PROGRESS')">开始</el-button>
              <el-button v-if="row.status === 'IN_PROGRESS' || row.status === 'TODO'" size="small" text bg type="success" @click="setStatus(row, 'COMPLETED')">完成</el-button>
              <el-button size="small" text bg @click="openEdit(row)">编辑</el-button>
              <el-button size="small" text bg type="danger" @click="remove(row)">删除</el-button>
            </div>
          </div>
          <el-progress
            class="bar-progress"
            :percentage="row.progress"
            :stroke-width="5"
            :show-text="false"
            :color="row.status === 'COMPLETED' ? '#16a34a' : '#5b5bd6'"
          />
        </div>
        <el-empty v-if="!records.length && !loading" description="没有符合条件的任务" :image-size="70" />
      </div>
      <el-pagination
        v-if="!onlyRisk"
        v-model:current-page="query.page"
        :page-size="query.size"
        :total="total"
        layout="total, prev, pager, next"
        class="pager"
        @current-change="load"
      />
    </el-card>

    <!-- 新建 / 编辑 -->
    <el-dialog v-model="dialog.visible" :title="dialog.mode === 'create' ? '新建任务' : '编辑任务'" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题" required>
          <el-input v-model="form.title" maxlength="200" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="类型">
              <el-select v-model="form.taskType">
                <el-option v-for="(label, key) in TASK_TYPES" :key="key" :label="label" :value="key" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="优先级">
              <el-radio-group v-model="form.priority">
                <el-radio :value="1">高</el-radio>
                <el-radio :value="2">中</el-radio>
                <el-radio :value="3">低</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="开始时间">
              <el-date-picker v-model="form.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="截止时间">
              <el-date-picker v-model="form.deadline" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="预计(分钟)">
              <el-input-number v-model="form.estimatedMinutes" :min="10" :max="1440" :step="15" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="进度%">
              <el-input-number v-model="form.progress" :min="0" :max="100" :step="5" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 详情抽屉 -->
    <el-drawer v-model="drawer.visible" :title="drawer.task?.title" size="480px">
      <template v-if="drawer.task">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="类型">{{ TASK_TYPES[drawer.task.taskType] }}</el-descriptions-item>
          <el-descriptions-item label="优先级">{{ PRIORITY[drawer.task.priority] }}</el-descriptions-item>
          <el-descriptions-item label="开始">{{ fmt(drawer.task.startTime) }}</el-descriptions-item>
          <el-descriptions-item label="截止">{{ fmt(drawer.task.deadline) }}</el-descriptions-item>
          <el-descriptions-item label="预计">{{ drawer.task.estimatedMinutes || '—' }} 分钟</el-descriptions-item>
          <el-descriptions-item label="实际">{{ drawer.task.actualMinutes }} 分钟</el-descriptions-item>
        </el-descriptions>

        <!-- 风险解释卡 -->
        <div class="risk-card" :class="riskTag(drawer.task.riskScore)">
          <div class="risk-score">
            风险分 <b>{{ Number(drawer.task.riskScore).toFixed(1) }}</b>
            <el-tag :type="riskTag(drawer.task.riskScore)" size="small">{{ riskLevel(drawer.task.riskScore) }}</el-tag>
          </div>
          <div class="risk-formula">R = 0.40×紧迫度 U + 0.35×工作量 W + 0.25×未完成度 P（规则算法，AI 只解释不改分）</div>
        </div>

        <div class="section-head">
          <b>子任务（{{ drawer.subtasks.length }}）</b>
          <div>
            <el-button size="small" type="primary" plain :loading="aiDraft.loading" @click="aiSplit">
              <el-icon><MagicStick /></el-icon>AI 拆解
            </el-button>
          </div>
        </div>
        <div v-for="s in drawer.subtasks" :key="s.id" class="subtask">
          <el-checkbox :model-value="s.status === 'COMPLETED'" @change="toggleSubtask(s)">{{ s.title }}</el-checkbox>
          <div class="sub-side">
            <span v-if="s.estimatedMinutes" class="est">{{ s.estimatedMinutes }}min</span>
            <el-button size="small" text type="danger" @click="delSubtask(s)">删</el-button>
          </div>
        </div>
        <div class="sub-add">
          <el-input v-model="subForm.title" size="small" placeholder="添加子任务…" @keyup.enter="addSubtask" />
          <el-input-number v-model="subForm.estimatedMinutes" size="small" :min="5" :max="600" :step="10" />
          <el-button size="small" type="primary" @click="addSubtask">添加</el-button>
        </div>
      </template>
    </el-drawer>

    <!-- AI 拆解草案 -->
    <el-dialog v-model="aiDraft.visible" title="AI 拆解草案（勾选后应用才写入）" width="520px">
      <div v-for="(d, i) in aiDraft.list" :key="i" class="draft-item">
        <el-checkbox v-model="d.__use" :true-value="true" :false-value="false">{{ d.title }}</el-checkbox>
        <span class="est">{{ d.estimatedMinutes || '?' }}min</span>
      </div>
      <el-empty v-if="!aiDraft.list.length" description="没有生成草案" :image-size="60" />
      <template #footer>
        <el-button @click="aiDraft.visible = false">取消</el-button>
        <el-button type="primary" :disabled="!aiDraft.list.length" @click="applyDrafts">应用勾选草案</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.filters {
  display: flex;
  gap: 12px;
  align-items: center;
}
.spacer { flex: 1; }
.pager { margin-top: 14px; justify-content: flex-end; }

/* ---------- 任务条 ---------- */
.bars {
  min-height: 120px;
}
.task-bar {
  position: relative;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  background: #fff;
  border: 1px solid #f0f1f7;
  border-radius: 14px;
  padding: 13px 16px 18px;
  margin-bottom: 12px;
  cursor: pointer;
  overflow: hidden;
  transition: box-shadow 0.2s ease, transform 0.2s ease;
}
.task-bar:hover {
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-1px);
}
.task-bar::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  background: var(--accent, #cbd5e1);
}
.st-TODO { --accent: #94a3b8; }
.st-IN_PROGRESS { --accent: #5b5bd6; }
.st-COMPLETED { --accent: #16a34a; }
.st-CANCELLED { --accent: #cbd5e1; }
.st-COMPLETED .t-title {
  text-decoration: line-through;
  color: #94a3b8;
}
.bar-main {
  min-width: 0;
}
.bar-title {
  display: flex;
  align-items: center;
  gap: 8px;
}
.t-title {
  font-size: 15px;
  font-weight: 600;
  color: #1e293b;
}
.bar-tags {
  display: flex;
  gap: 6px;
  margin-top: 7px;
  flex-wrap: wrap;
}
.bar-side {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}
.bar-ops {
  display: flex;
  gap: 4px;
}
.bar-ops .el-button + .el-button {
  margin-left: 0;
}
.risk-badge {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 58px;
  padding: 5px 10px;
  border-radius: 12px;
}
.risk-badge.rb-success { background: #f0fdf4; }
.risk-badge.rb-warning { background: #fffbeb; }
.risk-badge.rb-danger { background: #fef2f2; }
.rb-num {
  font-size: 18px;
  font-weight: 800;
  line-height: 1.1;
}
.rb-success .rb-num { color: #16a34a; }
.rb-warning .rb-num { color: #d97706; }
.rb-danger .rb-num { color: #dc2626; }
.rb-label {
  font-size: 11px;
  color: #64748b;
}
.ddl {
  font-size: 12px;
  color: #64748b;
  width: 118px;
  text-align: center;
}
.bar-progress {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
}
.task-bar :deep(.el-progress-bar__outer),
.task-bar :deep(.el-progress-bar__inner) {
  border-radius: 0;
}

.risk-card {
  margin: 16px 0;
  padding: 12px 14px;
  border-radius: 10px;
  font-size: 13px;
}
.risk-card.success { background: #f0fdf4; border: 1px solid #bbf7d0; }
.risk-card.warning { background: #fffbeb; border: 1px solid #fde68a; }
.risk-card.danger { background: #fef2f2; border: 1px solid #fecaca; }
.risk-score { font-size: 14px; margin-bottom: 6px; display: flex; gap: 8px; align-items: center; }
.risk-formula { color: #64748b; line-height: 1.6; }
.section-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 18px 0 8px;
}
.subtask {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 7px 0;
  border-bottom: 1px dashed #e5e7eb;
}
.sub-side { display: flex; gap: 8px; align-items: center; }
.est { font-size: 12px; color: #94a3b8; }
.sub-add {
  display: flex;
  gap: 8px;
  margin-top: 12px;
  align-items: center;
}
.draft-item {
  display: flex;
  justify-content: space-between;
  padding: 8px 0;
  border-bottom: 1px dashed #e5e7eb;
}
</style>
