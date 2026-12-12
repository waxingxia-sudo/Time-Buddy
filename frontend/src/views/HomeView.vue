<script setup>
import { onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { getHealth } from '@/api/health'

const loading = ref(false)
const health = ref(null)
const errorMsg = ref('')

async function loadHealth() {
  loading.value = true
  errorMsg.value = ''
  try {
    const res = await getHealth()
    health.value = res.data
  } catch (e) {
    health.value = null
    errorMsg.value = '无法连接后端服务，请确认后端已启动（8080 端口）'
  } finally {
    loading.value = false
  }
}

onMounted(loadHealth)
</script>

<template>
  <div class="page">
    <header class="page-header">
      <h1>时序搭子</h1>
      <p class="subtitle">基于多智能体协作的大学生智能任务管理与个人成长平台</p>
    </header>

    <el-card class="health-card" shadow="hover">
      <template #header>
        <div class="card-header">
          <span>项目初始化验证 · 后端连接状态</span>
          <el-button :icon="Refresh" :loading="loading" size="small" @click="loadHealth">
            刷新
          </el-button>
        </div>
      </template>

      <el-skeleton v-if="loading && !health" :rows="3" animated />

      <el-alert v-else-if="errorMsg" :title="errorMsg" type="error" :closable="false" show-icon />

      <el-descriptions v-else-if="health" :column="2" border>
        <el-descriptions-item label="后端应用">{{ health.app }}</el-descriptions-item>
        <el-descriptions-item label="服务状态">
          <el-tag :type="health.status === 'UP' ? 'success' : 'warning'">{{ health.status }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="数据库">
          <el-tag :type="health.db === 'UP' ? 'success' : 'danger'">{{ health.db }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="数据库时间">{{ health.dbTime || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <p class="hint">
      前端 5173 端口已通过 Vite 代理访问后端 /api 接口。接口路径约定见
      <code>docs/project-spec.md</code> 第 7 节。
    </p>
  </div>
</template>

<style scoped>
.page {
  max-width: 860px;
  margin: 0 auto;
  padding: 40px 24px;
}
.page-header {
  text-align: center;
  margin-bottom: 32px;
}
.page-header h1 {
  margin: 0 0 8px;
  color: #4f46e5;
}
.subtitle {
  color: #64748b;
  margin: 0;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.hint {
  margin-top: 16px;
  color: #94a3b8;
  font-size: 13px;
  text-align: center;
}
</style>
