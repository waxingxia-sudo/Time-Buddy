<template>
  <view class="wrap">
    <!-- 月历总览 -->
    <view class="card">
      <view class="bar">
        <text class="nav" @click="stepMonth(-1)">←</text>
        <picker mode="date" :value="selected" @change="pickDate">
          <text class="cur">{{ viewYear }} 年 {{ viewMonth }} 月</text>
        </picker>
        <text class="nav" @click="stepMonth(1)">→</text>
        <view class="spacer" />
        <text class="today-btn" @click="goToday">今天</text>
      </view>

      <view class="week-head">
        <text v-for="w in weeks" :key="w" class="wh">{{ w }}</text>
      </view>
      <view v-for="(row, ri) in cellRows" :key="ri" class="grid-row">
        <view
          v-for="c in row"
          :key="c.date"
          class="cell"
          :class="{ out: !c.inMonth, sel: c.date === selected, today: c.isToday }"
          @click="pick(c)"
        >
          <text class="d">{{ c.day }}</text>
          <view class="dots">
            <text v-if="c.schedCount" class="dot dot-s" />
            <text v-if="c.ddlCount" class="dot dot-d" />
          </view>
        </view>
      </view>
      <view class="legend">
        <text class="dot dot-s" />
        <text class="lg">有日程</text>
        <text class="dot dot-d lg-gap" />
        <text class="lg">任务截止</text>
      </view>
    </view>

    <!-- 当日日程 -->
    <view class="card">
      <view class="card-title">{{ selectedTitle }} · 日程（{{ daySchedules.length }}）</view>
      <view v-if="!daySchedules.length" class="empty">这一天暂无日程</view>
      <view v-for="s in daySchedules" :key="s.id" class="sched">
        <view class="sched-left">
          <text class="time">{{ fmt(s.startTime).slice(11) }} ~ {{ fmt(s.endTime).slice(11) }}</text>
          <text class="name">{{ s.title }}</text>
        </view>
        <view class="sched-ops">
          <text class="src" :class="s.source === 'AI_PLAN' ? 'ai' : 'man'">{{ s.source === 'AI_PLAN' ? 'AI' : '手动' }}</text>
          <text v-if="s.status === 'PLANNED'" class="op done" @click.stop="markDone(s)">完成</text>
          <text class="op del" @click.stop="remove(s)">删</text>
        </view>
      </view>
    </view>

    <!-- 当日截止任务 -->
    <view class="card">
      <view class="card-title">当日截止任务（{{ dayDdls.length }}）</view>
      <view v-if="!dayDdls.length" class="empty">这一天没有任务截止</view>
      <view v-for="t in dayDdls" :key="t.id" class="ddl-row" @click="goTasks">
        <text class="tag" :class="t.riskScore >= 70 ? 'tag-high' : t.riskScore >= 40 ? 'tag-mid' : 'tag-low'">{{ Number(t.riskScore).toFixed(0) }}分</text>
        <text class="ddl-name">{{ t.title }}</text>
        <text class="ddl-time">{{ String(t.deadline).replace('T', ' ').slice(11, 16) }}</text>
      </view>
    </view>

    <!-- 新建 -->
    <view class="card">
      <view class="card-title">新建日程</view>
      <input v-model="form.title" class="ipt" placeholder="日程标题" />
      <view class="row">
        <text class="lbl">日期</text>
        <picker mode="date" :value="selected" @change="form.date = $event.detail.value">
          <view class="ipt picker">{{ form.date || selected }}</view>
        </picker>
      </view>
      <view class="row">
        <text class="lbl">开始</text>
        <picker mode="time" :value="form.start" @change="form.start = $event.detail.value">
          <view class="ipt picker">{{ form.start }}</view>
        </picker>
        <text class="lbl">结束</text>
        <picker mode="time" :value="form.end" @change="form.end = $event.detail.value">
          <view class="ipt picker">{{ form.end }}</view>
        </picker>
      </view>
      <button class="btn-primary" @click="save">保存日程（冲突会自动拦截）</button>
    </view>
  </view>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { api } from '@/api'
import { fmt } from '@/utils/format'

function pad(n) {
  return String(n).padStart(2, '0')
}
function todayStr() {
  const d = new Date()
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

const weeks = ['一', '二', '三', '四', '五', '六', '日']
const selected = ref(todayStr())
const monthSchedules = ref([])
const ddlTasks = ref([])
const ddlMap = ref({})
const form = reactive({ title: '', date: '', start: '09:00', end: '10:00' })

const viewYear = computed(() => Number(selected.value.slice(0, 4)))
const viewMonth = computed(() => Number(selected.value.slice(5, 7)))
const monthRange = computed(() => {
  const y = viewYear.value
  const m = viewMonth.value
  const lastDay = new Date(y, m, 0).getDate()
  return { first: `${y}-${pad(m)}-01`, last: `${y}-${pad(m)}-${pad(lastDay)}` }
})

/** 整月网格：前后补齐成整周，跨月日期置灰不可点 */
const cellRows = computed(() => {
  const y = viewYear.value
  const m = viewMonth.value
  const schedMap = {}
  for (const s of monthSchedules.value) {
    const k = String(s.scheduleDate || String(s.startTime).slice(0, 10))
    schedMap[k] = (schedMap[k] || 0) + 1
  }
  const firstDow = (new Date(y, m - 1, 1).getDay() + 6) % 7 // 周一=0
  const daysInMonth = new Date(y, m, 0).getDate()
  const total = Math.ceil((firstDow + daysInMonth) / 7) * 7
  const flat = []
  for (let i = 0; i < total; i++) {
    const d = new Date(y, m - 1, i - firstDow + 1)
    const date = `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
    flat.push({
      date,
      day: d.getDate(),
      inMonth: d.getMonth() === m - 1,
      isToday: date === todayStr(),
      schedCount: schedMap[date] || 0,
      ddlCount: ddlMap.value[date] || 0,
    })
  }
  const rows = []
  for (let i = 0; i < flat.length; i += 7) {
    rows.push(flat.slice(i, i + 7))
  }
  return rows
})

const selectedTitle = computed(() => {
  const d = new Date(selected.value.replace(/-/g, '/'))
  return `${d.getMonth() + 1}月${d.getDate()}日 周${'日一二三四五六'[d.getDay()]}`
})

const daySchedules = computed(() =>
  monthSchedules.value
    .filter((s) => String(s.scheduleDate || String(s.startTime).slice(0, 10)) === selected.value)
    .sort((a, b) => String(a.startTime).localeCompare(String(b.startTime))),
)

const dayDdls = computed(() =>
  ddlTasks.value.filter((t) => String(t.deadline).slice(0, 10) === selected.value),
)

async function loadMonth() {
  const { first, last } = monthRange.value
  const res = await api.scheduleRange(first, last)
  monthSchedules.value = res.data
}

async function loadDdls() {
  const res = await api.taskPage({ page: 1, size: 100 })
  const list = (res.data.records || []).filter((t) => t.deadline && t.status !== 'CANCELLED')
  ddlTasks.value = list
  const map = {}
  for (const t of list) {
    const k = String(t.deadline).slice(0, 10)
    map[k] = (map[k] || 0) + 1
  }
  ddlMap.value = map
}

function pick(c) {
  if (!c.inMonth) return
  selected.value = c.date
}

function stepMonth(delta) {
  const d = new Date(viewYear.value, viewMonth.value - 1 + delta, 1)
  const y = d.getFullYear()
  const m = d.getMonth() + 1
  const day = Math.min(Number(selected.value.slice(8, 10)), new Date(y, m, 0).getDate())
  selected.value = `${y}-${pad(m)}-${pad(day)}`
}

function pickDate(e) {
  selected.value = e.detail.value
}

function goToday() {
  selected.value = todayStr()
}

// 月份变化时重新拉取整月日程
watch(() => selected.value.slice(0, 7), loadMonth)

async function save() {
  if (!form.title.trim()) {
    uni.showToast({ title: '请填写标题', icon: 'none' })
    return
  }
  const date = form.date || selected.value
  await api.scheduleCreate({
    title: form.title,
    startTime: `${date} ${form.start}:00`,
    endTime: `${date} ${form.end}:00`,
  })
  uni.showToast({ title: '已创建', icon: 'success' })
  form.title = ''
  form.date = ''
  loadMonth()
}

function markDone(s) {
  api.scheduleStatus(s.id, 'DONE').then(() => {
    uni.showToast({ title: '已完成', icon: 'success' })
    loadMonth()
  })
}

function remove(s) {
  uni.showModal({
    title: '删除确认',
    content: `删除日程「${s.title}」？`,
    success: async (r) => {
      if (r.confirm) {
        await api.scheduleDelete(s.id)
        loadMonth()
      }
    },
  })
}

function goTasks() {
  uni.switchTab({ url: '/pages/tasks/tasks' })
}

onShow(() => {
  loadMonth()
  loadDdls()
})
</script>

<style scoped>
.bar {
  display: flex;
  align-items: center;
  gap: 24rpx;
}
.nav {
  font-size: 36rpx;
  color: #5b5bd6;
  padding: 0 10rpx;
}
.cur {
  font-size: 32rpx;
  font-weight: 700;
}
.spacer {
  flex: 1;
}
.today-btn {
  color: #5b5bd6;
  font-size: 26rpx;
}
.week-head {
  display: flex;
  margin-top: 16rpx;
}
.wh {
  flex: 1;
  text-align: center;
  font-size: 22rpx;
  color: #94a3b8;
}
.grid-row {
  display: flex;
}
.cell {
  flex: 1;
  height: 92rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border-radius: 14rpx;
}
.cell.out {
  opacity: 0.35;
}
.cell.today .d {
  color: #5b5bd6;
  font-weight: 700;
  border-bottom: 3rpx solid #5b5bd6;
}
.cell.sel {
  background: #5b5bd6;
}
.cell.sel .d {
  color: #ffffff;
  font-weight: 700;
  border-bottom: none;
}
.d {
  font-size: 26rpx;
  color: #1e293b;
  line-height: 1.3;
}
.dots {
  display: flex;
  gap: 6rpx;
  height: 14rpx;
  margin-top: 4rpx;
}
.dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  display: inline-block;
}
.dot-s {
  background: #5b5bd6;
}
.dot-d {
  background: #f59e0b;
}
.legend {
  display: flex;
  align-items: center;
  gap: 10rpx;
  margin-top: 14rpx;
  justify-content: center;
}
.lg {
  font-size: 22rpx;
  color: #94a3b8;
  margin-right: 12rpx;
}
.lg-gap {
  margin-left: 16rpx;
}
.sched {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.sched:last-child {
  border-bottom: none;
}
.time {
  display: block;
  font-size: 24rpx;
  color: #5b5bd6;
  font-weight: 600;
}
.name {
  font-size: 28rpx;
  color: #1e293b;
}
.sched-ops {
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.src {
  font-size: 20rpx;
  padding: 2rpx 10rpx;
  border-radius: 8rpx;
}
.src.ai {
  background: #f0effc;
  color: #5b5bd6;
}
.src.man {
  background: #f1f5f9;
  color: #64748b;
}
.op {
  font-size: 24rpx;
  padding: 4rpx 14rpx;
  border-radius: 10rpx;
}
.op.done {
  color: #16a34a;
  border: 1rpx solid #16a34a;
}
.op.del {
  color: #dc2626;
  border: 1rpx solid #dc2626;
}
.ddl-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 14rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.ddl-row:last-child {
  border-bottom: none;
}
.ddl-name {
  flex: 1;
  font-size: 27rpx;
  color: #1e293b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ddl-time {
  font-size: 24rpx;
  color: #64748b;
}
.ipt {
  background: #f5f6fa;
  border-radius: 12rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 16rpx;
  font-size: 27rpx;
}
.ipt.picker {
  color: #1e293b;
  flex: 1;
  margin-bottom: 0;
}
.row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.lbl {
  width: 80rpx;
  font-size: 26rpx;
  color: #64748b;
  flex-shrink: 0;
}
</style>
