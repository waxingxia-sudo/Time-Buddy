<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api'
import { fmt, toDateStr } from '@/utils/format'

const mode = ref('week')
const current = ref(new Date())
const schedules = ref([])
const tasks = ref([])

const dialog = reactive({ visible: false, title: '', taskId: null, range: [] })

const dayStr = computed(() => toDateStr(current.value))

function weekDates(date) {
  const d = new Date(date)
  const day = (d.getDay() + 6) % 7 // 周一为 0
  const monday = new Date(d)
  monday.setDate(d.getDate() - day)
  return Array.from({ length: 7 }, (_, i) => {
    const x = new Date(monday)
    x.setDate(monday.getDate() + i)
    return x
  })
}

async function load() {
  let from
  let to
  if (mode.value === 'day') {
    from = toDateStr(current.value)
    to = from
  } else if (mode.value === 'week') {
    const ws = weekDates(current.value)
    from = toDateStr(ws[0])
    to = toDateStr(ws[6])
  } else {
    const first = new Date(current.value.getFullYear(), current.value.getMonth(), 1)
    const last = new Date(current.value.getFullYear(), current.value.getMonth() + 1, 0)
    from = toDateStr(first)
    to = toDateStr(last)
  }
  const res = await api.scheduleRange(from, to)
  schedules.value = res.data
}

function step(delta) {
  const d = new Date(current.value)
  if (mode.value === 'day') d.setDate(d.getDate() + delta)
  else if (mode.value === 'week') d.setDate(d.getDate() + delta * 7)
  else d.setMonth(d.getMonth() + delta)
  current.value = d
  load()
}

function dayItems(dateStr) {
  return schedules.value.filter((s) => toDateStr(s.startTime) === dateStr)
}

function openAdd(dateStr) {
  dialog.title = ''
  dialog.taskId = null
  const base = new Date(dateStr + ' 09:00:00')
  const end = new Date(base.getTime() + 3600000)
  dialog.range = [fmtLocal(base), fmtLocal(end)]
  dialog.visible = true
}

function fmtLocal(d) {
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:00`
}

async function save() {
  if (!dialog.title.trim() || !dialog.range?.length) {
    ElMessage.warning('请填写标题与时间')
    return
  }
  await api.scheduleCreate({
    title: dialog.title,
    taskId: dialog.taskId || null,
    startTime: dialog.range[0],
    endTime: dialog.range[1],
  })
  ElMessage.success('日程已创建')
  dialog.visible = false
  load()
}

function markDone(s) {
  api.scheduleStatus(s.id, 'DONE').then(() => {
    ElMessage.success('已完成')
    load()
  })
}

function remove(s) {
  ElMessageBox.confirm(`删除日程「${s.title}」？`, '删除确认', { type: 'warning' })
    .then(async () => {
      await api.scheduleDelete(s.id)
      load()
    })
    .catch(() => {})
}

async function loadTasks() {
  const res = await api.taskPage({ page: 1, size: 100, status: 'TODO' })
  tasks.value = res.data.records
}

onMounted(() => {
  load()
  loadTasks()
})
</script>

<template>
  <div>
    <el-card class="page-card">
      <div class="bar">
        <el-radio-group v-model="mode" @change="load">
          <el-radio-button value="day">日</el-radio-button>
          <el-radio-button value="week">周</el-radio-button>
          <el-radio-button value="month">月</el-radio-button>
        </el-radio-group>
        <el-button :icon="'ArrowLeft'" circle @click="step(-1)" />
        <span class="cur">{{ mode === 'month' ? dayStr.slice(0, 7) : dayStr }}</span>
        <el-button :icon="'ArrowRight'" circle @click="step(1)" />
        <div class="spacer" />
        <el-button type="primary" @click="openAdd(dayStr)">
          <el-icon><Plus /></el-icon>新建日程
        </el-button>
      </div>
    </el-card>

    <!-- 日视图 -->
    <el-card v-if="mode === 'day'" class="page-card">
      <template #header><b>{{ dayStr }} 的安排</b></template>
      <el-empty v-if="!dayItems(dayStr).length" description="今天暂无日程" />
      <div v-for="s in dayItems(dayStr)" :key="s.id" class="sched">
        <div>
          <b>{{ fmt(s.startTime) }}</b> ~ {{ fmt(s.endTime) }}
          <el-tag size="small" class="ml8" :type="s.source === 'AI_PLAN' ? 'primary' : 'info'">
            {{ s.source === 'AI_PLAN' ? 'AI 规划' : '手动' }}
          </el-tag>
          <span class="ml8">{{ s.title }}</span>
        </div>
        <div>
          <el-button size="small" type="success" plain @click="markDone(s)">完成</el-button>
          <el-button size="small" type="danger" plain @click="remove(s)">删除</el-button>
        </div>
      </div>
    </el-card>

    <!-- 周视图 -->
    <div v-else-if="mode === 'week'" class="week">
      <el-card v-for="d in weekDates(current)" :key="d" class="page-card day-col">
        <template #header>
          <div class="day-head" :class="{ today: toDateStr(d) === toDateStr(new Date()) }">
            {{ toDateStr(d).slice(5) }}
            <el-button size="small" text type="primary" @click="openAdd(toDateStr(d))">＋</el-button>
          </div>
        </template>
        <div v-for="s in dayItems(toDateStr(d))" :key="s.id" class="sched-item" @click="remove(s)">
          <div class="time">{{ fmt(s.startTime).slice(11) }}</div>
          <div class="name">{{ s.title }}</div>
        </div>
        <div v-if="!dayItems(toDateStr(d)).length" class="empty-day">—</div>
      </el-card>
    </div>

    <!-- 月视图 -->
    <el-card v-else class="page-card">
      <el-calendar v-model="current">
        <template #date-cell="{ data }">
          <div class="cell">
            <div class="cell-day">{{ data.day.slice(8) }}</div>
            <div v-for="s in dayItems(data.day).slice(0, 3)" :key="s.id" class="cell-item">
              {{ fmt(s.startTime).slice(11, 16) }} {{ s.title }}
            </div>
            <div v-if="dayItems(data.day).length > 3" class="cell-more">…共 {{ dayItems(data.day).length }} 项</div>
          </div>
        </template>
      </el-calendar>
    </el-card>

    <el-dialog v-model="dialog.visible" title="新建日程" width="480px">
      <el-form label-width="80px">
        <el-form-item label="标题" required>
          <el-input v-model="dialog.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="关联任务">
          <el-select v-model="dialog.taskId" clearable filterable placeholder="可不选">
            <el-option v-for="t in tasks" :key="t.id" :label="t.title" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="时间段" required>
          <el-date-picker
            v-model="dialog.range"
            type="datetimerange"
            value-format="YYYY-MM-DD HH:mm:ss"
            start-placeholder="开始"
            end-placeholder="结束"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.bar { display: flex; align-items: center; gap: 14px; }
.spacer { flex: 1; }
.cur { font-weight: 600; font-size: 16px; }
.sched {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 0;
  border-bottom: 1px dashed #e5e7eb;
}
.sched:last-child { border-bottom: none; }
.ml8 { margin-left: 8px; }
.week { display: flex; gap: 12px; }
.day-col { flex: 1; min-height: 320px; }
.day-head { display: flex; justify-content: space-between; font-weight: 600; }
.day-head.today { color: #5b5bd6; }
.sched-item {
  background: #f0effc;
  border-radius: 8px;
  padding: 8px;
  margin-bottom: 8px;
  cursor: pointer;
}
.sched-item .time { font-size: 12px; color: #5b5bd6; font-weight: 600; }
.sched-item .name { font-size: 13px; margin-top: 2px; }
.empty-day { color: #cbd5e1; text-align: center; }
.cell { min-height: 64px; }
.cell-day { font-weight: 600; }
.cell-item {
  font-size: 11px;
  color: #5b5bd6;
  background: #f0effc;
  border-radius: 4px;
  padding: 1px 4px;
  margin-top: 2px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.cell-more { font-size: 11px; color: #94a3b8; margin-top: 2px; }
</style>
