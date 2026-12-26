<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const profileForm = reactive({ nickname: '', email: '', avatar: '' })
const prefForm = reactive({
  dailyAvailableMinutes: 240,
  preferredStartTime: '08:00',
  preferredEndTime: '22:00',
  restDuration: 10,
  planningStyle: 'BALANCED',
})

async function load() {
  await store.fetchProfile()
  if (store.user) {
    Object.assign(profileForm, {
      nickname: store.user.nickname || '',
      email: store.user.email || '',
      avatar: store.user.avatar || '',
    })
  }
  const res = await api.preferences()
  const p = res.data
  Object.assign(prefForm, {
    dailyAvailableMinutes: p.dailyAvailableMinutes,
    preferredStartTime: (p.preferredStartTime || '08:00:00').slice(0, 5),
    preferredEndTime: (p.preferredEndTime || '22:00:00').slice(0, 5),
    restDuration: p.restDuration,
    planningStyle: p.planningStyle,
  })
}

async function saveProfile() {
  const res = await api.updateProfile(profileForm)
  store.user = res.data
  ElMessage.success('资料已保存')
}

async function savePrefs() {
  await api.updatePreferences(prefForm)
  ElMessage.success('偏好已保存，AI 规划将参考这些设置')
}

onMounted(load)
</script>

<template>
  <div>
    <el-row :gutter="16">
      <el-col :span="12">
        <el-card class="page-card">
          <template #header><b>个人资料</b></template>
          <el-form :model="profileForm" label-width="90px">
            <el-form-item label="用户名">
              <el-input :model-value="store.user?.username" disabled />
            </el-form-item>
            <el-form-item label="昵称">
              <el-input v-model="profileForm.nickname" maxlength="50" />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="profileForm.email" maxlength="100" />
            </el-form-item>
            <el-form-item label="头像地址">
              <el-input v-model="profileForm.avatar" placeholder="图片 URL（选填）" />
            </el-form-item>
            <el-button type="primary" @click="saveProfile">保存资料</el-button>
          </el-form>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card class="page-card">
          <template #header><b>时间与规划偏好</b></template>
          <el-form :model="prefForm" label-width="120px">
            <el-form-item label="每日可用时长">
              <el-input-number v-model="prefForm.dailyAvailableMinutes" :min="30" :max="960" :step="30" />
              <span class="unit">分钟</span>
            </el-form-item>
            <el-form-item label="每日开始时间">
              <el-time-select v-model="prefForm.preferredStartTime" start="06:00" step="00:30" end="12:00" />
            </el-form-item>
            <el-form-item label="每日结束时间">
              <el-time-select v-model="prefForm.preferredEndTime" start="18:00" step="00:30" end="24:00" />
            </el-form-item>
            <el-form-item label="任务间隔休息">
              <el-input-number v-model="prefForm.restDuration" :min="0" :max="60" :step="5" />
              <span class="unit">分钟</span>
            </el-form-item>
            <el-form-item label="规划风格">
              <el-radio-group v-model="prefForm.planningStyle">
                <el-radio value="BALANCED">均衡</el-radio>
                <el-radio value="FOCUSED">专注</el-radio>
                <el-radio value="FLEXIBLE">灵活</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-button type="primary" @click="savePrefs">保存偏好</el-button>
          </el-form>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.unit { margin-left: 8px; color: #64748b; font-size: 13px; }
</style>
