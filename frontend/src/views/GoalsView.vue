<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api'
import { fmtDate } from '@/utils/format'

const goals = ref([])
const dialog = reactive({ visible: false, id: null })
const form = reactive({ title: '', description: '', goalType: 'PERSONAL', startDate: null, targetDate: null, progress: 0 })

const TYPES = { EXAM: '考试', CODING: '编程', FITNESS: '健身', PERSONAL: '个人' }

async function load() {
  const res = await api.goalList()
  goals.value = res.data
}

function openCreate() {
  dialog.id = null
  Object.assign(form, { title: '', description: '', goalType: 'PERSONAL', startDate: null, targetDate: null, progress: 0 })
  dialog.visible = true
}

function openEdit(g) {
  dialog.id = g.id
  Object.assign(form, {
    title: g.title, description: g.description || '', goalType: g.goalType,
    startDate: g.startDate, targetDate: g.targetDate, progress: g.progress,
  })
  dialog.visible = true
}

async function save() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写目标标题')
    return
  }
  if (dialog.id) {
    await api.goalUpdate(dialog.id, form)
    ElMessage.success('目标已更新')
  } else {
    await api.goalCreate(form)
    ElMessage.success('目标已创建')
  }
  dialog.visible = false
  load()
}

async function complete(g) {
  await api.goalComplete(g.id)
  ElMessage.success('目标达成！成长积分 +20')
  load()
}

function remove(g) {
  ElMessageBox.confirm(`删除目标「${g.title}」？`, '删除确认', { type: 'warning' })
    .then(async () => {
      await api.goalDelete(g.id)
      load()
    })
    .catch(() => {})
}

onMounted(load)
</script>

<template>
  <div>
    <el-card class="page-card">
      <div class="bar">
        <span>长期目标管理，达成目标将获得成长积分</span>
        <div class="spacer" />
        <el-button type="primary" @click="openCreate"><el-icon><Plus /></el-icon>新建目标</el-button>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="8" v-for="g in goals" :key="g.id">
        <el-card class="page-card goal">
          <div class="head">
            <el-tag size="small">{{ TYPES[g.goalType] || g.goalType }}</el-tag>
            <el-tag size="small" :type="g.status === 'COMPLETED' ? 'success' : g.status === 'IN_PROGRESS' ? 'primary' : 'info'">
              {{ g.status === 'COMPLETED' ? '已达成' : g.status === 'IN_PROGRESS' ? '进行中' : g.status }}
            </el-tag>
          </div>
          <h3>{{ g.title }}</h3>
          <p class="desc">{{ g.description || '暂无描述' }}</p>
          <div class="dates">{{ fmtDate(g.startDate) }} → {{ fmtDate(g.targetDate) }}</div>
          <el-progress :percentage="g.progress" :stroke-width="10" />
          <div class="ops">
            <el-button size="small" @click="openEdit(g)">编辑</el-button>
            <el-button v-if="g.status !== 'COMPLETED'" size="small" type="success" plain @click="complete(g)">达成</el-button>
            <el-button size="small" type="danger" plain @click="remove(g)">删除</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
    <el-empty v-if="!goals.length" description="还没有目标，创建一个吧" />

    <el-dialog v-model="dialog.visible" :title="dialog.id ? '编辑目标' : '新建目标'" width="520px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题" required>
          <el-input v-model="form.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.goalType">
            <el-option v-for="(label, key) in TYPES" :key="key" :label="label" :value="key" />
          </el-select>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="开始日期">
              <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="目标日期">
              <el-date-picker v-model="form.targetDate" type="date" value-format="YYYY-MM-DD" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="进度%">
        <el-input-number v-model="form.progress" :min="0" :max="100" :step="10" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.bar { display: flex; align-items: center; color: #64748b; font-size: 13px; }
.spacer { flex: 1; }
.goal h3 { margin: 10px 0 6px; font-size: 16px; }
.desc { color: #64748b; font-size: 13px; min-height: 36px; }
.dates { font-size: 12px; color: #94a3b8; margin-bottom: 8px; }
.ops { margin-top: 12px; display: flex; gap: 8px; }
</style>
