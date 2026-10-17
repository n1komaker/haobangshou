<template>
  <!-- 个人中心：京东式双卡片（基础信息 / 账号安全），8px栅格，单字段单弹窗 -->
  <div class="page-wrap profile">
    <div class="page-head">
      <h2>个人中心</h2>
    </div>
    <!-- 数据概览：已发布 / 已完成响应 -->
    <div class="stats">
      <div class="stat">
        <div class="ico pub">📋</div>
        <div class="meta"><span class="num">{{ stats.published }}</span><span class="lbl">已发布需求</span></div>
      </div>
      <div class="stat">
        <div class="ico done">✅</div>
        <div class="meta"><span class="num">{{ stats.completed }}</span><span class="lbl">已完成响应</span></div>
      </div>
      <div class="stat score-card">
        <div class="ico star">⭐</div>
        <div class="meta">
          <span class="num">{{ stats.avgScore == null ? '—' : stats.avgScore }}</span>
          <span class="lbl">信誉分{{ stats.ratingCount ? `（${stats.ratingCount}条评价）` : '' }}</span>
        </div>
      </div>
    </div>
    <!-- 卡片一：基础信息 -->
    <section class="card">
      <h3>基础信息</h3>
      <div class="rows">
        <div class="row"><span class="k">用户名</span><span class="v strong">{{ u.username }}</span><span class="op" /></div>
        <div class="row">
          <span class="k">账号类型</span>
          <span class="v"><span class="badge ok" v-if="u.userType === 'admin'">管理员</span><span class="badge mute" v-else>普通用户</span></span>
          <span class="op" />
        </div>
        <div class="row"><span class="k">注册时间</span><span class="v">{{ u.registerTime }}</span><span class="op" /></div>
        <div class="row"><span class="k">手机号</span><span class="v">{{ u.phone || '—' }}</span><span class="op"><el-button link type="primary" @click="openPhone">编辑</el-button></span></div>
        <div class="row last"><span class="k">个人简介</span><span class="v clamp">{{ u.intro || '—' }}</span><span class="op"><el-button link type="primary" @click="openIntro">编辑</el-button></span></div>
      </div>
    </section>
    <!-- 卡片二：账号安全 -->
    <section class="card">
      <h3>账号安全</h3>
      <div class="rows">
        <div class="row last"><span class="k">登录密码</span><span class="v">••••••</span><span class="op"><el-button link type="primary" @click="openPwd">修改密码</el-button></span></div>
      </div>
    </section>
    <!-- 卡片三：我的响应（我来也） -->
    <section class="card">
      <div class="sec-head">
        <h3>我的响应</h3>
        <el-radio-group v-model="respTab" size="small" @change="() => { respPage = 1; loadResp() }">
          <el-radio-button :value="0">待接受</el-radio-button>
          <el-radio-button :value="1">服务中</el-radio-button>
          <el-radio-button :value="4">已完成</el-radio-button>
          <el-radio-button :value="3">已取消</el-radio-button>
        </el-radio-group>
      </div>
      <el-table :data="resps" style="width: 100%">
        <el-table-column prop="requestTitle" label="需求" min-width="200">
          <template #default="{ row }"><a class="link" @click="$router.push('/request/' + row.requestId)">{{ row.requestTitle }}</a></template>
        </el-table-column>
        <el-table-column prop="requestType" label="类型" width="110" />
        <el-table-column prop="description" label="我的描述" min-width="180" class="clamp1" />
        <el-table-column label="提醒" width="150">
          <template #default="{ row }">
            <span v-if="row.overdue && row.status === 0" class="badge bad">已超时：需求过期</span>
            <span v-else-if="row.overdue" class="badge bad">已超时：尽快完成</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <template v-if="row.status === 0">
              <el-button link type="primary" @click="editResp(row)">改</el-button>
              <el-button link type="danger" @click="cancelResp(row)">取消</el-button>
            </template>
            <template v-else-if="row.status === 1">
              <span v-if="row.respConfirm" class="muted">待对方确认</span>
              <el-button v-else link type="primary" @click="completeResp(row)">确认完成</el-button>
            </template>
            <el-button v-if="row.status === 1 || row.status === 4" link type="warning" @click="openRate(row)">评价</el-button>
            <span v-if="row.status === 3 || row.status === 2" class="muted">{{ row.status === 3 ? '已取消' : '已拒绝' }}</span>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="respPage" :total="respTotal" :page-size="5" @change="loadResp" layout="prev,pager,next" style="margin-top: 12px" />
    </section>
    <!-- 弹窗：修改我的响应 -->
    <el-dialog v-model="editOpen" title="修改我的响应" width="520px">
      <label class="f">响应描述<el-input v-model="editForm.description" type="textarea" :rows="4" maxlength="500" show-word-limit /></label>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveResp">保存</el-button>
      </template>
    </el-dialog>
    <!-- 弹窗：评价发布者 -->
    <el-dialog v-model="rateOpen" title="评价发布者" width="440px">
      <el-rate v-model="rateForm.score" :max="5" />
      <el-input v-model="rateForm.comment" type="textarea" :rows="3" placeholder="写下你的评价（选填）" maxlength="500" style="margin-top: 8px" />
      <template #footer>
        <el-button @click="rateOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRate">提交评价</el-button>
      </template>
    </el-dialog>

    <!-- 弹窗1：手机号编辑（专属独立） -->
    <el-dialog v-model="phoneOpen" title="编辑手机号" width="440px">
      <el-input v-model="phoneDraft" placeholder="请输入手机号" maxlength="11" size="large" clearable />
      <template #footer>
        <el-button @click="phoneOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePhone">确定</el-button>
      </template>
    </el-dialog>
    <!-- 弹窗2：简介编辑（专属独立） -->
    <el-dialog v-model="introOpen" title="编辑简介" width="440px">
      <el-input v-model="introDraft" type="textarea" :rows="4" placeholder="介绍一下自己" maxlength="200" show-word-limit />
      <template #footer>
        <el-button @click="introOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveIntro">确定</el-button>
      </template>
    </el-dialog>
    <!-- 弹窗3：修改密码（原密码+新密码+确认，物理隔离） -->
    <el-dialog v-model="pwdOpen" title="修改密码" width="440px">
      <label class="f">原密码<el-input v-model="pwdF.old" type="password" size="large" show-password placeholder="请输入原密码" /></label>
      <label class="f">新密码<el-input v-model="pwdF.nw" type="password" size="large" show-password placeholder="≥6位·含2数字·大小写字母" /></label>
      <label class="f">确认密码<el-input v-model="pwdF.cf" type="password" size="large" show-password placeholder="请再次输入新密码" @keyup.enter="savePwd" /></label>
      <template #footer>
        <el-button @click="pwdOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePwd">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import api from '../api.js'
import { ElMessage, ElMessageBox } from 'element-plus'

const u = ref({})
const stats = ref({ published: 0, completed: 0 })
const saving = ref(false)
// 三个弹窗各自独立状态与草稿，互不串扰
const phoneOpen = ref(false); const phoneDraft = ref('')
const introOpen = ref(false); const introDraft = ref('')
const pwdOpen = ref(false); const pwdF = reactive({ old: '', nw: '', cf: '' })
// 我的响应
const respTab = ref(0); const resps = ref([]); const respTotal = ref(0); const respPage = ref(1)
const editOpen = ref(false); const editForm = reactive({ id: null, description: '' })

const load = async () => {
  const { data } = await api.get('/users/me'); u.value = data.data
  const s = await api.get('/users/me/stats'); stats.value = s.data.data
}
// 我的响应列表：按状态筛选（0待接受/1已接受）
const loadResp = async () => {
  const { data } = await api.get('/responses', { params: { status: respTab.value, page: respPage.value, size: 5 } })
  resps.value = data.data; respTotal.value = data.total
}
const editResp = (row) => { editForm.id = row.id; editForm.description = row.description; editOpen.value = true }
const saveResp = async () => {
  saving.value = true
  try { await api.put('/responses/' + editForm.id, { description: editForm.description }); editOpen.value = false; loadResp(); ElMessage.success('已保存') }
  catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
const delResp = async (row) => {
  await ElMessageBox.confirm('确认删除这条响应吗？', '确认')
  try { await api.delete('/responses/' + row.id); loadResp(); ElMessage.success('已删除') } catch (e) { ElMessage.error(e.message) }
}
// 取消响应（状态保留，可重新响应）
const cancelResp = async (row) => {
  try { await ElMessageBox.confirm('确认取消这条响应吗？取消后可重新响应。', '确认') } catch { return }
  try { await api.post(`/responses/${row.id}/cancel`); loadResp(); ElMessage.success('已取消') } catch (e) { ElMessage.error(e.message) }
}
// 确认完成（响应者视角）
const completeResp = async (row) => {
  try { await api.post(`/responses/${row.id}/complete`); loadResp(); ElMessage.success('已确认') } catch (e) { ElMessage.error(e.message) }
}
// 评价发布者
const rateOpen = ref(false); const rateForm = reactive({ id: null, score: 5, comment: '' })
const openRate = (row) => { rateForm.id = row.id; rateForm.score = 5; rateForm.comment = ''; rateOpen.value = true }
const submitRate = async () => {
  saving.value = true
  try { await api.post(`/responses/${rateForm.id}/ratings`, { score: rateForm.score, comment: rateForm.comment }); rateOpen.value = false; ElMessage.success('评价成功') }
  catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}

const openPhone = () => { phoneDraft.value = u.value.phone || ''; phoneOpen.value = true }
const openIntro = () => { introDraft.value = u.value.intro || ''; introOpen.value = true }
const openPwd = () => { pwdF.old = ''; pwdF.nw = ''; pwdF.cf = ''; pwdOpen.value = true }

const savePhone = async () => {
  if (!/^1\d{10}$/.test(phoneDraft.value)) return ElMessage.error('手机号须为11位数字')
  saving.value = true
  try { await api.put('/users/me', { phone: phoneDraft.value }); phoneOpen.value = false; load(); ElMessage.success('已保存') }
  catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
const saveIntro = async () => {
  saving.value = true
  try { await api.put('/users/me', { intro: introDraft.value }); introOpen.value = false; load(); ElMessage.success('已保存') }
  catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
const savePwd = async () => {
  if (!pwdF.old || !pwdF.nw || !pwdF.cf) return ElMessage.warning('请完整填写')
  if (pwdF.nw !== pwdF.cf) return ElMessage.error('两次输入不一致')
  saving.value = true
  try { await api.post('/users/me/password', { oldPassword: pwdF.old, newPassword: pwdF.nw }); pwdOpen.value = false; ElMessage.success('已保存') }
  catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
load()
loadResp()
</script>

<style scoped>
/* 京东式分组：双卡片 + 留白分隔，8px栅格对齐 */
.profile { display: grid; gap: 16px; }
.page-head h2 { font-size: 22px; margin: 0; }
.card h3 { font-size: 17px; margin: 0 0 8px; }
.sec-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.sec-head h3 { margin: 0; }
.link { color: var(--brand-600); cursor: pointer; text-decoration: none; }
.link:hover { text-decoration: underline; }
.clamp1 { display: -webkit-box; -webkit-line-clamp: 1; -webkit-box-orient: vertical; overflow: hidden; }
.muted { color: var(--ink-400); font-size: 13px; }
/* 数据概览卡：左图标右数字 */
.stats { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 16px; }
.stat { display: flex; align-items: center; gap: 16px; background: #fff; border: 1px solid rgba(0,0,0,0.04); border-radius: 16px; padding: 20px; box-shadow: 0 1px 2px rgba(0,0,0,0.04); }
.ico { width: 48px; height: 48px; border-radius: 14px; display: grid; place-items: center; font-size: 22px; background: var(--brand-100); }
.ico.done { background: var(--ok-bg); }
.ico.star { background: #fef3c7; }
.meta { display: grid; gap: 2px; }
.num { font-size: 28px; font-weight: 800; line-height: 1.2; letter-spacing: -0.5px; }
.lbl { font-size: 13px; color: var(--ink-500); }
.rows { display: grid; }
.row { display: grid; grid-template-columns: 88px 1fr 72px; align-items: center; gap: 8px; padding: 16px 0; border-bottom: 1px solid var(--line); }
.row.last { border-bottom: 0; }
.k { color: var(--ink-500); font-size: 13px; text-align: left; }
.v { font-size: 14px; text-align: left; }
.v.strong { font-size: 17px; font-weight: 700; }
.clamp { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.op { text-align: right; }
.op .el-button { min-height: 40px; }
.f { display: grid; gap: 6px; font-size: 13px; color: var(--ink-700); margin-bottom: 12px; }
</style>
