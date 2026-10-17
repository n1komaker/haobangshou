import { createRouter, createWebHashHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api.js'
// 路由表（含Profile/Error/404，P1-7）
import Login from '../views/Login.vue'
import Hall from '../views/Hall.vue'
import MyRequests from '../views/MyRequests.vue'
import Stat from '../views/Stat.vue'
import Admin from '../views/Admin.vue'
import Profile from '../views/Profile.vue'
import Error from '../views/Error.vue'
import RequestDetail from '../views/RequestDetail.vue'

const routes = [
  { path: '/login', component: Login },
  { path: '/', component: Hall },
  { path: '/request/:id', component: RequestDetail },
  { path: '/my', component: MyRequests },
  { path: '/stat', component: Stat },   // 仅管理员（守卫拦截）
  { path: '/admin', component: Admin }, // 仅管理员（守卫拦截）
  { path: '/profile', component: Profile },
  { path: '/error', component: Error },
  { path: '/:pathMatch(.*)*', component: Error }, // 404兜底
]
const router = createRouter({ history: createWebHashHistory(), routes })

// 管理员专属页面：非管理员一律拦回大厅（后端同样 403，双保险）
const ADMIN_PATHS = ['/admin', '/stat']

// 未登录访问业务页则跳登录；非管理员进管理/统计页拦回大厅
router.beforeEach(async (to) => {
  if (to.path !== '/login' && !localStorage.getItem('token')) return '/login'
  // 登录态身份核验：缓存的 userType 缺失时用 /users/me 实时补齐（防缓存丢失导致误拦）
  if (to.path !== '/login' && !localStorage.getItem('userType')) {
    try {
      const { data } = await api.get('/users/me')
      if (data?.data?.userType) localStorage.setItem('userType', data.data.userType)
    } catch { /* 401/网络异常交由 api 拦截器处理 */ }
  }
  if (ADMIN_PATHS.includes(to.path) && localStorage.getItem('userType') !== 'admin') {
    ElMessage.warning('仅管理员可访问')
    return '/'
  }
})
export default router
