<template>
  <view class="wrap">
    <!-- 用户头 -->
    <view class="head">
      <view class="avatar">{{ store.displayName.slice(0, 1) }}</view>
      <view class="who">
        <text class="nick">{{ store.displayName }}</text>
        <text class="uname">@{{ store.user ? store.user.username : '' }}</text>
      </view>
      <view class="points">
        <text class="pnum">{{ summary.totalPoints || 0 }}</text>
        <text class="plabel">成长积分</text>
      </view>
    </view>

    <!-- 积分统计 -->
    <view class="card">
      <view class="card-title">成长档案</view>
      <view class="gs">
        <view class="g"><text class="gn">{{ (summary.counts && summary.counts.TASK_DONE) || 0 }}</text><text class="gl">完成任务</text></view>
        <view class="g"><text class="gn">{{ (summary.counts && summary.counts.NO_DELAY) || 0 }}</text><text class="gl">未鸽奖励</text></view>
        <view class="g"><text class="gn">{{ (summary.counts && summary.counts.GOAL_DONE) || 0 }}</text><text class="gl">达成目标</text></view>
      </view>
      <view class="records">
        <view v-for="r in records.slice(0, 8)" :key="r.id" class="rec">
          <text class="tag tag-info">{{ TYPE_MAP[r.recordType] || r.recordType }}</text>
          <text class="rec-desc">{{ r.description }}</text>
          <text class="rec-pts">+{{ r.points }}</text>
        </view>
        <view v-if="!records.length" class="empty">完成任务、达成目标即可获得积分</view>
      </view>
    </view>

    <!-- 菜单 -->
    <view class="card">
      <view class="menu" @click="showProfile = true">
        <text>✏️ 个人资料</text><text class="arrow">›</text>
      </view>
      <view class="menu" @click="openPrefs">
        <text>⚙️ 规划偏好</text><text class="arrow">›</text>
      </view>
      <view class="menu" @click="goKnowledge">
        <text>📚 知识库</text><text class="arrow">›</text>
      </view>
      <view class="menu" @click="goGuide">
        <text>📖 新手指引</text><text class="arrow">›</text>
      </view>
      <view class="menu" @click="tourVisible = true">
        <text>🧭 功能导览</text><text class="arrow">›</text>
      </view>
      <view class="menu logout" @click="logout">
        <text>🚪 退出登录</text><text class="arrow">›</text>
      </view>
    </view>

    <!-- 个人资料 -->
    <view v-if="showProfile" class="mask" @click="showProfile = false">
      <view class="modal" @click.stop>
        <view class="modal-title">个人资料</view>
        <view class="row"><text class="lbl">用户名</text><input class="ipt dis" :value="store.user ? store.user.username : ''" disabled /></view>
        <view class="row"><text class="lbl">昵称</text><input v-model="profileForm.nickname" class="ipt" /></view>
        <view class="row"><text class="lbl">邮箱</text><input v-model="profileForm.email" class="ipt" /></view>
        <button class="btn-primary" @click="saveProfile">保存</button>
      </view>
    </view>

    <!-- 规划偏好 -->
    <view v-if="showPrefs" class="mask" @click="showPrefs = false">
      <view class="modal" @click.stop>
        <view class="modal-title">时间与规划偏好</view>
        <view class="row">
          <text class="lbl">每日可用</text>
          <input v-model="prefForm.dailyAvailableMinutes" class="ipt" type="number" />
          <text class="unit">分钟</text>
        </view>
        <view class="row">
          <text class="lbl">开始</text>
          <picker mode="time" :value="prefForm.preferredStartTime" @change="prefForm.preferredStartTime = $event.detail.value">
            <view class="ipt picker">{{ prefForm.preferredStartTime }}</view>
          </picker>
          <text class="lbl">结束</text>
          <picker mode="time" :value="prefForm.preferredEndTime" @change="prefForm.preferredEndTime = $event.detail.value">
            <view class="ipt picker">{{ prefForm.preferredEndTime }}</view>
          </picker>
        </view>
        <view class="row">
          <text class="lbl">休息间隔</text>
          <input v-model="prefForm.restDuration" class="ipt" type="number" />
          <text class="unit">分钟</text>
        </view>
        <view class="row">
          <text class="lbl">规划风格</text>
          <radio-group class="radios" @change="prefForm.planningStyle = $event.detail.value">
            <label class="radio"><radio :value="'BALANCED'" :checked="prefForm.planningStyle === 'BALANCED'" color="#5B5BD6" style="transform: scale(0.8)" />均衡</label>
            <label class="radio"><radio :value="'FOCUSED'" :checked="prefForm.planningStyle === 'FOCUSED'" color="#5B5BD6" style="transform: scale(0.8)" />专注</label>
            <label class="radio"><radio :value="'FLEXIBLE'" :checked="prefForm.planningStyle === 'FLEXIBLE'" color="#5B5BD6" style="transform: scale(0.8)" />灵活</label>
          </radio-group>
        </view>
        <button class="btn-primary" @click="savePrefs">保存偏好</button>
        <view class="tip">保存后 AI 规划将参考这些设置</view>
      </view>
    </view>

    <!-- 新手功能导览 -->
    <tour-modal :visible="tourVisible" @close="tourVisible = false" />
  </view>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { api } from '@/api'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const summary = ref({})
const records = ref([])
const showProfile = ref(false)
const showPrefs = ref(false)
const tourVisible = ref(false)
const profileForm = reactive({ nickname: '', email: '' })
const prefForm = reactive({
  dailyAvailableMinutes: 240,
  preferredStartTime: '08:00',
  preferredEndTime: '22:00',
  restDuration: 10,
  planningStyle: 'BALANCED',
})

const TYPE_MAP = {
  TASK_DONE: '完成任务',
  NO_DELAY: '未鸽奖励',
  GOAL_DONE: '目标达成',
  POINT: '积分',
}

async function load() {
  if (!store.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/login' })
    return
  }
  await store.fetchProfile()
  if (store.user) {
    profileForm.nickname = store.user.nickname || ''
    profileForm.email = store.user.email || ''
  }
  try {
    const s = await api.growthSummary()
    summary.value = s.data
    const r = await api.growthRecords()
    records.value = r.data
  } catch (e) {
    /* ignore */
  }
}

async function openPrefs() {
  try {
    const res = await api.preferences()
    const p = res.data
    Object.assign(prefForm, {
      dailyAvailableMinutes: p.dailyAvailableMinutes,
      preferredStartTime: (p.preferredStartTime || '08:00:00').slice(0, 5),
      preferredEndTime: (p.preferredEndTime || '22:00:00').slice(0, 5),
      restDuration: p.restDuration,
      planningStyle: p.planningStyle,
    })
  } catch (e) {
    /* keep defaults */
  }
  showPrefs.value = true
}

async function saveProfile() {
  const res = await api.updateProfile({
    nickname: profileForm.nickname,
    email: profileForm.email,
  })
  store.user = res.data
  uni.showToast({ title: '已保存', icon: 'success' })
  showProfile.value = false
}

async function savePrefs() {
  await api.updatePreferences({
    dailyAvailableMinutes: Number(prefForm.dailyAvailableMinutes),
    preferredStartTime: prefForm.preferredStartTime,
    preferredEndTime: prefForm.preferredEndTime,
    restDuration: Number(prefForm.restDuration),
    planningStyle: prefForm.planningStyle,
  })
  uni.showToast({ title: '已保存', icon: 'success' })
  showPrefs.value = false
}

function goKnowledge() {
  uni.navigateTo({ url: '/pages/knowledge/knowledge' })
}
function goGuide() {
  uni.navigateTo({ url: '/pages/guide/guide?from=mine' })
}

function logout() {
  uni.showModal({
    title: '退出登录',
    content: '确定退出当前账号？',
    success: (r) => {
      if (r.confirm) {
        store.logout()
        uni.reLaunch({ url: '/pages/login/login' })
      }
    },
  })
}

onShow(load)
</script>

<style scoped>
.head {
  display: flex;
  align-items: center;
  background: linear-gradient(135deg, #5b5bd6, #7c6ee0);
  margin: 20rpx 24rpx;
  border-radius: 20rpx;
  padding: 30rpx;
  color: #ffffff;
}
.avatar {
  width: 96rpx;
  height: 96rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.25);
  text-align: center;
  line-height: 96rpx;
  font-size: 44rpx;
  font-weight: 700;
}
.who {
  flex: 1;
  margin-left: 20rpx;
}
.nick {
  display: block;
  font-size: 34rpx;
  font-weight: 700;
}
.uname {
  font-size: 24rpx;
  opacity: 0.8;
}
.points {
  text-align: center;
  background: rgba(255, 255, 255, 0.18);
  border-radius: 16rpx;
  padding: 12rpx 24rpx;
}
.pnum {
  display: block;
  font-size: 36rpx;
  font-weight: 700;
}
.plabel {
  font-size: 20rpx;
}
.gs {
  display: flex;
  margin-bottom: 8rpx;
}
.g {
  flex: 1;
  text-align: center;
}
.gn {
  display: block;
  font-size: 34rpx;
  font-weight: 700;
  color: #5b5bd6;
}
.gl {
  font-size: 22rpx;
  color: #64748b;
}
.records {
  margin-top: 12rpx;
}
.rec {
  display: flex;
  align-items: center;
  padding: 10rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.rec:last-child {
  border-bottom: none;
}
.rec-desc {
  flex: 1;
  font-size: 24rpx;
  color: #475569;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-left: 8rpx;
}
.rec-pts {
  color: #16a34a;
  font-size: 26rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.menu {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 22rpx 8rpx;
  border-bottom: 1rpx solid #f1f5f9;
  font-size: 28rpx;
}
.menu:last-child {
  border-bottom: none;
}
.menu.logout {
  color: #dc2626;
}
.arrow {
  color: #cbd5e1;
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
  box-sizing: border-box;
}
.modal-title {
  font-size: 30rpx;
  font-weight: 700;
  margin-bottom: 20rpx;
}
.row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.lbl {
  width: 130rpx;
  font-size: 26rpx;
  color: #64748b;
  flex-shrink: 0;
}
.ipt {
  background: #f5f6fa;
  border-radius: 12rpx;
  padding: 14rpx 18rpx;
  font-size: 27rpx;
  flex: 1;
}
.ipt.dis {
  color: #94a3b8;
}
.ipt.picker {
  margin-bottom: 0;
}
.unit {
  font-size: 24rpx;
  color: #94a3b8;
}
.radios {
  display: flex;
}
.radio {
  font-size: 25rpx;
  margin-right: 8rpx;
}
.tip {
  margin-top: 14rpx;
  font-size: 22rpx;
  color: #94a3b8;
  text-align: center;
}
</style>
