<template>
  <view v-if="visible" class="mask" @click="$emit('close')">
    <view class="sheet" @click.stop>
      <view class="title">新手功能导览</view>
      <view class="sub">先认识几个主要按键，30 秒上手</view>
      <scroll-view scroll-y class="list">
        <view v-for="it in items" :key="it.name" class="item">
          <text class="ico">{{ it.icon }}</text>
          <view class="txt">
            <text class="name">{{ it.name }}</text>
            <text class="desc">{{ it.desc }}</text>
          </view>
        </view>
        <view class="path">建议体验路径：一句话建任务 → AI 规划 → 日历查看安排</view>
      </scroll-view>
      <button class="ok" @click="$emit('close')">知道了，开始体验</button>
    </view>
  </view>
</template>

<script setup>
defineProps({ visible: { type: Boolean, default: false } })
defineEmits(['close'])

const items = [
  { icon: '💬', name: '一句话建任务', desc: '工作台顶部卡片。说一句「周五要交作业」，AI 自动识别截止时间、预估风险，确认后创建' },
  { icon: '🪄', name: 'AI 规划', desc: '底部「规划」。输入你的目标，四个 Agent 协作出日程方案，确认后才写入日历' },
  { icon: '📋', name: '任务', desc: '底部「任务」。点卡片看详情，详情里「AI 拆解」可生成子任务；右下角 ＋ 手动新建' },
  { icon: '📅', name: '日历', desc: '底部「日历」。查看每天安排，AI 规划写入的日程会标注来源' },
  { icon: '📚', name: '知识库', desc: '工作台宫格进入。上传 PDF / Word / PPT 课件，解析后可直接向资料提问' },
  { icon: '🧑‍💼', name: '我的', desc: '成长积分档案、规划偏好（每日可用时长/作息，AI 排日程时会参考）' },
]
</script>

<style scoped>
.mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.45);
  z-index: 99;
  display: flex;
  align-items: flex-end;
}
.sheet {
  background: #ffffff;
  width: 100%;
  border-radius: 28rpx 28rpx 0 0;
  padding: 32rpx 32rpx calc(env(safe-area-inset-bottom) + 40rpx);
  box-sizing: border-box;
}
.title {
  font-size: 34rpx;
  font-weight: 700;
}
.sub {
  font-size: 24rpx;
  color: #94a3b8;
  margin: 8rpx 0 20rpx;
}
.list {
  max-height: 56vh;
}
.item {
  display: flex;
  align-items: flex-start;
  gap: 20rpx;
  padding: 18rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.item:last-of-type {
  border-bottom: none;
}
.ico {
  font-size: 40rpx;
  line-height: 1.2;
  flex-shrink: 0;
}
.txt {
  flex: 1;
  min-width: 0;
}
.name {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: #1e293b;
}
.desc {
  display: block;
  font-size: 24rpx;
  color: #64748b;
  line-height: 1.6;
  margin-top: 4rpx;
}
.path {
  margin-top: 16rpx;
  background: #f0effc;
  color: #5b5bd6;
  font-size: 24rpx;
  border-radius: 12rpx;
  padding: 16rpx 20rpx;
}
.ok {
  margin-top: 24rpx;
  background: #5b5bd6;
  color: #ffffff;
  font-size: 29rpx;
  border-radius: 44rpx;
}
.ok::after {
  border: none;
}
</style>
