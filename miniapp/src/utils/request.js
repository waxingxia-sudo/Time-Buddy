// 统一请求封装
// 开发者工具模拟器与真机调试都用电脑局域网 IP（手机上的 localhost 指手机自己）
// IP 变了就改这里；仅模拟器调试可改回 http://localhost:8080/api
export const BASE_URL = 'http://10.100.253.32:8080/api'

function authHeader(extra) {
  const token = uni.getStorageSync('token')
  return token ? { Authorization: 'Bearer ' + token, ...(extra || {}) } : { ...(extra || {}) }
}

/** uni.request 会把 undefined/null 序列化成字面量 "undefined"/"null" 发给后端，先剔除；数组 body 原样通过 */
function cleanParams(data) {
  if (!data || typeof data !== 'object' || Array.isArray(data)) return data
  const out = {}
  for (const k of Object.keys(data)) {
    const v = data[k]
    if (v !== undefined && v !== null && v !== '') out[k] = v
  }
  return out
}

export function request({ url, method = 'GET', data, quiet = false }) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: BASE_URL + url,
      method,
      data: cleanParams(data),
      timeout: 60000,
      header: authHeader(),
      success: (res) => {
        const body = res.data || {}
        if (res.statusCode === 401 || body.code === 401) {
          uni.removeStorageSync('token')
          uni.reLaunch({ url: '/pages/login/login' })
          reject(new Error('未登录'))
          return
        }
        if (body.code === 0) {
          resolve(body)
        } else {
          if (!quiet) uni.showToast({ title: body.message || '请求失败', icon: 'none' })
          reject(new Error(body.message || '请求失败'))
        }
      },
      fail: () => {
        if (!quiet) uni.showToast({ title: '网络异常，请确认后端已启动', icon: 'none' })
        reject(new Error('网络异常'))
      },
    })
  })
}

export function uploadFile(filePath) {
  return new Promise((resolve, reject) => {
    uni.uploadFile({
      url: BASE_URL + '/knowledge/files',
      filePath,
      name: 'file',
      timeout: 120000,
      header: authHeader(),
      success: (res) => {
        let body = {}
        try {
          body = JSON.parse(res.data)
        } catch (e) {
          /* ignore */
        }
        if (body.code === 0) {
          resolve(body)
        } else {
          uni.showToast({ title: body.message || '上传失败', icon: 'none' })
          reject(new Error(body.message || '上传失败'))
        }
      },
      fail: (err) => {
        const msg = (err && err.errMsg) || '上传失败'
        // 常见：url not in domain list = 没勾「不校验合法域名」
        const hint = msg.indexOf('domain') > -1 ? '请勾选「不校验合法域名」' : msg
        uni.showToast({ title: '上传失败：' + hint, icon: 'none' })
        reject(new Error(hint))
      },
    })
  })
}

export default request
