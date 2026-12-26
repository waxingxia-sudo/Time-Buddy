<template>
  <view class="wrap">
    <view v-if="!llmAvailable" class="alert">未配置 DEEPSEEK_API_KEY，AI 规划暂不可用（后端会返回友好提示）</view>

    <!-- 发起规划 -->
    <view class="card">
      <view class="card-title">描述你的规划目标</view>
      <textarea
        v-model="goal"
        class="goal-ipt"
        placeholder="例如：下周有软件工程考试和高数作业要交，帮我安排未来一周的复习计划"
      />
      <view class="opts">
        <checkbox :checked="replan" @tap="replan = !replan" color="#5B5BD6" style="transform: scale(0.8)" />
        <text class="opt-label" @tap="replan = !replan">基于反馈重规划（REPLAN）</text>
        <view class="spacer" />
        <button class="btn-primary btn-go" :disabled="starting || !llmAvailable" @click="start">
          {{ starting ? '发起中…' : '开始规划' }}
        </button>
      </view>
    </view>

    <!-- Agent 进度 -->
    <view v-if="session" class="card">
      <view class="card-title">
        Agent 执行进度
        <text class="tag" :class="session.status === 'RUNNING' ? 'tag-info' : session.status === 'FINISHED' ? 'tag-low' : 'tag-high'">
          {{ session.status === 'RUNNING' ? '执行中…' : session.status === 'FINISHED' ? '已完成' : '失败' }}
        </text>
      </view>
      <view v-for="r in ROLES" :key="r.key" class="role">
        <view class="role-head">
          <text class="dot" :class="roleMsg(r.key) ? 'on' : ''" />
          <text class="role-name">{{ r.name }}</text>
        </view>
        <text class="role-sum">{{ roleMsg(r.key) ? roleMsg(r.key).content : session.status === 'RUNNING' ? '等待中…' : '—' }}</text>
      </view>
    </view>

    <!-- 方案 -->
    <view v-if="plan" class="card">
      <view class="card-title">
        规划方案
        <text class="tag" :class="plan.plan.status === 'PENDING' ? 'tag-mid' : plan.plan.status === 'APPLIED' ? 'tag-low' : 'tag-info'">
          {{ PLAN_STATUS[plan.plan.status] }}
        </text>
      </view>
      <view class="plan-title">{{ plan.content.planTitle }}</view>
      <view v-if="plan.content.advice" class="advice">💡 {{ plan.content.advice }}</view>
      <view v-if="plan.content.warnings && plan.content.warnings.length" class="warn-box">
        校验提示：{{ plan.content.warnings.join('；') }}
      </view>
      <view v-if="plan.content.evaluation" class="eval">评估：{{ plan.content.evaluation }}</view>

      <view class="sec">日程安排（{{ (plan.content.scheduleItems || []).length }} 条）</view>
      <view v-for="(s, i) in plan.content.scheduleItems" :key="i" class="sched-item">
        <text class="sched-time">{{ s.startTime.slice(5, 16) }} ~ {{ s.endTime.slice(11, 16) }}</text>
        <text class="sched-name">{{ s.title }}</text>
      </view>

      <template v-if="plan.content.subtaskDrafts && plan.content.subtaskDrafts.length">
        <view class="sec">子任务草案（确认后写入）</view>
        <view v-for="d in plan.content.subtaskDrafts" :key="d.taskId" class="draft">
          <view class="draft-task">「{{ d.taskTitle }}」</view>
          <text v-for="(s, i) in d.subtasks" :key="i" class="tag tag-info draft-tag">{{ s.title }}（{{ s.estimatedMinutes }}min）</text>
        </view>
      </template>

      <template v-if="plan.content.risks && plan.content.risks.length">
        <view class="sec">DDL 风险提示</view>
        <view v-for="r in plan.content.risks" :key="r.taskId" class="risk-line">
          <text class="tag tag-high">{{ Number(r.riskScore).toFixed(0) }}分</text>
          {{ r.title }}
        </view>
      </template>

      <view v-if="plan.plan.status === 'PENDING'" class="plan-btns">
        <button class="btn-primary btn" @click="confirmPlan">✓ 确认写入日程</button>
        <button class="btn reject" @click="rejectPlan">✗ 拒绝</button>
      </view>
    </view>

    <!-- 历史 -->
    <view class="card">
      <view class="card-title">规划历史</view>
      <view v-if="!history.length" class="empty">还没有规划记录</view>
      <view v-for="h in history" :key="h.id" class="hist" @click="viewSession(h.id)">
        <view class="hist-left">
          <text class="hist-title">{{ h.title }}</text>
          <text class="hist-time">{{ (h.createTime || '').replace('T', ' ').slice(0, 16) }}</text>
        </view>
        <text class="tag" :class="h.status === 'FINISHED' ? 'tag-low' : h.status === 'RUNNING' ? 'tag-info' : 'tag-high'">{{ h.status }}</text>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow, onUnload } from '@dcloudio/uni-app'
import { api } from '@/api'
import { PLAN_STATUS } from '@/utils/format'

const ROLES = [
  { key: 'DEADLINE', name: 'Deadline Agent · DDL 风险评估' },
  { key: 'STUDY', name: 'Study Agent · 任务拆解' },
  { key: 'TIME', name: 'Time Agent · 时间安排' },
  { key: 'DECISION', name: 'Decision Agent · 方案权衡' },
  { key: 'ORCHESTRATOR', name: '总控 Agent · 校验汇总' },
]

const llmAvailable = ref(true)
const goal = ref('')
const replan = ref(false)
const starting = ref(false)
const session = ref(null)
const messages = ref([])
const plan = ref(null)
const history = ref([])
let sessionId = null
let timer = null

function roleMsg(role) {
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
  const h = await api.agentSessions()
  history.value = h.data
}

async function start() {
  if (!goal.value.trim()) {
    uni.showToast({ title: '请描述规划目标', icon: 'none' })
    return
  }
  starting.value = true
  plan.value = null
  session.value = null
  messages.value = []
  try {
    const res = await api.planning(goal.value.trim(), replan.value)
    sessionId = res.data.sessionId
    startPolling()
  } catch (e) {
    /* toast 已弹 */
  } finally {
    starting.value = false
  }
}

function startPolling() {
  stopPolling()
  timer = setInterval(async () => {
    if (!sessionId) return
    try {
      const res = await api.agentSession(sessionId)
      session.value = res.data.session
      messages.value = res.data.messages
      if (session.value.status !== 'RUNNING') {
        stopPolling()
        if (res.data.planId) {
          const p = await api.agentPlan(res.data.planId)
          plan.value = p.data
        } else {
          const err = messages.value.filter((m) => m.messageType === 'ERROR')[0]
          uni.showToast({ title: '规划失败：' + (err ? err.content : '未知错误'), icon: 'none' })
        }
        loadMeta()
      }
    } catch (e) {
      stopPolling()
    }
  }, 1500)
}

function stopPolling() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

async function viewSession(id) {
  sessionId = id
  stopPolling()
  plan.value = null
  const res = await api.agentSession(id)
  session.value = res.data.session
  messages.value = res.data.messages
  if (res.data.planId) {
    const p = await api.agentPlan(res.data.planId)
    plan.value = p.data
  }
}

function confirmPlan() {
  uni.showModal({
    title: '确认方案',
    content: '将方案写入正式日历？写入后可在「日历」查看 AI_PLAN 来源的日程。',
    success: async (r) => {
      if (r.confirm) {
        await api.planConfirm(plan.value.plan.id)
        uni.showToast({ title: '已写入日程', icon: 'success' })
        setTimeout(() => uni.switchTab({ url: '/pages/calendar/calendar' }), 600)
      }
    },
  })
}

async function rejectPlan() {
  await api.planReject(plan.value.plan.id)
  uni.showToast({ title: '已拒绝，正式日程不变', icon: 'none' })
  plan.value = null
  loadMeta()
}

onShow(loadMeta)
onUnload(stopPolling)
</script>

<style scoped>
.wrap {
  padding-bottom: 40rpx;
}
.alert {
  background: #fef3e2;
  color: #d97706;
  font-size: 24rpx;
  padding: 16rpx 24rpx;
  margin: 20rpx 24rpx 0;
  border-radius: 12rpx;
}
.goal-ipt {
  background: #f5f6fa;
  border-radius: 12rpx;
  padding: 20rpx;
  height: 140rpx;
  font-size: 27rpx;
  width: 100%;
  box-sizing: border-box;
}
.opts {
  display: flex;
  align-items: center;
  margin-top: 16rpx;
}
.opt-label {
  font-size: 24rpx;
  color: #64748b;
}
.spacer {
  flex: 1;
}
.btn-go {
  font-size: 28rpx;
  padding: 0 30rpx;
  line-height: 2.2;
}
.role {
  padding: 14rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.role:last-child {
  border-bottom: none;
}
.role-head {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.dot {
  width: 18rpx;
  height: 18rpx;
  border-radius: 50%;
  background: #cbd5e1;
}
.dot.on {
  background: #16a34a;
}
.role-name {
  font-size: 26rpx;
  font-weight: 600;
  color: #334155;
}
.role-sum {
  font-size: 24rpx;
  color: #64748b;
  margin-top: 6rpx;
  display: block;
  padding-left: 30rpx;
}
.plan-title {
  font-size: 32rpx;
  font-weight: 700;
  margin-bottom: 12rpx;
}
.advice {
  color: #64748b;
  font-size: 26rpx;
  margin-bottom: 12rpx;
}
.warn-box {
  background: #fef3e2;
  color: #d97706;
  font-size: 24rpx;
  padding: 12rpx 16rpx;
  border-radius: 10rpx;
  margin-bottom: 12rpx;
}
.eval {
  font-size: 25rpx;
  color: #475569;
  margin-bottom: 8rpx;
}
.sec {
  font-weight: 700;
  margin: 20rpx 0 8rpx;
}
.sched-item {
  padding: 12rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.sched-time {
  font-size: 22rpx;
  color: #5b5bd6;
  display: block;
}
.sched-name {
  font-size: 27rpx;
}
.draft {
  margin-bottom: 12rpx;
}
.draft-task {
  font-size: 25rpx;
  color: #334155;
  margin-bottom: 8rpx;
}
.draft-tag {
  margin: 0 8rpx 8rpx 0;
}
.risk-line {
  padding: 8rpx 0;
  font-size: 25rpx;
}
.plan-btns {
  display: flex;
  gap: 16rpx;
  margin-top: 24rpx;
}
.btn {
  flex: 1;
  font-size: 28rpx;
}
.btn.reject {
  background: #fdeaea;
  color: #dc2626;
}
.btn.reject::after {
  border: none;
}
.hist {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 14rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.hist:last-child {
  border-bottom: none;
}
.hist-title {
  display: block;
  font-size: 27rpx;
}
.hist-time {
  font-size: 22rpx;
  color: #94a3b8;
}
</style>
