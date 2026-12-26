<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api'

const files = ref([])
const drawer = reactive({ visible: false, file: null, chunks: [] })
const qa = reactive({ visible: false, fileId: null, question: '', answer: '', refs: [], loading: false })
const uploadRef = ref()

const PARSE_STATUS = {
  PENDING: ['待解析', 'info'],
  PARSING: ['解析中', 'primary'],
  SUCCESS: ['解析成功', 'success'],
  FAILED: ['解析失败', 'danger'],
}

async function load() {
  const res = await api.knowledgeFiles()
  files.value = res.data
}

async function customUpload({ file, onSuccess, onError }) {
  const fd = new FormData()
  fd.append('file', file)
  try {
    await api.knowledgeUpload(fd)
    ElMessage.success('上传成功，正在后台解析…')
    onSuccess?.()
    setTimeout(load, 800)
  } catch (e) {
    onError?.(e)
  }
}

function beforeUpload(file) {
  const ok = /\.(pdf|docx|pptx)$/i.test(file.name)
  if (!ok) ElMessage.error('仅支持 PDF / DOCX / PPTX')
  if (file.size > 20 * 1024 * 1024) {
    ElMessage.error('文件不能超过 20MB')
    return false
  }
  return ok
}

async function openDetail(f) {
  const res = await api.knowledgeDetail(f.id)
  drawer.file = res.data.file
  drawer.chunks = res.data.chunks
  drawer.visible = true
}

async function reparse(f) {
  await api.knowledgeReparse(f.id)
  ElMessage.success('已开始重新解析')
  setTimeout(load, 800)
}

function remove(f) {
  ElMessageBox.confirm(`删除文件「${f.fileName}」及其全部片段？`, '删除确认', { type: 'warning' })
    .then(async () => {
      await api.knowledgeDelete(f.id)
      ElMessage.success('已删除')
      load()
    })
    .catch(() => {})
}

function openQa(f) {
  qa.fileId = f.id
  qa.question = ''
  qa.answer = ''
  qa.refs = []
  qa.visible = true
}

async function ask() {
  if (!qa.question.trim()) return
  qa.loading = true
  qa.answer = ''
  try {
    const res = await api.knowledgeQa(qa.fileId, qa.question)
    qa.answer = res.data.answer
    qa.refs = res.data.refs || []
  } finally {
    qa.loading = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <el-card class="page-card">
      <template #header><b>上传课程资料（PDF / DOCX / PPTX，≤20MB）</b></template>
      <el-upload
        ref="uploadRef"
        drag
        multiple
        :http-request="customUpload"
        :before-upload="beforeUpload"
        accept=".pdf,.docx,.pptx"
      >
        <el-icon :size="40" class="up-icon"><UploadFilled /></el-icon>
        <div class="el-upload__text">拖拽文件到此处，或 <em>点击上传</em></div>
      </el-upload>
    </el-card>

    <el-card class="page-card">
      <template #header><b>我的资料（{{ files.length }}）</b></template>
      <el-empty v-if="!files.length" description="还没有上传资料" />
      <div v-for="f in files" :key="f.id" class="file-item">
        <div class="file-main">
          <el-tag size="small">{{ f.fileType }}</el-tag>
          <b class="name">{{ f.fileName }}</b>
          <el-tag size="small" :type="PARSE_STATUS[f.parseStatus]?.[1]">{{ PARSE_STATUS[f.parseStatus]?.[0] }}</el-tag>
          <span class="size">{{ (f.fileSize / 1024).toFixed(0) }} KB</span>
        </div>
        <div class="summary" v-if="f.summary">{{ f.summary }}</div>
        <div class="ops">
          <el-button size="small" text type="primary" @click="openDetail(f)">详情</el-button>
          <el-button size="small" text type="primary" @click="openQa(f)">提问</el-button>
          <el-button size="small" text @click="reparse(f)">重新解析</el-button>
          <el-button size="small" text type="danger" @click="remove(f)">删除</el-button>
        </div>
      </div>
    </el-card>

    <!-- 详情抽屉 -->
    <el-drawer v-model="drawer.visible" :title="drawer.file?.fileName" size="520px">
      <template v-if="drawer.file">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="解析状态">{{ PARSE_STATUS[drawer.file.parseStatus]?.[0] }}</el-descriptions-item>
          <el-descriptions-item label="片段数">{{ drawer.chunks.length }}</el-descriptions-item>
        </el-descriptions>
        <div class="sum-card">
          <div class="sum-title">📌 AI 学习摘要</div>
          <div class="sum-body">{{ drawer.file.summary || '解析完成后自动生成' }}</div>
        </div>
        <div class="section-head"><b>文本片段预览（前 10 段）</b></div>
        <div v-for="c in drawer.chunks.slice(0, 10)" :key="c.id" class="chunk">
          <span class="idx">#{{ c.chunkIndex }}</span>{{ c.content.slice(0, 200) }}…
        </div>
      </template>
    </el-drawer>

    <!-- 智能问答 -->
    <el-dialog v-model="qa.visible" title="基于资料智能问答" width="640px">
      <el-input v-model="qa.question" type="textarea" :rows="2" placeholder="例如：这一章的重点是什么？哪个公式考试必考？" @keyup.enter="ask" />
      <div class="qa-actions">
        <el-button type="primary" :loading="qa.loading" @click="ask">提问</el-button>
      </div>
      <div v-if="qa.answer" class="answer">
        <div class="answer-text">{{ qa.answer }}</div>
        <div v-if="qa.refs.length" class="refs">
          <b>引用片段：</b>
          <div v-for="r in qa.refs" :key="r.chunkIndex" class="ref">[片段{{ r.chunkIndex }}] {{ r.preview }}…</div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.up-icon { color: #5b5bd6; margin-bottom: 8px; }
.file-item { padding: 12px 4px; border-bottom: 1px dashed #e5e7eb; }
.file-main { display: flex; align-items: center; gap: 10px; }
.file-main .name { color: #1e293b; }
.size { font-size: 12px; color: #94a3b8; }
.summary { font-size: 13px; color: #64748b; margin-top: 6px; line-height: 1.6; white-space: pre-line; }
.ops { margin-top: 6px; display: flex; gap: 4px; }
.sum-card {
  margin: 16px 0;
  background: #f8f8fd;
  border-radius: 12px;
  padding: 14px 16px;
}
.sum-title {
  font-weight: 700;
  color: #26224e;
  margin-bottom: 8px;
}
.sum-body {
  white-space: pre-line;
  font-size: 13px;
  line-height: 1.8;
  color: #334155;
}
.section-head { margin: 16px 0 8px; }
.chunk {
  font-size: 12px;
  color: #475569;
  background: #f8fafc;
  border-radius: 6px;
  padding: 8px;
  margin-bottom: 6px;
  line-height: 1.6;
}
.chunk .idx { color: #5b5bd6; font-weight: 700; margin-right: 6px; }
.qa-actions { margin: 10px 0; }
.answer { border-top: 1px solid #e5e7eb; padding-top: 12px; }
.answer-text { white-space: pre-wrap; line-height: 1.8; color: #1e293b; }
.refs { margin-top: 10px; font-size: 12px; color: #64748b; }
.ref { margin-top: 4px; }
</style>
