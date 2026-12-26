import { request, uploadFile } from '@/utils/request'

/** 小程序端接口封装（与 Web 端 api/index.js 同一套后端） */
export const api = {
  // 认证与用户
  register: (data) => request({ url: '/auth/register', method: 'POST', data }),
  login: (data) => request({ url: '/auth/login', method: 'POST', data }),
  profile: () => request({ url: '/user/profile' }),
  updateProfile: (data) => request({ url: '/user/profile', method: 'PUT', data }),
  preferences: () => request({ url: '/user/preferences' }),
  updatePreferences: (data) => request({ url: '/user/preferences', method: 'PUT', data }),

  // 工作台
  workbenchToday: () => request({ url: '/workbench/today' }),

  // 任务与子任务
  taskPage: (params) => request({ url: '/tasks', data: params }),
  taskRisks: (threshold = 40) => request({ url: '/tasks/risks', data: { threshold } }),
  taskCreate: (data) => request({ url: '/tasks', method: 'POST', data }),
  taskDetail: (id) => request({ url: `/tasks/${id}` }),
  taskUpdate: (id, data) => request({ url: `/tasks/${id}`, method: 'PUT', data }),
  taskStatus: (id, status) => request({ url: `/tasks/${id}/status`, method: 'PUT', data: { status } }),
  taskDelete: (id) => request({ url: `/tasks/${id}`, method: 'DELETE' }),
  subtaskAdd: (taskId, data) => request({ url: `/tasks/${taskId}/subtasks`, method: 'POST', data }),
  subtaskUpdate: (taskId, sid, data) => request({ url: `/tasks/${taskId}/subtasks/${sid}`, method: 'PUT', data }),
  subtaskDelete: (taskId, sid) => request({ url: `/tasks/${taskId}/subtasks/${sid}`, method: 'DELETE' }),
  subtaskBatch: (taskId, list) => request({ url: `/tasks/${taskId}/subtasks/batch`, method: 'POST', data: list }),

  // 日程
  scheduleRange: (from, to) => request({ url: '/schedules', data: { from, to } }),
  scheduleCreate: (data) => request({ url: '/schedules', method: 'POST', data }),
  scheduleStatus: (id, status) => request({ url: `/schedules/${id}/status`, method: 'PUT', data: { status } }),
  scheduleDelete: (id) => request({ url: `/schedules/${id}`, method: 'DELETE' }),

  // Agent
  agentStatus: () => request({ url: '/agent/status' }),
  planning: (goal, replan = false) => request({ url: '/agent/planning', method: 'POST', data: { goal, replan } }),
  agentSessions: () => request({ url: '/agent/sessions' }),
  agentSession: (id) => request({ url: `/agent/sessions/${id}` }),
  agentPlan: (id) => request({ url: `/agent/plans/${id}` }),
  planConfirm: (id) => request({ url: `/agent/plans/${id}/confirm`, method: 'POST' }),
  planReject: (id) => request({ url: `/agent/plans/${id}/reject`, method: 'POST' }),
  generateSubtasks: (taskId) => request({ url: '/agent/subtasks/generate', method: 'POST', data: { taskId } }),
  parseTask: (text) => request({ url: '/agent/parse-task', method: 'POST', data: { text } }),
  dailyAdvice: () => request({ url: '/agent/daily-advice', method: 'POST' }),

  // 知识库
  knowledgeUpload: uploadFile,
  knowledgeFiles: () => request({ url: '/knowledge/files' }),
  knowledgeDetail: (id) => request({ url: `/knowledge/files/${id}` }),
  knowledgeReparse: (id) => request({ url: `/knowledge/files/${id}/reparse`, method: 'POST' }),
  knowledgeDelete: (id) => request({ url: `/knowledge/files/${id}`, method: 'DELETE' }),
  knowledgeQa: (fileId, question) => request({ url: '/knowledge/qa', method: 'POST', data: { fileId, question } }),

  // 目标 / 成长
  goalList: () => request({ url: '/goals' }),
  goalComplete: (id) => request({ url: `/goals/${id}/complete`, method: 'PUT' }),
  growthSummary: () => request({ url: '/growth/summary' }),
  growthRecords: () => request({ url: '/growth/records' }),
}

export default api
