<template>
  <view class="wrap">
    <!-- 筛选 -->
    <scroll-view scroll-x class="chips">
      <text
        v-for="c in chips"
        :key="c.key"
        class="chip"
        :class="{ on: filter === c.key }"
        @click="filter = c.key; page = 1; load()"
      >{{ c.name }}</text>
      <text class="chip" :class="{ on: onlyRisk }" @click="onlyRisk = !onlyRisk; load()">只看高风险</text>
    </scroll-view>

    <!-- 列表 -->
    <view v-for="t in records" :key="t.id" :class="['card', 'task-card', 'tc-' + t.status]" @click="openDetail(t.id)">
      <view class="row1">
        <text class="title">{{ t.title }}</text>
        <text class="tag" :class="riskCls(t.riskScore)">{{ Number(t.riskScore).toFixed(0) }}分</text>
      </view>
      <view class="row2">
        <text class="tag tag-info">{{ TYPES[t.taskType] || t.taskType }}</text>
        <text class="tag" :class="prioCls(t.priority)">{{ PRIORITY[t.priority] }}优先</text>
        <text class="tag" :class="statusCls(t.status)">{{ STATUS[t.status] }}</text>
        <text class="ddl">{{ fmt(t.deadline) }}</text>
      </view>
      <progress :percent="t.progress" stroke-width="4" activeColor="#5B5BD6" background-color="#e5e7eb" border-radius="4" />
    </view>
    <view v-if="!records.length && !loading" class="empty">没有符合条件的任务</view>
    <view v-if="hasMore && records.length" class="more" @click="page++; load()">加载更多</view>

    <!-- 新建按钮 -->
    <view class="fab" @click="openCreate">＋</view>

    <!-- 新建/编辑 弹层 -->
    <view v-if="showCreate" class="mask" @click="showCreate = false">
      <view class="modal" @click.stop>
        <view class="modal-title">{{ editId ? '编辑任务' : '新建任务' }}</view>
        <input v-model="form.title" class="ipt" placeholder="任务标题" />
        <picker :range="typeNames" @change="form.taskType = typeKeys[$event.detail.value]">
          <view class="ipt picker">类型：{{ TYPES[form.taskType] }}</view>
        </picker>
        <view class="row">
          <text class="lbl">优先级</text>
          <radio-group class="radios" @change="form.priority = Number($event.detail.value)">
            <label v-for="p in [1, 2, 3]" :key="p" class="radio">
              <radio :value="String(p)" :checked="form.priority === p" color="#5B5BD6" style="transform: scale(0.8)" />{{ PRIORITY[p] }}
            </label>
          </radio-group>
        </view>
        <view class="row">
          <text class="lbl">截止</text>
          <picker mode="date" :value="datePart(form.deadline)" @change="setDeadline($event)">
            <view class="ipt picker">{{ form.deadline ? fmt(form.deadline) : '选择日期 + 时间' }}</view>
          </picker>
        </view>
        <view v-if="form.deadline" class="row">
          <text class="lbl">时间</text>
          <picker mode="time" :value="timePart(form.deadline)" @change="setDeadlineTime($event)">
            <view class="ipt picker">{{ timePart(form.deadline) }}</view>
          </picker>
        </view>
        <view class="row">
          <text class="lbl">预计</text>
          <input v-model="form.estimatedMinutes" class="ipt small" type="number" placeholder="分钟" />
        </view>
        <textarea v-model="form.description" class="ipt area" placeholder="描述（选填）" />
        <view class="modal-btns">
          <button class="btn ghost" @click="showCreate = false">取消</button>
          <button class="btn-primary btn" @click="save">保存</button>
        </view>
      </view>
    </view>

    <!-- 详情 弹层 -->
    <view v-if="detail" class="mask" @click="detail = null">
      <view class="modal big" @click.stop>
        <view class="modal-title">{{ detail.task.title }}</view>
        <view class="row2">
          <text class="tag" :class="riskCls(detail.task.riskScore)">风险 {{ Number(detail.task.riskScore).toFixed(1) }}（{{ riskText(detail.task.riskScore) }}）</text>
          <text class="ddl">{{ fmt(detail.task.deadline) }} 截止</text>
        </view>
        <view class="risk-note">R = 0.40×紧迫度 + 0.35×工作量 + 0.25×未完成度（AI 只解释不改分）</view>
        <view class="modal-btns left">
          <button v-if="detail.task.status === 'TODO'" class="btn plain" @click="setStatus('IN_PROGRESS')">开始</button>
          <button v-if="detail.task.status !== 'COMPLETED' && detail.task.status !== 'CANCELLED'" class="btn okbtn" @click="setStatus('COMPLETED')">完成 +5</button>
          <button class="btn plain" @click="aiSplit" :disabled="aiLoading">{{ aiLoading ? '拆解中…' : 'AI 拆解' }}</button>
        </view>

        <view class="sec">子任务（{{ detail.subtasks.length }}）</view>
        <view v-for="s in detail.subtasks" :key="s.id" class="sub">
          <view class="sub-left" @click="toggleSub(s)">
            <text class="check" :class="{ done: s.status === 'COMPLETED' }">{{ s.status === 'COMPLETED' ? '✓' : '' }}</text>
            <text :class="{ strike: s.status === 'COMPLETED' }">{{ s.title }}</text>
          </view>
          <text class="est" v-if="s.estimatedMinutes">{{ s.estimatedMinutes }}min</text>
          <text class="del" @click="delSub(s)">删</text>
        </view>
        <view class="sub-add">
          <input v-model="subTitle" class="ipt small grow" placeholder="添加子任务…" />
          <button class="btn-primary btn sm" @click="addSub">添加</button>
        </view>
      </view>
    </view>

    <!-- AI 拆解草案 弹层 -->
    <view v-if="drafts" class="mask" @click="drafts = null">
      <view class="modal" @click.stop>
        <view class="modal-title">AI 拆解草案（勾选后应用）</view>
        <view v-for="(d, i) in drafts" :key="i" class="sub">
          <view class="sub-left" @click="d.__use = d.__use === false ? true : false">
            <text class="check done">{{ d.__use === false ? '' : '✓' }}</text>
            <text>{{ d.title }}</text>
          </view>
          <text class="est">{{ d.estimatedMinutes }}min</text>
        </view>
        <view class="modal-btns">
          <button class="btn ghost" @click="drafts = null">取消</button>
          <button class="btn-primary btn" @click="applyDrafts">应用草案</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { api } from '@/api'
import { TASK_TYPES, PRIORITY, STATUS, riskTag, fmt } from '@/utils/format'

const TYPES = TASK_TYPES
const typeKeys = Object.keys(TYPES)
const typeNames = Object.values(TYPES)

const chips = [
  { key: '', name: '全部' },
  { key: 'TODO', name: '待开始' },
  { key: 'IN_PROGRESS', name: '进行中' },
  { key: 'COMPLETED', name: '已完成' },
]
const filter = ref('')
const onlyRisk = ref(false)
const records = ref([])
const page = ref(1)
const hasMore = ref(false)
const loading = ref(false)

const showCreate = ref(false)
const editId = ref(null)
const form = ref({ title: '', taskType: 'ASSIGNMENT', priority: 2, deadline: null, estimatedMinutes: '', description: '' })
const detail = ref(null)
const subTitle = ref('')
const drafts = ref(null)
const aiLoading = ref(false)

function riskCls(v) {
  return riskTag(v) === 'success' ? 'tag-low' : riskTag(v) === 'warning' ? 'tag-mid' : 'tag-high'
}
function riskText(v) {
  const n = Number(v) || 0
  return n < 40 ? '低' : n < 70 ? '中' : '高'
}
function prioCls(p) {
  return p === 1 ? 'tag-high' : p === 2 ? 'tag-mid' : 'tag-info'
}
function statusCls(s) {
  return s === 'COMPLETED' ? 'tag-low' : s === 'IN_PROGRESS' ? 'tag-info' : 'tag-mid'
}
function datePart(dt) {
  return dt ? String(dt).slice(0, 10) : ''
}
function timePart(dt) {
  return dt ? String(dt).replace('T', ' ').slice(11, 16) : '09:00'
}
function setDeadline(e) {
  const time = form.value.deadline ? timePart(form.value.deadline) : '09:00'
  form.value.deadline = e.detail.value + 'T' + time + ':00'
}
function setDeadlineTime(e) {
  form.value.deadline = datePart(form.value.deadline) + 'T' + e.detail.value + ':00'
}

async function load() {
  loading.value = true
  try {
    if (onlyRisk.value) {
      const res = await api.taskRisks(40)
      records.value = res.data
      hasMore.value = false
    } else {
      const res = await api.taskPage({ page: page.value, size: 10, status: filter.value || undefined })
      const list = res.data.records || []
      records.value = page.value === 1 ? list : records.value.concat(list)
      hasMore.value = records.value.length < Number(res.data.total)
    }
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editId.value = null
  form.value = { title: '', taskType: 'ASSIGNMENT', priority: 2, deadline: null, estimatedMinutes: '', description: '' }
  showCreate.value = true
}

async function save() {
  if (!form.value.title.trim()) {
    uni.showToast({ title: '请填写标题', icon: 'none' })
    return
  }
  const payload = {
    ...form.value,
    estimatedMinutes: form.value.estimatedMinutes ? Number(form.value.estimatedMinutes) : null,
    description: form.value.description || null,
  }
  if (editId.value) {
    await api.taskUpdate(editId.value, payload)
  } else {
    await api.taskCreate(payload)
  }
  uni.showToast({ title: '已保存', icon: 'success' })
  showCreate.value = false
  page.value = 1
  load()
}

async function openDetail(id) {
  const res = await api.taskDetail(id)
  detail.value = res.data
}

async function setStatus(status) {
  await api.taskStatus(detail.value.task.id, status)
  uni.showToast({ title: status === 'COMPLETED' ? '完成 +5 积分' : '已更新', icon: 'success' })
  const id = detail.value.task.id
  detail.value = null
  load()
}

async function addSub() {
  if (!subTitle.value.trim()) return
  await api.subtaskAdd(detail.value.task.id, { title: subTitle.value })
  subTitle.value = ''
  openDetail(detail.value.task.id)
}

async function toggleSub(s) {
  await api.subtaskUpdate(detail.value.task.id, s.id, {
    status: s.status === 'COMPLETED' ? 'TODO' : 'COMPLETED',
  })
  openDetail(detail.value.task.id)
}

async function delSub(s) {
  await api.subtaskDelete(detail.value.task.id, s.id)
  openDetail(detail.value.task.id)
}

async function aiSplit() {
  aiLoading.value = true
  try {
    const res = await api.generateSubtasks(detail.value.task.id)
    drafts.value = (res.data.drafts || []).map((d) => ({ ...d, __use: true }))
    if (!drafts.value.length) uni.showToast({ title: '没有生成草案', icon: 'none' })
  } finally {
    aiLoading.value = false
  }
}

async function applyDrafts() {
  const picked = drafts.value.filter((d) => d.__use !== false)
  if (!picked.length) return
  await api.subtaskBatch(detail.value.task.id, picked.map((d) => ({
    title: d.title,
    description: d.description || null,
    estimatedMinutes: d.estimatedMinutes || null,
  })))
  uni.showToast({ title: `已应用 ${picked.length} 条草案`, icon: 'success' })
  drafts.value = null
  openDetail(detail.value.task.id)
}

onShow(() => {
  page.value = 1
  load()
})
</script>

<style scoped>
.wrap {
  padding-bottom: 140rpx;
}
.chips {
  white-space: nowrap;
  padding: 20rpx 24rpx;
}
.chip {
  display: inline-block;
  background: #ffffff;
  color: #475569;
  border-radius: 26rpx;
  padding: 10rpx 28rpx;
  font-size: 26rpx;
  margin-right: 16rpx;
}
.chip.on {
  background: #5b5bd6;
  color: #ffffff;
}
.task-card {
  padding: 20rpx 24rpx;
}
.task-card {
  position: relative;
  overflow: hidden;
  padding-left: 32rpx;
}
.task-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 6rpx;
  background: #cbd5e1;
}
.tc-TODO::before {
  background: #94a3b8;
}
.tc-IN_PROGRESS::before {
  background: #5b5bd6;
}
.tc-COMPLETED::before {
  background: #16a34a;
}
.tc-CANCELLED::before {
  background: #cbd5e1;
}
.tc-COMPLETED .title {
  text-decoration: line-through;
  color: #94a3b8;
}
.row1 {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.title {
  font-size: 29rpx;
  font-weight: 600;
  color: #1e293b;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.row2 {
  display: flex;
  align-items: center;
  margin: 12rpx 0;
  flex-wrap: wrap;
}
.ddl {
  margin-left: auto;
  font-size: 22rpx;
  color: #64748b;
}
.fab {
  position: fixed;
  right: 40rpx;
  bottom: 60rpx;
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  background: #5b5bd6;
  color: #ffffff;
  font-size: 56rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8rpx 24rpx rgba(91, 91, 214, 0.4);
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
.modal.big {
  min-height: 50vh;
}
.modal-title {
  font-size: 32rpx;
  font-weight: 700;
  margin-bottom: 20rpx;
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
.ipt.grow {
  flex: 1;
}
.ipt.area {
  height: 120rpx;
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
.modal-btns {
  display: flex;
  gap: 16rpx;
  margin-top: 12rpx;
}
.modal-btns.left {
  justify-content: flex-start;
}
.btn {
  flex: 1;
  font-size: 27rpx;
  border-radius: 12rpx;
}
.btn.sm {
  flex: 0 0 auto;
  padding: 0 24rpx;
  line-height: 2.2;
}
.btn.ghost {
  background: #f1f5f9;
  color: #475569;
}
.btn.ghost::after {
  border: none;
}
.btn.plain {
  background: #f0effc;
  color: #5b5bd6;
}
.btn.plain::after {
  border: none;
}
.btn.okbtn {
  background: #e8f7ee;
  color: #16a34a;
}
.btn.okbtn::after {
  border: none;
}
.risk-note {
  font-size: 22rpx;
  color: #94a3b8;
  margin-bottom: 16rpx;
}
.sec {
  font-weight: 700;
  margin: 20rpx 0 8rpx;
}
.sub {
  display: flex;
  align-items: center;
  padding: 12rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.sub-left {
  display: flex;
  align-items: center;
  flex: 1;
  gap: 12rpx;
}
.check {
  width: 36rpx;
  height: 36rpx;
  border: 2rpx solid #cbd5e1;
  border-radius: 8rpx;
  text-align: center;
  line-height: 34rpx;
  font-size: 24rpx;
  color: #ffffff;
  flex-shrink: 0;
}
.check.done {
  background: #5b5bd6;
  border-color: #5b5bd6;
}
.strike {
  text-decoration: line-through;
  color: #94a3b8;
}
.est {
  font-size: 22rpx;
  color: #94a3b8;
  margin: 0 12rpx;
}
.del {
  color: #dc2626;
  font-size: 24rpx;
}
.sub-add {
  display: flex;
  gap: 12rpx;
  margin-top: 16rpx;
  align-items: center;
}
.more {
  text-align: center;
  color: #5b5bd6;
  padding: 16rpx;
  font-size: 26rpx;
}
</style>
