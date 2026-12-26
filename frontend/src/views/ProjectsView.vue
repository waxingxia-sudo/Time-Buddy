<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api'
import { fmtDate } from '@/utils/format'

const projects = ref([])
const goals = ref([])
const dialog = reactive({ visible: false, id: null })
const form = reactive({ name: '', description: '', goalId: null, startDate: null, endDate: null, progress: 0 })

async function load() {
  const [p, g] = await Promise.all([api.projectList(), api.goalList()])
  projects.value = p.data
  goals.value = g.data
}

function goalName(goalId) {
  return goals.value.find((x) => x.id === goalId)?.title || '—'
}

function openCreate() {
  dialog.id = null
  Object.assign(form, { name: '', description: '', goalId: null, startDate: null, endDate: null, progress: 0 })
  dialog.visible = true
}

function openEdit(p) {
  dialog.id = p.id
  Object.assign(form, {
    name: p.name, description: p.description || '', goalId: p.goalId,
    startDate: p.startDate, endDate: p.endDate, progress: p.progress,
  })
  dialog.visible = true
}

async function save() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写项目名称')
    return
  }
  if (dialog.id) {
    await api.projectUpdate(dialog.id, form)
    ElMessage.success('项目已更新')
  } else {
    await api.projectCreate(form)
    ElMessage.success('项目已创建')
  }
  dialog.visible = false
  load()
}

function remove(p) {
  ElMessageBox.confirm(`删除项目「${p.name}」？`, '删除确认', { type: 'warning' })
    .then(async () => {
      await api.projectDelete(p.id)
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
        <span>沉淀个人项目经历，可关联长期目标</span>
        <div class="spacer" />
        <el-button type="primary" @click="openCreate"><el-icon><Plus /></el-icon>新建项目</el-button>
      </div>
    </el-card>

    <el-card class="page-card">
      <el-table :data="projects" stripe>
        <el-table-column prop="name" label="项目名称" min-width="180" />
        <el-table-column label="关联目标" min-width="160">
          <template #default="{ row }">{{ goalName(row.goalId) }}</template>
        </el-table-column>
        <el-table-column label="周期" width="200">
          <template #default="{ row }">{{ fmtDate(row.startDate) }} ~ {{ fmtDate(row.endDate) }}</template>
        </el-table-column>
        <el-table-column label="进度" width="140">
          <template #default="{ row }">
            <el-progress :percentage="row.progress" :stroke-width="8" />
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="110" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" plain @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!projects.length" description="还没有项目" />
    </el-card>

    <el-dialog v-model="dialog.visible" :title="dialog.id ? '编辑项目' : '新建项目'" width="540px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" maxlength="200" />
        </el-form-item>
        <el-form-item label="关联目标">
          <el-select v-model="form.goalId" clearable>
            <el-option v-for="g in goals" :key="g.id" :label="g.title" :value="g.id" />
          </el-select>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="开始日期">
              <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束日期">
              <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" />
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
</style>
