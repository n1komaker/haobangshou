<template>
  <!-- 管理员：用户 / 请帮忙 / 我来也 三张条件列表，点标识看对应用户信息 -->
  <div class="page-wrap">
    <div class="card">
      <h2>后台管理</h2>
      <el-tabs v-model="tab" @tab-change="onTab">
        <!-- 用户 -->
        <el-tab-pane label="用户管理" name="users">
          <div class="toolbar">
            <el-input v-model="uKw" placeholder="用户名/姓名/电话模糊" style="width: 240px" clearable @keyup.enter="loadUsers" />
            <el-button type="primary" @click="loadUsers">查询</el-button>
          </div>
          <el-table :data="users" @row-click="viewUser" style="width: 100%; margin-top: 12px">
            <el-table-column prop="username" label="用户名" min-width="140" />
            <el-table-column prop="realName" label="姓名" width="120" />
            <el-table-column label="类型" width="120">
              <template #default="{ row }"><span class="badge ok" v-if="row.userType === 'admin'">管理员</span><span class="badge mute" v-else>普通用户</span></template>
            </el-table-column>
            <el-table-column prop="phone" label="电话" width="140" />
            <el-table-column prop="registerTime" label="注册时间" min-width="170" />
          </el-table>
          <el-pagination v-model:current-page="uPage" :total="uTotal" :page-size="10" @change="loadUsers" layout="prev,pager,next" style="margin-top: 12px" />
        </el-tab-pane>

        <!-- 请帮忙需求 -->
        <el-tab-pane label="请帮忙需求" name="requests">
          <div class="toolbar">
            <el-select v-model="rStatus" clearable placeholder="状态" style="width: 130px" @change="loadReqs">
              <el-option label="已发布" :value="0" /><el-option label="已成功" :value="1" /><el-option label="已取消" :value="-1" />
            </el-select>
            <el-input v-model="rType" placeholder="类型模糊" style="width: 150px" clearable @keyup.enter="loadReqs" />
            <el-input v-model="rKw" placeholder="标题模糊" style="width: 200px" clearable @keyup.enter="loadReqs" />
            <el-button type="primary" @click="loadReqs">查询</el-button>
          </div>
          <el-table :data="reqs" style="width: 100%; margin-top: 12px">
            <el-table-column prop="id" label="需求标识" width="100" />
            <el-table-column prop="title" label="主题" min-width="200" />
            <el-table-column prop="helpType" label="类型" width="110" />
            <el-table-column label="状态" width="110">
              <template #default="{ row }"><span class="badge ok" v-if="row.status === 0">已发布</span><span class="badge warn" v-else-if="row.status === 1">已成功</span><span class="badge mute" v-else>已取消</span></template>
            </el-table-column>
            <el-table-column label="发布者" width="120">
              <template #default="{ row }"><a class="link" @click="viewUser(row.publisher)">{{ row.publisher?.username || '-' }}</a></template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="rPage" :total="rTotal" :page-size="10" @change="loadReqs" layout="prev,pager,next" style="margin-top: 12px" />
        </el-tab-pane>

        <!-- 我来也响应 -->
        <el-tab-pane label="我来也响应" name="responses">
          <div class="toolbar">
            <el-select v-model="sStatus" clearable placeholder="状态" style="width: 130px" @change="loadResps">
              <el-option label="待接受" :value="0" /><el-option label="已同意" :value="1" /><el-option label="已拒绝" :value="2" /><el-option label="已取消" :value="3" />
            </el-select>
            <el-input v-model="sKw" placeholder="响应描述模糊" style="width: 240px" clearable @keyup.enter="loadResps" />
            <el-button type="primary" @click="loadResps">查询</el-button>
          </div>
          <el-table :data="resps" style="width: 100%; margin-top: 12px">
            <el-table-column prop="id" label="响应标识" width="100" />
            <el-table-column prop="requestTitle" label="对应需求" min-width="180" />
            <el-table-column prop="description" label="响应描述" min-width="200" />
            <el-table-column label="状态" width="110">
              <template #default="{ row }"><span class="badge mute" v-if="row.status === 0">待接受</span><span class="badge ok" v-else-if="row.status === 1">已同意</span><span class="badge bad" v-else-if="row.status === 2">已拒绝</span><span class="badge mute" v-else>已取消</span></template>
            </el-table-column>
            <el-table-column label="响应者" width="120">
              <template #default="{ row }"><a class="link" @click="viewUser(row.responder)">{{ row.responder?.username || '-' }}</a></template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="sPage" :total="sTotal" :page-size="10" @change="loadResps" layout="prev,pager,next" style="margin-top: 12px" />
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="open" title="用户详细信息" width="480px">
      <div v-if="cur" class="kv">
        <dt>用户名</dt><dd class="key-info">{{ cur.username }}</dd>
        <dt>姓名</dt><dd>{{ cur.realName }}</dd>
        <dt>电话</dt><dd>{{ cur.phone }}</dd>
        <dt>类型</dt><dd>{{ cur.userType }}</dd>
        <dt>注册</dt><dd>{{ cur.registerTime }}</dd>
        <dt>简介</dt><dd>{{ cur.intro }}</dd>
      </div>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import api from '../api.js'
import { ElMessage } from 'element-plus'
const tab = ref('users')
const cur = ref(null); const open = ref(false)

// 用户
const users = ref([]); const uTotal = ref(0); const uPage = ref(1); const uKw = ref('')
const loadUsers = async () => {
  try { const { data } = await api.get('/admin/users', { params: { keyword: uKw.value || undefined, page: uPage.value, size: 10 } }); users.value = data.data; uTotal.value = data.total }
  catch (e) { ElMessage.error(e.message) }
}
// 需求
const reqs = ref([]); const rTotal = ref(0); const rPage = ref(1); const rStatus = ref(null); const rType = ref(''); const rKw = ref('')
const loadReqs = async () => {
  try { const { data } = await api.get('/admin/requests', { params: { status: rStatus.value ?? undefined, helpType: rType.value || undefined, keyword: rKw.value || undefined, page: rPage.value, size: 10 } }); reqs.value = data.data; rTotal.value = data.total }
  catch (e) { ElMessage.error(e.message) }
}
// 响应
const resps = ref([]); const sTotal = ref(0); const sPage = ref(1); const sStatus = ref(null); const sKw = ref('')
const loadResps = async () => {
  try { const { data } = await api.get('/admin/responses', { params: { status: sStatus.value ?? undefined, keyword: sKw.value || undefined, page: sPage.value, size: 10 } }); resps.value = data.data; sTotal.value = data.total }
  catch (e) { ElMessage.error(e.message) }
}
const onTab = (n) => { if (n === 'users') loadUsers(); else if (n === 'requests') loadReqs(); else loadResps() }
const viewUser = (u) => { if (u) { cur.value = u; open.value = true } }
onMounted(loadUsers)
</script>

<style scoped>
.toolbar { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
.link { color: var(--brand-600); cursor: pointer; }
.link:hover { text-decoration: underline; }
</style>
