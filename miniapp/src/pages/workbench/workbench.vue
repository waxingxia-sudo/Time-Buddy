<template>
  <view class="wrap">
    <!-- 统计 -->
    <view class="stats">
      <view class="stat">
        <view class="s-ico s-warn">📋</view>
        <text class="num warn">{{ data.stats.todoCount || 0 }}</text>
        <text class="label">待开始</text>
      </view>
      <view class="stat">
        <view class="s-ico s-info">⚡</view>
        <text class="num info">{{ data.stats.inProgressCount || 0 }}</text>
        <text class="label">进行中</text>
      </view>
      <view class="stat">
        <view class="s-ico s-danger">🔥</view>
        <text class="num danger">{{ data.stats.highRiskCount || 0 }}</text>
        <text class="label">高风险</text>
      </view>
      <view class="stat">
        <view class="s-ico s-ok">⏱️</view>
        <text class="num ok">{{ data.stats.plannedMinutesToday || 0 }}</text>
        <text class="label">已安排(分)</text>
      </view>
    </view>

    <!-- 一句话建任务 -->
    <view class="card">
      <view class="card-title">一句话建任务</view>
      <textarea v-model="nlText" class="nl-ipt" placeholder="例如：我两周后要考信息安全，还没开始复习" />
      <button class="btn-primary" :disabled="nlLoading" @click="nlParse">
        {{ nlLoading ? 'AI 识别中…' : 'AI 识别并填单' }}
      </button>
      <view class="nl-tip">AI 解析出标题 / DDL / 类型 / 预估耗时，确认前可修改</view>
    </view>

    <!-- 快捷入口 -->
    <view class="card">
      <view class="grid">
        <view class="grid-item" @click="goPlanning">
          <view class="gi-tile t-plan">🪄</view>
          <text class="gi-name">AI 规划</text>
        </view>
        <view class="grid-item" @click="goKnowledge">
          <view class="gi-tile t-kb">📚</view>
          <text class="gi-name">知识库</text>
        </view>
        <view class="grid-item" @click="goTab('/pages/tasks/tasks')">
          <view class="gi-tile t-task">📋</view>
          <text class="gi-name">全部任务</text>
        </view>
        <view class="grid-item" @click="goTab('/pages/calendar/calendar')">
          <view class="gi-tile t-cal">📅</view>
          <text class="gi-name">日历</text>
        </view>
      </view>
    </view>

    <!-- 今日任务 -->
    <view class="card">
      <view class="card-title">今日截止</view>
      <view v-if="!data.dueToday || !data.dueToday.length" class="empty">今天没有截止任务，轻松一天</view>
      <view v-for="t in data.dueToday" :key="t.id" class="task-row">
        <view class="task-left" @click="goTab('/pages/tasks/tasks')">
          <text class="tag" :class="riskCls(t.riskScore)">{{ riskText(t.riskScore) }}</text>
          <text class="task-name">{{ t.title }}</text>
        </view>
        <text class="btn-done" @click.stop="complete(t)">完成</text>
      </view>
    </view>

    <!-- 高风险 DDL -->
    <view class="card">
      <view class="card-title">高风险 DDL（≥40 分）</view>
      <view v-if="!data.highRisk || !data.highRisk.length" class="empty">暂无高风险任务 👍</view>
      <view v-for="t in data.highRisk" :key="t.id" class="task-row">
        <view class="task-left">
          <text class="tag" :class="riskCls(t.riskScore)">{{ Number(t.riskScore).toFixed(0) }}分</text>
          <text class="task-name">{{ t.title }}</text>
        </view>
        <text class="ddl">{{ fmt(t.deadline) }}</text>
      </view>
    </view>

    <!-- AI 每日建议 -->
    <view class="card">
      <view class="card-title">AI 每日建议</view>
      <view v-if="advice" class="advice">{{ advice }}</view>
      <view v-else class="empty">点击按钮获取今日建议</view>
      <button class="btn-primary" :disabled="adviceLoading" @click="getAdvice">
        {{ adviceLoading ? '生成中…' : advice ? '刷新建议' : '获取今日建议' }}
      </button>
      <view v-if="advice && adviceSource === 'RULE'" class="rule-hint">（未配置大模型，来自规则算法）</view>
    </view>

    <!-- 未来 7 天 -->
    <view class="card">
      <view class="card-title">未来 7 天截止</view>
      <view v-if="!data.upcomingDdl || !data.upcomingDdl.length" class="empty">未来 7 天没有截止任务</view>
      <view v-for="t in data.upcomingDdl" :key="t.id" class="task-row">
        <text class="task-name">{{ t.title }}</text>
        <text class="ddl">{{ fmt(t.deadline) }}</text>
      </view>
    </view>

    <!-- 一句话建任务 · 确认弹层 -->
    <view v-if="showConfirm" class="mask" @click="showConfirm = false">
      <view class="modal" @click.stop>
        <view class="modal-title">确认任务信息（可修改）</view>
        <view class="src-hint">由 AI 从「{{ srcText }}」识别</view>
        <input v-model="draft.title" class="ipt" placeholder="任务标题" />
        <picker :range="typeNames" @change="draft.taskType = typeKeys[$event.detail.value]">
          <view class="ipt picker">类型：{{ TYPES[draft.taskType] }}</view>
        </picker>
        <view class="row">
          <text class="lbl">优先级</text>
          <radio-group class="radios" @change="draft.priority = Number($event.detail.value)">
            <label v-for="p in [1, 2, 3]" :key="p" class="radio">
              <radio :value="String(p)" :checked="draft.priority === p" color="#5B5BD6" style="transform: scale(0.8)" />{{ PRIORITY[p] }}
            </label>
          </radio-group>
        </view>
        <view class="row">
          <text class="lbl">截止</text>
          <picker mode="date" :value="datePart(draft.deadline)" @change="setD($event)">
            <view class="ipt picker">{{ draft.deadline ? fmt(draft.deadline) : '选择日期（可留空）' }}</view>
          </picker>
          <text v-if="draft.deadline" class="clr" @click="draft.deadline = ''">清空</text>
        </view>
        <view v-if="draft.deadline" class="row">
          <text class="lbl">时间</text>
          <picker mode="time" :value="timePart(draft.deadline)" @change="setT($event)">
            <view class="ipt picker">{{ timePart(draft.deadline) }}</view>
          </picker>
        </view>
        <view class="row">
          <text class="lbl">预计</text>
          <input v-model="draft.estimatedMinutes" class="ipt small" type="number" placeholder="分钟" />
        </view>
        <textarea v-model="draft.description" class="ipt area" placeholder="描述（选填）" />
        <view class="risk-prev" :class="estCls">预估风险 {{ estRisk }} 分（{{ estLevel }}），入库后以后端计算为准</view>
        <view class="modal-btns">
          <button class="btn ghost" @click="showConfirm = false">取消</button>
          <button class="btn-primary btn" @click="confirmCreate">确认创建</button>
        </view>
      </view>
    </view>

    <!-- 新手功能导览 -->
    <tour-modal :visible="tourVisible" @close="closeTour" />
  </view>
</template>

<script setup>
import { ref, computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { api } from '@/api'
import { useUserStore } from '@/stores/user'
import { riskTag, fmt, PRIORITY, TASK_TYPES } from '@/utils/format'

const store = useUserStore()
const data = ref({ stats: {} })
const advice = ref('')
const adviceSource = ref('')
const adviceLoading = ref(false)

// 一句话建任务
const TYPES = TASK_TYPES
const typeKeys = Object.keys(TYPES)
const typeNames = Object.values(TYPES)
const nlText = ref('')
const nlLoading = ref(false)
const showConfirm = ref(false)
const srcText = ref('')
const draft = ref({ title: '', taskType: 'ASSIGNMENT', priority: 2, deadline: '', estimatedMinutes: '', description: '' })
const tourVisible = ref(false)

function closeTour() {
  tourVisible.value = false
  uni.setStorageSync('tour_seen', 'v1')
}

function riskCls(v) {
  return riskTag(v) === 'success' ? 'tag-low' : riskTag(v) === 'warning' ? 'tag-mid' : 'tag-high'
}
function riskText(v) {
  const n = Number(v) || 0
  return n < 40 ? '低' : n < 70 ? '中' : '高'
}

async function load() {
  if (!store.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/login' })
    return
  }
  store.fetchProfile()
  try {
    const res = await api.workbenchToday()
    data.value = res.data
  } catch (e) {
    /* ignore */
  }
}

async function getAdvice() {
  adviceLoading.value = true
  try {
    const res = await api.dailyAdvice()
    advice.value = res.data.advice
    adviceSource.value = res.data.source
  } catch (e) {
    /* ignore */
  } finally {
    adviceLoading.value = false
  }
}

function complete(t) {
  api.taskStatus(t.id, 'COMPLETED').then(() => {
    uni.showToast({ title: '完成 +5 积分', icon: 'success' })
    load()
  })
}

function goPlanning() {
  uni.switchTab({ url: '/pages/planning/planning' })
}
function goKnowledge() {
  uni.navigateTo({ url: '/pages/knowledge/knowledge' })
}
function goTab(url) {
  uni.switchTab({ url })
}

// ---------- 一句话建任务 ----------

async function nlParse() {
  const text = nlText.value.trim()
  if (!text) {
    uni.showToast({ title: '先写一句话描述任务', icon: 'none' })
    return
  }
  nlLoading.value = true
  try {
    const res = await api.parseTask(text)
    const d = res.data.draft || {}
    srcText.value = text
    draft.value = {
      title: d.title || text,
      taskType: d.taskType || 'ASSIGNMENT',
      priority: Number(d.priority) || 2,
      // 后端返回 "yyyy-MM-dd HH:mm:ss"，统一成 ISO "T" 格式方便日期/时间选择器
      deadline: d.deadline ? String(d.deadline).replace(' ', 'T') : '',
      estimatedMinutes: d.estimatedMinutes == null ? '' : String(d.estimatedMinutes),
      description: d.description || '',
    }
    showConfirm.value = true
  } catch (e) {
    /* 请求层已 toast 错误 */
  } finally {
    nlLoading.value = false
  }
}

function datePart(dt) {
  return dt ? String(dt).slice(0, 10) : ''
}
function timePart(dt) {
  return dt ? String(dt).slice(11, 16) : '09:00'
}
function setD(e) {
  draft.value.deadline = e.detail.value + 'T' + timePart(draft.value.deadline || '') + ':00'
}
function setT(e) {
  draft.value.deadline = datePart(draft.value.deadline) + 'T' + e.detail.value + ':00'
}

/** 与后端 RiskCalculator 同公式的新建场景预览（progress=0, 无 DDL 记 0 分） */
const estRisk = computed(() => {
  const est = Number(draft.value.estimatedMinutes) || 60
  if (!draft.value.deadline) return 0
  const remain = (new Date(draft.value.deadline).getTime() - Date.now()) / 60000
  const u = remain <= 0 ? 100 : Math.min(100, (est / remain) * 100)
  const w = Math.min(100, (est / 600.0) * 100)
  const p = 100
  return Math.round(Math.max(0, Math.min(100, 0.4 * u + 0.35 * w + 0.25 * p)) * 100) / 100
})
const estLevel = computed(() => (estRisk.value < 40 ? '低' : estRisk.value < 70 ? '中' : '高'))
const estCls = computed(() => (estRisk.value < 40 ? 'lv-low' : estRisk.value < 70 ? 'lv-mid' : 'lv-high'))

async function confirmCreate() {
  const f = draft.value
  if (!f.title.trim()) {
    uni.showToast({ title: '请填写标题', icon: 'none' })
    return
  }
  const payload = {
    title: f.title.trim(),
    taskType: f.taskType,
    priority: f.priority,
    deadline: f.deadline || null,
    estimatedMinutes: f.estimatedMinutes ? Number(f.estimatedMinutes) : null,
    description: f.description || null,
  }
  try {
    const res = await api.taskCreate(payload)
    const r = res.data && res.data.riskScore != null ? Number(res.data.riskScore).toFixed(0) : '?'
    uni.showToast({ title: `已创建，风险 ${r} 分`, icon: 'success' })
    showConfirm.value = false
    nlText.value = ''
    load()
  } catch (e) {
    /* 请求层已 toast */
  }
}

onShow(() => {
  load()
  // 登录后首次进入工作台，弹出功能导览（看过一次不再弹，「我的」可重看）
  if (store.isLoggedIn && !uni.getStorageSync('tour_seen')) {
    tourVisible.value = true
  }
})
</script>

<style scoped>
.wrap {
  padding-bottom: 40rpx;
}
.stats {
  display: flex;
  margin: 20rpx 24rpx;
  background: #ffffff;
  border-radius: 24rpx;
  padding: 26rpx 0;
  box-shadow: 0 6rpx 24rpx -8rpx rgba(30, 27, 75, 0.08);
}
.stat {
  flex: 1;
  text-align: center;
}
.s-ico {
  width: 56rpx;
  height: 56rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  margin: 0 auto 10rpx;
}
.s-warn { background: #fef3c7; }
.s-info { background: #e0e7ff; }
.s-danger { background: #fee2e2; }
.s-ok { background: #dcfce7; }
.stat .num {
  display: block;
  font-size: 36rpx;
  font-weight: 800;
}
.stat .label {
  font-size: 22rpx;
  color: #64748b;
}
.num.ok {
  color: #16a34a;
}
.num.warn {
  color: #d97706;
}
.num.info {
  color: #5b5bd6;
}
.num.danger {
  color: #dc2626;
}
.grid {
  display: flex;
}
.grid-item {
  flex: 1;
  text-align: center;
}
.gi-tile {
  width: 84rpx;
  height: 84rpx;
  border-radius: 24rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 40rpx;
  margin: 0 auto 10rpx;
}
.t-plan { background: #f0effc; }
.t-kb { background: #e0f2fe; }
.t-task { background: #fef3c7; }
.t-cal { background: #dcfce7; }
.gi-name {
  font-size: 24rpx;
  color: #475569;
  display: block;
}
.task-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 14rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.task-row:last-child {
  border-bottom: none;
}
.task-left {
  display: flex;
  align-items: center;
  min-width: 0;
  flex: 1;
}
.task-name {
  font-size: 27rpx;
  color: #1e293b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.btn-done {
  color: #16a34a;
  font-size: 26rpx;
  padding: 6rpx 16rpx;
  border: 1rpx solid #16a34a;
  border-radius: 10rpx;
  flex-shrink: 0;
}
.ddl {
  font-size: 22rpx;
  color: #64748b;
  flex-shrink: 0;
}
.advice {
  font-size: 27rpx;
  line-height: 1.7;
  color: #334155;
  margin-bottom: 16rpx;
  white-space: pre-wrap;
}
.rule-hint {
  margin-top: 12rpx;
  font-size: 22rpx;
  color: #94a3b8;
}
.nl-ipt {
  background: #f5f6fa;
  border-radius: 12rpx;
  padding: 16rpx;
  height: 120rpx;
  font-size: 27rpx;
  width: 100%;
  box-sizing: border-box;
  margin-bottom: 16rpx;
}
.nl-tip {
  margin-top: 12rpx;
  font-size: 22rpx;
  color: #94a3b8;
}
.mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.45);
  z-index: 99;
  display: flex;
  align-items: flex-end;
}
.modal {
  background: #ffffff;
  width: 100%;
  border-radius: 28rpx 28rpx 0 0;
  padding: 32rpx 32rpx 60rpx;
  max-height: 82vh;
  overflow-y: auto;
  box-sizing: border-box;
}
.modal-title {
  font-size: 32rpx;
  font-weight: 700;
  margin-bottom: 8rpx;
}
.src-hint {
  font-size: 22rpx;
  color: #94a3b8;
  margin-bottom: 20rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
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
}
.ipt.small {
  flex: 0 0 200rpx;
}
.ipt.area {
  height: 100rpx;
}
.row {
  display: flex;
  align-items: center;
  gap: 16rpx;
}
.row .ipt {
  flex: 1;
}
.lbl {
  width: 90rpx;
  font-size: 26rpx;
  color: #64748b;
  flex-shrink: 0;
}
.radios {
  display: flex;
}
.radio {
  margin-right: 12rpx;
  font-size: 26rpx;
}
.clr {
  font-size: 24rpx;
  color: #dc2626;
  padding: 8rpx;
  flex-shrink: 0;
}
.risk-prev {
  font-size: 24rpx;
  padding: 14rpx 16rpx;
  border-radius: 10rpx;
  margin-bottom: 16rpx;
}
.risk-prev.lv-low {
  background: #e8f7ee;
  color: #16a34a;
}
.risk-prev.lv-mid {
  background: #fef3c7;
  color: #d97706;
}
.risk-prev.lv-high {
  background: #fee2e2;
  color: #dc2626;
}
.modal-btns {
  display: flex;
  gap: 16rpx;
  margin-top: 12rpx;
}
.btn {
  flex: 1;
  font-size: 27rpx;
  border-radius: 12rpx;
}
.btn.ghost {
  background: #f1f5f9;
  color: #475569;
}
.btn.ghost::after {
  border: none;
}
</style>
