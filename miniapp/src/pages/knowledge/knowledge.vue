<template>
  <view class="wrap">
    <view class="card">
      <view class="card-title">上传课程资料（PDF / DOCX / PPTX，≤20MB）</view>
      <button class="btn-primary" @click="chooseFile">选择文件并上传</button>
      <view class="tip">从微信聊天记录中选择文件；上传后自动后台解析</view>
    </view>

    <view class="card">
      <view class="card-title">我的资料（{{ files.length }}）</view>
      <view v-if="!files.length" class="empty">还没有上传资料</view>
      <view v-for="f in files" :key="f.id" class="file">
        <view class="file-head" @click="openDetail(f)">
          <text class="ftag">{{ f.fileType }}</text>
          <text class="fname">{{ f.fileName }}</text>
          <text class="tag" :class="statusCls(f.parseStatus)">{{ STATUS_MAP[f.parseStatus] || f.parseStatus }}</text>
        </view>
        <view class="fsummary" v-if="f.summary">{{ f.summary }}</view>
        <view class="fops">
          <text class="op qa" @click="openDetail(f)">摘要</text>
          <text class="op qa" @click="openQa(f)">提问</text>
          <text class="op re" @click="reparse(f)">重析</text>
          <text class="op del" @click="remove(f)">删除</text>
        </view>
      </view>
    </view>

    <!-- 详情 -->
    <view v-if="detail" class="mask" @click="detail = null">
      <view class="modal" @click.stop>
        <view class="modal-title">{{ detail.file.fileName }}</view>
        <view class="sec">📌 AI 学习摘要</view>
        <view class="summary">{{ detail.file.summary || '解析完成后自动生成' }}</view>
        <view class="sec">文本片段（{{ detail.chunks.length }} 段，显示前 5 段）</view>
        <view v-for="c in detail.chunks.slice(0, 5)" :key="c.id" class="chunk">
          <text class="idx">#{{ c.chunkIndex }}</text>
          {{ c.content.slice(0, 120) }}…
        </view>
      </view>
    </view>

    <!-- 问答 -->
    <view v-if="qaFile" class="mask" @click="qaFile = null">
      <view class="modal" @click.stop>
        <view class="modal-title">基于「{{ qaFile.fileName }}」问答</view>
        <textarea v-model="question" class="q-ipt" placeholder="例如：这一章的重点是什么？" />
        <button class="btn-primary" :disabled="qaLoading" @click="ask">
          {{ qaLoading ? '思考中…' : '提问' }}
        </button>
        <view v-if="answer" class="answer">{{ answer }}</view>
        <view v-if="refs.length" class="refs">
          <view v-for="r in refs" :key="r.chunkIndex" class="ref">[片段{{ r.chunkIndex }}] {{ r.preview }}…</view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow, onUnload } from '@dcloudio/uni-app'
import { api } from '@/api'

const STATUS_MAP = {
  PENDING: '待解析',
  PARSING: '解析中',
  SUCCESS: '解析成功',
  FAILED: '解析失败',
}

const files = ref([])
const detail = ref(null)
const qaFile = ref(null)
const question = ref('')
const answer = ref('')
const refs = ref([])
const qaLoading = ref(false)
let pollTimer = null

function statusCls(s) {
  return s === 'SUCCESS' ? 'tag-low' : s === 'FAILED' ? 'tag-high' : 'tag-info'
}

async function load() {
  const res = await api.knowledgeFiles()
  files.value = res.data
}

function chooseFile() {
  uni.chooseMessageFile({
    count: 1,
    type: 'file',
    extension: ['pdf', 'docx', 'pptx'],
    success: async (res) => {
      console.log('[知识库] 选到文件：', JSON.stringify(res.tempFiles))
      const file = res.tempFiles[0]
      // 开发者工具里 tempFiles 可能没有 name 字段，从路径兜底取文件名
      const name = file.name || (file.path || '').split('/').pop() || ''
      if (!/\.(pdf|docx|pptx)$/i.test(name)) {
        uni.showToast({ title: '仅支持 PDF / DOCX / PPTX（不支持 .ppt/.doc 旧格式）', icon: 'none' })
        return
      }
      if (file.size > 20 * 1024 * 1024) {
        uni.showToast({ title: '文件不能超过 20MB', icon: 'none' })
        return
      }
      uni.showLoading({ title: '上传中…' })
      try {
        await api.knowledgeUpload(file.path)
        uni.hideLoading()
        uni.showToast({ title: '上传成功，解析中…', icon: 'success' })
        load()
        startPolling()
      } catch (e) {
        uni.hideLoading()
      }
    },
    fail: (err) => {
      const msg = (err && err.errMsg) || '未知原因'
      console.error('[知识库] 选择文件失败：', msg)
      if (msg.indexOf('cancel') > -1) {
        uni.showToast({ title: '已取消选择文件', icon: 'none' })
      } else {
        uni.showToast({ title: '选择文件失败：' + msg, icon: 'none' })
      }
    },
  })
}

/** 解析是异步的，轮询直到没有 PENDING/PARSING 状态的文件 */
function startPolling() {
  stopPolling()
  let times = 0
  pollTimer = setInterval(async () => {
    times++
    await load()
    const busy = files.value.some((f) => f.parseStatus === 'PENDING' || f.parseStatus === 'PARSING')
    if (!busy || times > 60) stopPolling()
  }, 2000)
}

function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

async function openDetail(f) {
  if (f.parseStatus !== 'SUCCESS') {
    uni.showToast({ title: '文件' + (STATUS_MAP[f.parseStatus] || f.parseStatus), icon: 'none' })
    return
  }
  const res = await api.knowledgeDetail(f.id)
  detail.value = res.data
}

function openQa(f) {
  if (f.parseStatus !== 'SUCCESS') {
    uni.showToast({ title: '等文件解析完成再提问', icon: 'none' })
    return
  }
  qaFile.value = f
  question.value = ''
  answer.value = ''
  refs.value = []
}

function reparse(f) {
  uni.showModal({
    title: '重新解析',
    content: '将重新提取文本并生成结构化学习摘要，确定？',
    success: async (r) => {
      if (!r.confirm) return
      await api.knowledgeReparse(f.id)
      uni.showToast({ title: '已开始重新解析', icon: 'none' })
      load()
      startPolling()
    },
  })
}

async function ask() {
  if (!question.value.trim()) return
  qaLoading.value = true
  try {
    const res = await api.knowledgeQa(qaFile.value.id, question.value)
    answer.value = res.data.answer
    refs.value = res.data.refs || []
  } catch (e) {
    /* 未配置大模型时后端会提示已找到相关片段 */
  } finally {
    qaLoading.value = false
  }
}

function remove(f) {
  uni.showModal({
    title: '删除确认',
    content: `删除「${f.fileName}」及其全部片段？`,
    success: async (r) => {
      if (r.confirm) {
        await api.knowledgeDelete(f.id)
        load()
      }
    },
  })
}

onShow(() => {
  load()
  startPolling()
})
onUnload(stopPolling)
</script>

<style scoped>
.tip {
  margin-top: 14rpx;
  font-size: 22rpx;
  color: #94a3b8;
}
.file {
  padding: 16rpx 0;
  border-bottom: 1rpx dashed #e5e7eb;
}
.file:last-child {
  border-bottom: none;
}
.file-head {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.ftag {
  font-size: 20rpx;
  background: #f1f5f9;
  color: #64748b;
  border-radius: 8rpx;
  padding: 2rpx 10rpx;
}
.fname {
  flex: 1;
  font-size: 27rpx;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.fsummary {
  font-size: 24rpx;
  color: #64748b;
  margin-top: 8rpx;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.fops {
  margin-top: 8rpx;
  display: flex;
  gap: 20rpx;
}
.op {
  font-size: 24rpx;
  padding: 4rpx 18rpx;
  border-radius: 10rpx;
}
.op.qa {
  color: #5b5bd6;
  border: 1rpx solid #5b5bd6;
}
.op.re {
  color: #d97706;
  border: 1rpx solid #d97706;
}
.op.del {
  color: #dc2626;
  border: 1rpx solid #dc2626;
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
  padding: 32rpx;
  max-height: 82vh;
  overflow-y: auto;
  box-sizing: border-box;
}
.modal-title {
  font-size: 30rpx;
  font-weight: 700;
  margin-bottom: 8rpx;
}
.sec {
  font-weight: 700;
  margin: 16rpx 0 8rpx;
}
.summary {
  font-size: 25rpx;
  color: #475569;
  line-height: 1.8;
  white-space: pre-line;
}
.chunk {
  font-size: 23rpx;
  color: #475569;
  background: #f8fafc;
  border-radius: 10rpx;
  padding: 12rpx;
  margin-bottom: 8rpx;
  line-height: 1.6;
}
.idx {
  color: #5b5bd6;
  font-weight: 700;
  margin-right: 8rpx;
}
.q-ipt {
  background: #f5f6fa;
  border-radius: 12rpx;
  padding: 16rpx;
  height: 110rpx;
  font-size: 27rpx;
  width: 100%;
  box-sizing: border-box;
  margin-bottom: 16rpx;
}
.answer {
  margin-top: 20rpx;
  font-size: 26rpx;
  line-height: 1.8;
  color: #1e293b;
  white-space: pre-wrap;
  border-top: 1rpx solid #e5e7eb;
  padding-top: 16rpx;
}
.refs {
  margin-top: 12rpx;
  font-size: 22rpx;
  color: #64748b;
}
.ref {
  margin-top: 6rpx;
}
</style>
