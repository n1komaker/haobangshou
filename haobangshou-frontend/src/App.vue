<template>
  <!-- 业务主框架：登录页独立全屏（无导航）；登录后才展示导航，且导航内无登录/注册入口 -->
  <div v-if="isLogin" class="login-only">
    <router-view />
  </div>
  <div v-else class="app-shell">
    <!-- 顶栏：菜单与账号区分离，避免el-menu省略号吞掉账号 -->
    <header class="topbar">
      <span class="brand-mini">好帮手</span>
      <el-menu mode="horizontal" router :default-active="$route.path" class="nav" :ellipsis="false">
        <el-menu-item index="/">需求大厅</el-menu-item>
        <el-menu-item index="/my">我的发布</el-menu-item>
        <el-menu-item index="/stat" v-if="isAdmin">月统计</el-menu-item>
        <el-menu-item index="/admin" v-if="isAdmin">管理</el-menu-item>
        <el-menu-item index="/profile">个人中心</el-menu-item>
      </el-menu>
      <div class="userbox">
        <span class="avatar">{{ (username || '账').slice(0, 1) }}</span>
        <button class="account" @click="askLogout" :title="username">{{ username || '我的账号' }}</button>
      </div>
    </header>
    <div class="body"><router-view /></div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import api from './api.js'

// 登录页隐藏导航：仅 /login 全屏，其余走业务框架
const route = useRoute()
const router = useRouter()
const isLogin = computed(() => route.path === '/login')
// 管理员才可见管理页：登录时写入localStorage，路由变化时重新计算
const isAdmin = computed(() => route.path && localStorage.getItem('userType') === 'admin')
// 右侧账号名称：优先读登录时存的用户名，缺失则调一次/me回填
const username = ref(localStorage.getItem('username') || '')
const ensureName = async () => {
  if (isLogin.value || username.value) return
  try {
    const { data } = await api.get('/users/me')
    if (data?.data?.username) { username.value = data.data.username; localStorage.setItem('username', username.value) }
  } catch { /* 静默：拦截器会处理401 */ }
}
watch(() => route.path, () => {
  username.value = localStorage.getItem('username') || username.value
  ensureName()
}, { immediate: true })

// 点击账号名：二次确认弹窗；确认退出则清凭证跳登录，取消则停留
const askLogout = async () => {
  try {
    await ElMessageBox.confirm('确认是否退出登录', '退出登录', {
      confirmButtonText: '确认退出',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch { return } // 取消：关闭弹窗停留当前页
  localStorage.removeItem('token')
  localStorage.removeItem('userType')
  localStorage.removeItem('username')
  username.value = ''
  router.push('/login')
}
</script>

<style scoped>
.login-only { min-height: 100vh; }
.app-shell { min-height: 100vh; background: var(--bg); }
/* 顶栏独立flex：菜单占满剩余宽度且不折叠省略，账号区固定右端 */
.topbar { display: flex; align-items: center; gap: 16px; padding: 0 16px; background: var(--card); border-bottom: 1px solid var(--line); }
.brand-mini { font-weight: 800; letter-spacing: 2px; color: var(--brand-600); font-size: 17px; white-space: nowrap; }
.nav { flex: 1; border-bottom: 0; min-width: 0; }
/* 右侧账号区：头像+名称，始终右上固定展示 */
.userbox { display: flex; align-items: center; gap: 8px; flex-shrink: 0; padding: 8px 4px 8px 12px; border-left: 1px solid var(--line); }
.avatar { width: 32px; height: 32px; border-radius: 50%; display: grid; place-items: center; font-size: 14px; font-weight: 700; color: #fff; background: linear-gradient(135deg, var(--brand-500), #0e7490); flex-shrink: 0; }
.account { border: 0; background: transparent; cursor: pointer; font-size: 14px; font-weight: 600; color: var(--ink-900); padding: 8px 4px; min-height: 40px; max-width: 160px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; border-radius: 8px; transition: background .2s, color .2s; }
.account:hover { color: var(--brand-600); background: var(--brand-100); }
.body { padding: 24px 16px 32px; max-width: 1100px; margin: 0 auto; }
</style>
