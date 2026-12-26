<template>
  <view class="guide">
    <swiper class="swiper" :current="cur" @change="cur = $event.detail.current">
      <swiper-item v-for="(s, i) in slides" :key="i">
        <view class="slide" :style="{ background: s.bg }">
          <text class="emoji">{{ s.emoji }}</text>
          <text class="g-title">{{ s.title }}</text>
          <text class="g-desc">{{ s.desc }}</text>
          <view class="g-points">
            <text v-for="p in s.points" :key="p" class="g-point">{{ p }}</text>
          </view>
        </view>
      </swiper-item>
    </swiper>

    <text class="skip" @click="done">跳过</text>

    <view class="dots">
      <text v-for="(s, i) in slides" :key="i" class="dot" :class="{ on: cur === i }"></text>
    </view>

    <button class="cta" @click="next">{{ cur === slides.length - 1 ? '开始使用' : '下一页' }}</button>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'

const cur = ref(0)

const slides = [
  {
    emoji: '⏰',
    title: '欢迎来到不鸽计划',
    desc: '多智能体协作 · 拒绝拖延',
    points: ['AI 帮你安排时间', '高风险早预警', '成长看得见'],
    bg: 'linear-gradient(160deg, #5B5BD6, #9d8bf0)',
  },
  {
    emoji: '💬',
    title: '一句话建任务',
    desc: '说出你的安排，AI 自动解析成任务',
    points: ['自动识别 DDL 与类型', '实时预估风险', '创建前可修改确认'],
    bg: 'linear-gradient(160deg, #4f46e5, #22d3ee)',
  },
  {
    emoji: '🤖',
    title: 'AI 多智能体规划',
    desc: '四个专业 Agent 协作出学习方案',
    points: ['拆任务 · 排日程 · 评风险', '方案确认后才写入日历', '遵守你的作息偏好'],
    bg: 'linear-gradient(160deg, #7c3aed, #f472b6)',
  },
  {
    emoji: '📚',
    title: '资料即问即答',
    desc: '上传课件资料，AI 帮你读懂',
    points: ['支持 PDF / Word / PPT', '自动解析与 AI 摘要', '提问带原文片段引用'],
    bg: 'linear-gradient(160deg, #0284c7, #34d399)',
  },
  {
    emoji: '📈',
    title: '风险预警与成长积分',
    desc: '拖延风险早知道',
    points: ['风险分 = 紧迫度 + 工作量 + 未完成度', '高风险任务置顶提醒', '完成任务得积分'],
    bg: 'linear-gradient(160deg, #059669, #86efac)',
  },
]

let replay = false
onLoad((q) => {
  // 打开即视为看过（含中途退出），避免每次进登录页都被跳去引导；重看走「我的」入口
  uni.setStorageSync('guide_seen', 'v1')
  replay = !!(q && q.from === 'mine')
})

function next() {
  if (cur.value < slides.length - 1) cur.value++
  else done()
}

function done() {
  if (replay) uni.navigateBack()
  else uni.reLaunch({ url: '/pages/login/login' })
}
</script>

<style scoped>
.guide {
  position: fixed;
  inset: 0;
}
.swiper {
  height: 100vh;
}
.slide {
  height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 0 70rpx;
  box-sizing: border-box;
}
.emoji {
  font-size: 150rpx;
  margin-bottom: 30rpx;
}
.g-title {
  color: #ffffff;
  font-size: 44rpx;
  font-weight: 700;
  letter-spacing: 2rpx;
}
.g-desc {
  color: rgba(255, 255, 255, 0.88);
  font-size: 27rpx;
  margin-top: 20rpx;
  text-align: center;
}
.g-points {
  margin-top: 48rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16rpx;
}
.g-point {
  color: #ffffff;
  font-size: 24rpx;
  background: rgba(255, 255, 255, 0.18);
  border-radius: 999rpx;
  padding: 10rpx 30rpx;
}
.skip {
  position: fixed;
  top: 90rpx;
  right: 40rpx;
  color: rgba(255, 255, 255, 0.92);
  font-size: 26rpx;
  background: rgba(255, 255, 255, 0.2);
  border-radius: 999rpx;
  padding: 8rpx 28rpx;
  z-index: 9;
}
.dots {
  position: fixed;
  left: 0;
  right: 0;
  bottom: calc(env(safe-area-inset-bottom) + 210rpx);
  display: flex;
  justify-content: center;
  gap: 12rpx;
  z-index: 9;
}
.dot {
  width: 12rpx;
  height: 12rpx;
  border-radius: 6rpx;
  background: rgba(255, 255, 255, 0.4);
  transition: all 0.2s;
}
.dot.on {
  width: 36rpx;
  background: #ffffff;
}
.cta {
  position: fixed;
  left: 60rpx;
  right: 60rpx;
  bottom: calc(env(safe-area-inset-bottom) + 70rpx);
  background: #ffffff;
  color: #5b5bd6;
  font-size: 30rpx;
  font-weight: 600;
  border-radius: 44rpx;
  z-index: 9;
}
.cta::after {
  border: none;
}
</style>
