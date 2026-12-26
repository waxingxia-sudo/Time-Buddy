export const TASK_TYPES = {
  ASSIGNMENT: '作业',
  EXAM: '考试',
  COMPETITION: '竞赛',
  PROJECT: '项目',
  PERSONAL: '个人',
}

export const PRIORITY = { 1: '高', 2: '中', 3: '低' }
export const PRIORITY_TAG = { 1: 'danger', 2: 'warning', 3: 'info' }

export const STATUS = {
  TODO: '待开始',
  IN_PROGRESS: '进行中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
}
export const STATUS_TAG = {
  TODO: 'info',
  IN_PROGRESS: 'primary',
  COMPLETED: 'success',
  CANCELLED: 'danger',
}

export const PLAN_STATUS = {
  PENDING: '待确认',
  CONFIRMED: '已确认',
  REJECTED: '已拒绝',
  APPLIED: '已写入日程',
  FAILED: '生成失败',
}

export function riskLevel(r) {
  const v = Number(r) || 0
  return v < 40 ? '低风险' : v < 70 ? '中风险' : '高风险'
}

export function riskTag(r) {
  const v = Number(r) || 0
  return v < 40 ? 'success' : v < 70 ? 'warning' : 'danger'
}

export function fmt(dt) {
  if (!dt) return '—'
  return String(dt).replace('T', ' ').slice(0, 16)
}

export function fmtDate(d) {
  if (!d) return '—'
  return String(d).slice(0, 10)
}

export function daysLeft(deadline) {
  if (!deadline) return null
  const diff = new Date(String(deadline).replace('T', ' ')).getTime() - Date.now()
  if (Number.isNaN(diff)) return null
  return Math.ceil(diff / 86400000)
}

export function toDateStr(d) {
  const x = d instanceof Date ? d : new Date(d)
  const p = (n) => String(n).padStart(2, '0')
  return `${x.getFullYear()}-${p(x.getMonth() + 1)}-${p(x.getDate())}`
}
