import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import './tokens.css'
import { createPinia } from 'pinia'
import router from './router/index.js'
import App from './App.vue'
import axios from 'axios'

// axios全局：自动携带token，401跳登录
axios.interceptors.request.use(c => {
  const t = localStorage.getItem('token')
  if (t) c.headers.Authorization = 'Bearer ' + t
  return c
})
axios.interceptors.response.use(r => r, e => {
  if (e.response?.status === 401) location.hash = '#/login'
  return Promise.reject(e)
})

createApp(App).use(ElementPlus).use(createPinia()).use(router).mount('#app')
