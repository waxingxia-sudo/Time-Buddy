import request from './request'

/** 全部后端接口封装，与报告三表 3-3 的接口清单一致 */
export const api = {
  // 认证与用户
  register: (data) => request.post('/auth/register', data),
  login: (data) => request.post('/auth/login', data),
  logout: () => request.post('/auth/logout'),
  profile: () => request.get('/user/profile'),
  updateProfile: (data) => request.put('/user/profile', data),
  preferences: () => request.get('/user/preferences'),
  updatePreferences: (data) => request.put('/user/preferences', data),

  // 工作台
  workbenchToday: () => request.get('/workbench/today'),

  // 任务与子任务
  taskPage: (params) => request.get('/tasks', { params }),
  taskRisks: (threshold = 40) => request.get('/tasks/risks', { params: { threshold } }),
  taskCreate: (data) => request.post('/tasks', data),
  taskDetail: (id) => request.get(`/tasks/${id}`),
  taskUpdate: (id, data) => request.put(`/tasks/${id}`, data),
  taskStatus: (id, status) => request.put(`/tasks/${id}/status`, { status }),
  taskDelete: (id) => request.delete(`/tasks/${id}`),
  subtaskAdd: (taskId, data) => request.post(`/tasks/${taskId}/subtasks`, data),
  subtaskBatch: (taskId, list) => request.post(`/tasks/${taskId}/subtasks/batch`, list),
  subtaskUpdate: (taskId, sid, data) => request.put(`/tasks/${taskId}/subtasks/${sid}`, data),
  subtaskDelete: (taskId, sid) => request.delete(`/tasks/${taskId}/subtasks/${sid}`),

  // 日程
  scheduleRange: (from, to) => request.get('/schedules', { params: { from, to } }),
  scheduleCreate: (data) => request.post('/schedules', data),
  scheduleUpdate: (id, data) => request.put(`/schedules/${id}`, data),
  scheduleStatus: (id, status) => request.put(`/schedules/${id}/status`, { status }),
  scheduleDelete: (id) => request.delete(`/schedules/${id}`),

  // Agent
  agentStatus: () => request.get('/agent/status'),
  planning: (goal, replan = false) => request.post('/agent/planning', { goal, replan }),
  agentSessions: () => request.get('/agent/sessions'),
  agentSession: (id) => request.get(`/agent/sessions/${id}`),
  pendingPlans: () => request.get('/agent/plans/pending'),
  agentPlan: (id) => request.get(`/agent/plans/${id}`),
  planConfirm: (id) => request.post(`/agent/plans/${id}/confirm`),
  planReject: (id) => request.post(`/agent/plans/${id}/reject`),
  parseTask: (text) => request.post('/agent/parse-task', { text }),
  generateSubtasks: (taskId) => request.post('/agent/subtasks/generate', { taskId }),
  dailyAdvice: () => request.post('/agent/daily-advice'),

  // 知识库
  knowledgeUpload: (formData) =>
    request.post('/knowledge/files', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 120000,
    }),
  knowledgeFiles: () => request.get('/knowledge/files'),
  knowledgeDetail: (id) => request.get(`/knowledge/files/${id}`),
  knowledgeReparse: (id) => request.post(`/knowledge/files/${id}/reparse`),
  knowledgeDelete: (id) => request.delete(`/knowledge/files/${id}`),
  knowledgeQa: (fileId, question) => request.post('/knowledge/qa', { fileId, question }),

  // 目标 / 项目 / 成长
  goalList: () => request.get('/goals'),
  goalCreate: (data) => request.post('/goals', data),
  goalUpdate: (id, data) => request.put(`/goals/${id}`, data),
  goalComplete: (id) => request.put(`/goals/${id}/complete`),
  goalDelete: (id) => request.delete(`/goals/${id}`),
  projectList: () => request.get('/projects'),
  projectCreate: (data) => request.post('/projects', data),
  projectUpdate: (id, data) => request.put(`/projects/${id}`, data),
  projectDelete: (id) => request.delete(`/projects/${id}`),
  growthSummary: () => request.get('/growth/summary'),
  growthRecords: () => request.get('/growth/records'),
}

export default api
