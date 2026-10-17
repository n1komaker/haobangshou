<template>
  <!-- 独立登录页：无系统导航，全屏高级简约；登录/注册双独立表单 + 滑动切换 -->
  <div class="page">
    <div class="orb a" /><div class="orb b" />
    <div class="card">
      <!-- 左侧品牌 -->
      <div class="brand">
        <div class="logo">帮</div>
        <h1>好帮手</h1>
        <p class="slogan">发布需求 · 响应帮助<br />让每一次求助都有回响</p>
        <ul class="points"><li><i />请帮忙一键发布</li><li><i />我来也快速响应</li><li><i />月度统计一目了然</li></ul>
      </div>
      <!-- 右侧：分段切换 + 双面板滑动 -->
      <div class="zone">
        <div class="segment">
          <button :class="{ on: mode === 'login' }" @click="mode = 'login'">登录</button>
          <button :class="{ on: mode === 'register' }" @click="mode = 'register'">注册</button>
          <span class="thumb" :class="mode" />
        </div>
        <div class="viewport">
          <div class="slider" :class="mode">
            <!-- 登录独立表单 -->
            <section class="panel" key="login">
              <h2>欢迎回来</h2>
              <p class="sub">登录后进入业务系统</p>
              <label>用户名<el-input v-model="loginF.username" size="large" placeholder="请输入用户名" /></label>
              <label>密码<el-input v-model="loginF.password" type="password" size="large" placeholder="请输入密码" show-password @keyup.enter="doLogin" /></label>
              <el-button type="primary" size="large" class="submit" :loading="loading" @click="doLogin">登 录</el-button>
              <p class="tip">还没有账号？<a @click="mode = 'register'">去注册</a></p>
            </section>
            <!-- 注册独立表单 -->
            <section class="panel" key="register">
              <h2>创建账号</h2>
              <p class="sub">密码≥6位 · 含2个数字 · 含大小写字母</p>
              <label>用户名<el-input v-model="regF.username" size="large" placeholder="设置登录名" /></label>
              <div class="row">
                <label>姓名<el-input v-model="regF.realName" size="large" placeholder="真实姓名" /></label>
                <label>手机<el-input v-model="regF.phone" size="large" placeholder="11位手机号" maxlength="11" /></label>
              </div>
              <label>密码<el-input v-model="regF.password" type="password" size="large" placeholder="设置密码" show-password /></label>
              <label>简介<el-input v-model="regF.intro" size="large" placeholder="一句话介绍（选填）" /></label>
              <el-button size="large" class="submit dark" :loading="loading" @click="doRegister">注 册</el-button>
              <p class="tip">已有账号？<a @click="mode = 'login'">去登录</a></p>
            </section>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import api from '../api.js'
import { ElMessage } from 'element-plus'

const router = useRouter()
// 登录/注册分离：各自独立表单对象 + 独立面板
const mode = ref('login')
const loading = ref(false)
const loginF = reactive({ username: '', password: '' })
const regF = reactive({ username: '', password: '', realName: '', phone: '', intro: '' })

// 与后端 PasswordUtil 同构：≥6位、≥2数字、字母须大小写混合（“不能都为大写或小写”）
const pwdOk = (p) => p.length >= 6 && (p.match(/\d/g) || []).length >= 2 && /[a-z]/.test(p) && /[A-Z]/.test(p)
const phoneOk = (p) => !p || /^1\d{10}$/.test(p)

const doLogin = async () => {
  if (!loginF.username || !loginF.password) return ElMessage.warning('请输入用户名和密码')
  loading.value = true
  try {
    const { data } = await api.post('/auth/login', loginF)
    localStorage.setItem('token', data.data.token)
    localStorage.setItem('userType', data.data.user?.userType || '') // 导航显隐用
    localStorage.setItem('username', data.data.user?.username || loginF.username || '') // 右侧账号名用
    ElMessage.success('登录成功')
    router.push('/') // 进业务系统后 App.vue 才展示导航
  } catch (e) { ElMessage.error(e.message) } finally { loading.value = false }
}

const doRegister = async () => {
  if (!regF.username) return ElMessage.warning('请设置用户名')
  if (!pwdOk(regF.password)) return ElMessage.error('密码须≥6位、含2个数字、含大小写字母')
  if (!phoneOk(regF.phone)) return ElMessage.error('手机号须为11位数字')
  loading.value = true
  try {
    await api.post('/auth/register', regF)
    ElMessage.success('注册成功，请登录')
    Object.assign(regF, { username: '', password: '', realName: '', phone: '', intro: '' })
    mode.value = 'login'
  } catch (e) { ElMessage.error(e.message) } finally { loading.value = false }
}
</script>

<style scoped>
.page { min-height: 100vh; display: grid; place-items: center; background: linear-gradient(135deg, #f4f5f7, #eef2ff); position: relative; overflow: hidden; }
.orb { position: absolute; border-radius: 50%; filter: blur(90px); opacity: .55; }
.a { width: 480px; height: 480px; background: #dbeafe; top: -140px; right: -120px; }
.b { width: 420px; height: 420px; background: #e9e7ff; bottom: -140px; left: -120px; }
.card { position: relative; display: grid; grid-template-columns: 340px 440px; background: #fff; border-radius: 20px; box-shadow: 0 24px 64px rgba(17,24,39,.14); overflow: hidden; }
.brand { background: linear-gradient(160deg, #111827, #1f2937 60%, #312e81); color: #fff; padding: 44px 36px; }
.logo { width: 52px; height: 52px; border-radius: 14px; display: grid; place-items: center; font-size: 28px; font-weight: 700; background: linear-gradient(135deg, #818cf8, #22d3ee); }
.brand h1 { margin: 18px 0 8px; font-size: 30px; letter-spacing: 2px; }
.slogan { color: #c7d2fe; line-height: 1.8; font-size: 14px; }
.points { margin: 28px 0 0; padding: 0; list-style: none; display: grid; gap: 12px; font-size: 13px; color: #e5e7eb; }
.points i { display: inline-block; width: 6px; height: 6px; border-radius: 50%; background: #22d3ee; margin-right: 8px; }
.zone { padding: 30px 38px 34px; }
.segment { position: relative; display: grid; grid-template-columns: 1fr 1fr; background: #f3f4f6; border-radius: 999px; padding: 4px; margin-bottom: 6px; }
.segment button { position: relative; z-index: 1; border: 0; background: transparent; padding: 10px; font-size: 15px; cursor: pointer; color: #6b7280; transition: color .3s; }
.segment button.on { color: #111827; font-weight: 600; }
.thumb { position: absolute; top: 4px; bottom: 4px; left: 4px; width: calc(50% - 4px); border-radius: 999px; background: #fff; box-shadow: 0 2px 8px rgba(0,0,0,.1); transition: transform .38s cubic-bezier(.6,0,.2,1.2); }
.thumb.register { transform: translateX(100%); }
/* 页面内切换动效：视口裁剪 + 双倍宽滑轨 */
.viewport { overflow: hidden; }
.slider { display: grid; grid-template-columns: 360px 360px; gap: 40px; width: max-content; transition: transform .45s cubic-bezier(.65,0,.35,1); }
.slider.login { transform: translateX(0); }
.slider.register { transform: translateX(-400px); }
.panel h2 { margin: 8px 0 4px; font-size: 22px; }
.sub { color: #9ca3af; font-size: 13px; margin: 0 0 14px; }
.panel label { display: grid; gap: 6px; font-size: 13px; color: #4b5563; margin-bottom: 12px; }
.row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.submit { width: 100%; margin-top: 6px; border-radius: 10px; }
.dark { background: #111827; border-color: #111827; color: #fff; }
.tip { text-align: center; color: #9ca3af; font-size: 13px; }
.tip a { color: #4f46e5; cursor: pointer; }
@media (max-width: 820px) { .card { grid-template-columns: 1fr; } .brand { display: none; } }
</style>
