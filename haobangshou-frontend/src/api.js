import axios from 'axios'
import { ElMessage } from 'element-plus'
// 统一axios实例（P0-2）：baseURL + 自动带token + 统一判code + 401跳登录 + 403回大厅
const api = axios.create({ baseURL: '/api' })
api.interceptors.request.use((c) => {
  const t = localStorage.getItem('token')
  if (t) c.headers.Authorization = `Bearer ${t}`
  return c
})
// 无权限统一处理：提示并回大厅（管理/统计页仅管理员可访问）
const forbid = () => {
  ElMessage.error('无权限，仅管理员可访问')
  if (location.hash !== '#/') location.hash = '#/'
}
api.interceptors.response.use(
  (r) => {
    if (r.data && r.data.code !== 200) {
      if (r.data.code === 403) forbid()
      throw new Error(r.data.msg) // 业务失败抛错，前端catch弹提示
    }
    return r
  },
  (e) => {
    if (e.response?.status === 401) location.hash = '#/login'
    else if (e.response?.status === 403) forbid()
    throw e
  }
)
export default api
