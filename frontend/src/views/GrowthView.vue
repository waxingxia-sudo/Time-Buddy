<script setup>
import { onMounted, ref } from 'vue'
import { api } from '@/api'

const summary = ref(null)
const records = ref([])

const TYPE_MAP = {
  TASK_DONE: ['完成任务', 'success'],
  NO_DELAY: ['未鸽奖励', 'primary'],
  GOAL_DONE: ['目标达成', 'warning'],
  POINT: ['积分调整', 'info'],
}

async function load() {
  const [s, r] = await Promise.all([api.growthSummary(), api.growthRecords()])
  summary.value = s.data
  records.value = r.data
}

onMounted(load)
</script>

<template>
  <div v-if="summary">
    <el-row :gutter="16">
      <el-col :span="6">
        <el-card class="page-card stat">
          <div class="num">{{ summary.totalPoints }}</div>
          <div class="label">成长总积分</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="page-card stat">
          <div class="num">{{ summary.counts.TASK_DONE }}</div>
          <div class="label">完成任务（+5/个）</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="page-card stat">
          <div class="num">{{ summary.counts.NO_DELAY }}</div>
          <div class="label">未鸽奖励（+10/次）</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="page-card stat">
          <div class="num">{{ summary.counts.GOAL_DONE }}</div>
          <div class="label">达成目标（+20/个）</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="page-card">
      <template #header><b>成长记录</b></template>
      <el-empty v-if="!records.length" description="完成任务、达成目标即可获得积分" />
      <el-table v-else :data="records" stripe size="small">
        <el-table-column label="类型" width="120">
          <template #default="{ row }">
            <el-tag size="small" :type="TYPE_MAP[row.recordType]?.[1] || 'info'">{{ TYPE_MAP[row.recordType]?.[0] || row.recordType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="260" />
        <el-table-column label="积分" width="90">
          <template #default="{ row }">
            <b :class="row.points >= 0 ? 'plus' : 'minus'">{{ row.points >= 0 ? '+' : '' }}{{ row.points }}</b>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ row.createTime?.replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.stat { text-align: center; }
.stat .num { font-size: 30px; font-weight: 700; color: #5b5bd6; }
.stat .label { margin-top: 4px; color: #64748b; font-size: 13px; }
.plus { color: #16a34a; }
.minus { color: #dc2626; }
</style>
