<template>
  <view class="page">
    <view class="hero">
      <text class="logo">⏰</text>
      <text class="title">不鸽计划</text>
      <text class="subtitle">多智能体协作 · 拒绝拖延</text>
    </view>

    <view class="card form">
      <view class="tabs">
        <text class="tab" :class="{ on: mode === 'login' }" @click="mode = 'login'">登录</text>
        <text class="tab" :class="{ on: mode === 'register' }" @click="mode = 'register'">注册</text>
      </view>

      <input v-model="form.username" class="ipt" placeholder="用户名（3-50 字符）" />
      <input v-model="form.password" class="ipt" password placeholder="密码（至少 6 位）" />
      <input v-if="mode === 'register'" v-model="form.nickname" class="ipt" placeholder="昵称（选填）" />
      <input v-if="mode === 'register'" v-model="form.email" class="ipt" placeholder="邮箱（选填）" />

      <button class="btn-primary submit" :disabled="loading" @click="submit">
        {{ loading ? '请稍候…' : mode === 'login' ? '登 录' : '注 册' }}
      </button>
      <text v-if="mode === 'register'" class="tip">注册即自动登录，并初始化默认规划偏好</text>
    </view>
  </view>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const mode = ref('login')
const loading = ref(false)
const form = reactive({ username: '', password: '', nickname: '', email: '' })

// 首次使用先看新手指引（guide 页加载时即写 guide_seen，看完/跳过/退出都不再自动弹）
onShow(() => {
  if (!uni.getStorageSync('guide_seen')) {
    uni.navigateTo({ url: '/pages/guide/guide' })
  }
})

async function submit() {
  if (!form.username.trim() || !form.password) {
    uni.showToast({ title: '请填写用户名和密码', icon: 'none' })
    return
  }
  loading.value = true
  try {
    if (mode.value === 'login') {
      await store.login(form.username, form.password)
    } else {
      if (form.password.length < 6) {
        uni.showToast({ title: '密码至少 6 位', icon: 'none' })
        return
      }
      await store.register({
        username: form.username,
        password: form.password,
        nickname: form.nickname || undefined,
        email: form.email || undefined,
      })
    }
    uni.showToast({ title: '欢迎回来', icon: 'success' })
    setTimeout(() => uni.switchTab({ url: '/pages/workbench/workbench' }), 400)
  } catch (e) {
    /* 错误 toast 已由 request 统一弹出 */
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: linear-gradient(160deg, #5b5bd6, #9d8bf0);
  padding: 80rpx 40rpx;
}
.hero {
  text-align: center;
  color: #ffffff;
  margin-bottom: 60rpx;
}
.logo {
  font-size: 80rpx;
}
.title {
  display: block;
  font-size: 44rpx;
  font-weight: 700;
  margin-top: 12rpx;
}
.subtitle {
  font-size: 26rpx;
  opacity: 0.85;
}
.form {
  margin: 0;
}
.tabs {
  display: flex;
  margin-bottom: 28rpx;
}
.tab {
  flex: 1;
  text-align: center;
  font-size: 30rpx;
  color: #94a3b8;
  padding-bottom: 14rpx;
  border-bottom: 4rpx solid transparent;
}
.tab.on {
  color: #5b5bd6;
  font-weight: 700;
  border-bottom-color: #5b5bd6;
}
.ipt {
  background: #f5f6fa;
  border-radius: 14rpx;
  padding: 20rpx 24rpx;
  margin-bottom: 20rpx;
  font-size: 28rpx;
}
.submit {
  margin-top: 12rpx;
}
.tip {
  display: block;
  text-align: center;
  color: #94a3b8;
  font-size: 22rpx;
  margin-top: 16rpx;
}
</style>
