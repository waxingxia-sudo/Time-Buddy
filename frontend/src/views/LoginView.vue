<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const store = useUserStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await store.login(form.username, form.password)
    ElMessage.success('登录成功')
    router.push(route.query.redirect || '/workbench')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <el-card class="auth-card">
      <div class="brand">
        <div class="logo"><el-icon :size="26"><AlarmClock /></el-icon></div>
        <h1>不鸽计划</h1>
        <p>基于多智能体协作的智能任务管理平台</p>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="submit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" :prefix-icon="'User'" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="密码" :prefix-icon="'Lock'" />
        </el-form-item>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">
          登 录
        </el-button>
        <div class="tips">
          还没有账号？<router-link to="/register">立即注册</router-link>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #5b5bd6 0%, #7c6ee0 50%, #9d8bf0 100%);
  position: relative;
  overflow: hidden;
}
.auth-page::before,
.auth-page::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}
.auth-page::before {
  width: 460px;
  height: 460px;
  left: -120px;
  top: -140px;
  background: rgba(255, 255, 255, 0.12);
}
.auth-page::after {
  width: 560px;
  height: 560px;
  right: -160px;
  bottom: -200px;
  background: rgba(255, 255, 255, 0.09);
}
.auth-card {
  width: 400px;
  border-radius: 20px;
  box-shadow: 0 24px 64px -16px rgba(23, 20, 60, 0.45);
  position: relative;
  z-index: 1;
}
.auth-card :deep(.el-card__body) {
  padding: 34px 34px 26px;
}
.brand {
  text-align: center;
  margin-bottom: 24px;
}
.logo {
  width: 60px;
  height: 60px;
  margin: 0 auto 12px;
  border-radius: 18px;
  background: linear-gradient(135deg, #6366e8, #9d8bf0);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8px 20px -6px rgba(91, 91, 214, 0.6);
}
.brand h1 {
  margin: 0 0 4px;
  font-size: 24px;
  color: #26224e;
  letter-spacing: 1px;
}
.brand p {
  margin: 0;
  font-size: 12px;
  color: #94a3b8;
}
.submit {
  width: 100%;
  margin-top: 4px;
}
.tips {
  margin-top: 14px;
  text-align: center;
  font-size: 13px;
  color: #64748b;
}
.tips a {
  color: #5b5bd6;
}
</style>
