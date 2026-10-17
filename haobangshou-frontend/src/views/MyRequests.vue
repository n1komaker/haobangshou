<template>
  <!-- 我的发布：默认列出本人全部需求；支持发布/修改(仅未响应)/删除/取消(软删)；点击行看响应 -->
  <div class="page-wrap">
    <div class="card head">
      <div><h2>我的发布</h2><p class="sub">点击行查看响应并接受/拒绝；有响应的需求不可改/取消/删</p></div>
      <el-button type="primary" @click="openForm()">+ 发布新需求</el-button>
    </div>

    <!-- 过期提醒：已过期望时间的已发布需求 -->
    <el-alert v-if="expiredCount" type="warning" show-icon :closable="false" class="exp-alert"
      :title="`有 ${expiredCount} 条需求已过期望时间，不再展示于大厅，也无法接受响应`" description="请续期（重新进入大厅）或取消；续期仅改期望时间，有响应也可操作" />

    <!-- 筛选栏：状态 + 标题关键字 -->
    <div class="card toolbar">
      <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width: 150px" @change="search">
        <el-option label="已发布" :value="0" /><el-option label="已成功" :value="1" /><el-option label="已取消" :value="-1" />
      </el-select>
      <el-input v-model="keyword" placeholder="搜索标题或类型" style="width: 240px" clearable @keyup.enter="search" />
      <el-button type="primary" @click="search">查询</el-button>
    </div>

    <div class="card">
      <el-table :data="rows" @row-click="showResponses" style="width: 100%">
        <el-table-column prop="title" label="主题" min-width="180" />
        <el-table-column prop="helpType" label="类型" width="110" />
        <el-table-column prop="regionName" label="地域" min-width="150" />
        <el-table-column prop="budget" label="预算" width="100" />
        <el-table-column label="期望时间" width="150">
          <template #default="{ row }">{{ row.expectedTime ? fmt(row.expectedTime) : '不限' }}</template>
        </el-table-column>
        <el-table-column prop="responseCount" label="响应" width="80" />
        <el-table-column label="状态" width="130">
          <template #default="{ row }">
            <span class="badge ok" v-if="row.status === 0 && !row.expired">● 已发布</span>
            <span class="badge bad" v-else-if="row.status === 0">● 已过期</span>
            <span class="badge warn" v-else-if="row.status === 1">● 已成功</span>
            <span class="badge mute" v-else>● 已取消</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="260">
          <template #default="{ row }">
            <el-button v-if="row.status === 0 && row.expired" size="small" link type="warning" @click.stop="openRenew(row)">续期</el-button>
            <el-tooltip :disabled="canModify(row)" :content="row.expired ? '已过期：请续期或取消' : '已有响应，不可修改'" placement="top">
              <span><el-button size="small" link type="primary" :disabled="!canModify(row)" @click.stop="openForm(row)">修改</el-button></span>
            </el-tooltip>
            <el-tooltip :disabled="canModify(row)" :content="row.expired ? '已过期：请续期或取消' : '已有响应，不可取消'" placement="top">
              <span><el-button size="small" link :disabled="!canModify(row)" @click.stop="cancelReq(row)">取消</el-button></span>
            </el-tooltip>
            <el-tooltip :disabled="canModify(row)" content="已有响应，不可删除" placement="top">
              <span><el-button size="small" link type="danger" :disabled="!canModify(row)" @click.stop="remove(row)">删除</el-button></span>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="page" :total="total" :page-size="10" @change="load" layout="prev,pager,next" style="margin-top: 16px" />
    </div>

    <!-- 发布 / 修改：同一表单，标题随模式变化 -->
    <el-dialog v-model="open" :title="editingId ? '修改需求' : '发布新需求'" width="640px" class="pub">
      <div class="sec"><h4>基本信息</h4>
        <div class="grid2">
          <label>所在地域
            <el-select v-model="f.regionId" placeholder="选择地域" filterable style="width: 100%">
              <el-option v-for="g in regions" :key="g.id" :label="labelOf(g)" :value="g.id" />
            </el-select>
          </label>
          <label>服务类型
            <el-select v-model="f.helpType" placeholder="选择或输入类型" filterable allow-create style="width: 100%">
              <el-option-group v-for="g in typeGroups" :key="g.label" :label="g.label">
                <el-option v-for="t in g.types" :key="t" :label="t" :value="t" />
              </el-option-group>
            </el-select>
          </label>
        </div>
        <label>需求标题<el-input v-model="f.title" placeholder="一句话说清需要什么帮助" maxlength="60" show-word-limit /></label>
        <label>需求描述<el-input v-model="f.description" type="textarea" :rows="4" placeholder="补充背景、要求、交付方式…" maxlength="1000" show-word-limit /></label>
      </div>
      <div class="sec"><h4>时间与预算</h4>
        <div class="grid2">
          <label>期望时间<el-date-picker v-model="f.expectedTime" type="datetime" placeholder="选择期望时间" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></label>
          <label>预算范围
            <el-select v-model="f.budget" placeholder="选择或输入预算" filterable allow-create style="width: 100%">
              <el-option label="50元以下" value="50元以下" /><el-option label="50-200元" value="50-200元" />
              <el-option label="200-500元" value="200-500元" /><el-option label="500元以上" value="500元以上" />
              <el-option label="面议" value="面议" />
            </el-select>
          </label>
        </div>
        <label>联系电话<el-input v-model="f.contactPhone" placeholder="11位手机号" maxlength="11" /></label>
      </div>
      <div class="sec"><h4>附件</h4>
        <p class="muted">图片 / 视频 / 文档（pdf、doc、zip等），单个≤50MB</p>
        <el-upload action="/api/files/upload" :headers="headers" v-model:file-list="fileList"
          :on-success="onUp" :on-remove="onRm" :on-error="onUpErr" multiple list-type="picture-card">
          <el-icon><Plus /></el-icon>
        </el-upload>
      </div>
      <template #footer>
        <el-button @click="open = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ editingId ? '保存' : '发布' }}</el-button>
      </template>
    </el-dialog>

    <!-- 续期：只改期望时间，有响应也可操作 -->
    <el-dialog v-model="renewOpen" title="续期需求" width="440px">
      <p class="muted">续期后需求重新进入大厅并可接受响应（须晚于当前时间）</p>
      <el-date-picker v-model="renewTime" type="datetime" placeholder="选择新的期望时间"
        value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
      <template #footer>
        <el-button @click="renewOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="doRenew">确认续期</el-button>
      </template>
    </el-dialog>

    <!-- 响应列表：富卡片（信誉/报价/留言/确认完成/评价），发布者管理用 -->
    <el-dialog v-model="respOpen" title="响应列表" width="680px">
      <div class="resp-list">
        <div v-for="rp in resps" :key="rp.id" class="resp-card">
          <div class="resp-head">
            <span class="avatar" @click="showProfile(rp)">{{ (rp.username || '?').slice(0, 1) }}</span>
            <div class="who">
              <span class="name link" @click="showProfile(rp)">{{ rp.username }}</span>
              <span class="score" v-if="rp.score != null">★ {{ rp.score }}</span>
              <span class="score none" v-else>暂无评分</span>
            </div>
            <span class="badge mute" v-if="rp.status === 0">待接受</span>
            <span class="badge ok" v-else-if="rp.status === 1">服务中</span>
            <span class="badge bad" v-else-if="rp.status === 2">已拒绝</span>
            <span class="badge mute" v-else-if="rp.status === 3">已取消</span>
            <span class="badge ok" v-else>已完成</span>
          </div>
          <p class="resp-desc">{{ rp.description }}</p>
          <div class="resp-meta">
            <span v-if="rp.price">报价：<b>{{ rp.price }}</b></span>
            <span v-if="rp.eta">可服务：{{ rp.eta }}</span>
          </div>
          <div class="resp-imgs" v-if="rp.images">
            <el-image v-for="(u, i) in String(rp.images).split(',').filter(Boolean)" :key="i" :src="u" fit="cover" class="thumb" />
          </div>
          <div class="resp-op">
            <span v-if="rp.overdue && rp.status === 0" class="badge bad">已超时：需求过期，无法接受</span>
            <span v-else-if="rp.overdue" class="badge bad">已超时：尽快确认完成</span>
            <template v-if="rp.status === 0 && !rp.overdue">
              <el-button size="small" type="success" @click="accept(rp)">接受</el-button>
              <el-button size="small" @click="reject(rp)">拒绝</el-button>
            </template>
            <template v-if="rp.status === 1">
              <span class="muted" v-if="rp.pubConfirm">已确认完成，待对方确认</span>
              <el-button v-else size="small" type="primary" @click="completeResp(rp)">确认完成</el-button>
            </template>
            <el-button size="small" link @click="toggleMsg(rp)">{{ rp._showMsg ? '收起留言' : '留言沟通' }}</el-button>
            <el-button v-if="rp.status === 1 || rp.status === 4" size="small" link type="warning" @click="openRate(rp)">评价</el-button>
            <el-button size="small" link @click="showProfile(rp)">查看资料</el-button>
          </div>
          <div v-if="rp._showMsg" class="msg-box">
            <div v-for="m in rp._msgs || []" :key="m.id" class="msg" :class="{ mine: m.mine }">
              <span class="msg-u">{{ m.username }}：</span>{{ m.content }}
            </div>
            <div class="msg-send">
              <el-input v-model="rp._draft" placeholder="输入留言…" maxlength="500" @keyup.enter="sendMsg(rp)" />
              <el-button size="small" type="primary" @click="sendMsg(rp)">发送</el-button>
            </div>
          </div>
        </div>
        <el-empty v-if="!resps.length" description="暂无响应" />
      </div>
    </el-dialog>

    <!-- 响应者资料 -->
    <el-dialog v-model="profileOpen" title="响应者资料" width="440px">
      <div v-if="profileUser" class="kv">
        <dt>账号名</dt><dd class="key-info">{{ profileUser.username }}</dd>
        <dt>姓名</dt><dd>{{ profileUser.realName || '—' }}</dd>
        <dt>注册时间</dt><dd>{{ profileUser.registerTime || '—' }}</dd>
        <dt>信誉分</dt><dd><span v-if="profileScore != null">★ {{ profileScore }}</span><span v-else>暂无评分</span></dd>
        <dt>个人简介</dt><dd>{{ profileUser.intro || '（暂未填写）' }}</dd>
      </div>
    </el-dialog>

    <!-- 评价弹窗 -->
    <el-dialog v-model="rateOpen" title="评价响应者" width="440px">
      <el-rate v-model="rateForm.score" :max="5" />
      <el-input v-model="rateForm.comment" type="textarea" :rows="3" placeholder="写下你的评价（选填）" maxlength="500" style="margin-top: 8px" />
      <template #footer>
        <el-button @click="rateOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRate">提交评价</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import api from '../api.js'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { HELP_TYPE_GROUPS as typeGroups } from '../dict.js'
const rows = ref([]); const total = ref(0); const page = ref(1)
const statusFilter = ref(''); const keyword = ref('')
const open = ref(false); const respOpen = ref(false); const resps = ref([]); const cur = ref(null)
const editingId = ref(null)
const saving = ref(false); const regions = ref([]); const fileList = ref([])
const rateOpen = ref(false); const rateForm = reactive({ id: null, score: 5, comment: '' })
const profileOpen = ref(false); const profileUser = ref(null); const profileScore = ref(null)
// 续期
const renewOpen = ref(false); const renewTime = ref(''); const renewId = ref(null)
// 过期条数（已发布且期望时间已过）：顶部提醒用
const expiredCount = computed(() => rows.value.filter(r => r.status === 0 && r.expired).length)
// 发布/修改表单
const f = reactive({ title: '', helpType: '', regionId: null, description: '', expectedTime: '', budget: '', contactPhone: '', images: '', video: '', attachments: '' })
const headers = computed(() => ({ Authorization: 'Bearer ' + localStorage.getItem('token') }))
const fmt = (t) => t ? String(t).replace('T', ' ').slice(0, 16) : ''
const labelOf = (g) => {
  const prov = g.province || '', city = g.city || '', name = g.name || ''
  if (prov === city) return prov || city
  const pre = `${prov}${city}`.trim()
  return (!name || name === city) ? pre : `${pre} ${name}`
}
// 仅“已发布且暂无响应”可改/取消/删
const canModify = (row) => row.status === 0 && (row.responseCount || 0) === 0

const load = async () => {
  const { data } = await api.get('/requests', { params: {
    mine: true, page: page.value, size: 10,
    mineStatus: statusFilter.value === '' ? undefined : statusFilter.value,
    keyword: keyword.value || undefined,
  } })
  rows.value = data.data; total.value = data.total
}
const search = () => { page.value = 1; load() }
const loadRegions = async () => {
  try {
    const { data } = await api.get('/regions')
    regions.value = (data.data || []).sort((a, b) => labelOf(a).localeCompare(labelOf(b), 'zh-CN'))
  } catch { /* 无地域则空下拉 */ }
}
const loadMe = async () => {
  try { const { data } = await api.get('/users/me'); if (data?.data?.phone) f.contactPhone = data.data.phone } catch { /* 忽略 */ }
}
// 打开表单：传 row 为修改，不传为新增
const openForm = (row) => {
  if (row) {
    editingId.value = row.id
    Object.assign(f, {
      title: row.title || '', helpType: row.helpType || '', regionId: row.regionId ?? null,
      description: row.description || '', expectedTime: row.expectedTime || '', budget: row.budget || '',
      contactPhone: row.contactPhone || '', images: row.images || '', video: row.video || '', attachments: row.attachments || '',
    })
    // 附件回填照片墙
    const urls = [...String(row.images || '').split(','), String(row.video || ''), ...String(row.attachments || '').split(',')].filter(Boolean)
    fileList.value = urls.map((u, i) => ({ name: u.split('/').pop() || ('f' + i), url: u }))
  } else {
    editingId.value = null
    Object.assign(f, { title: '', helpType: '', regionId: null, description: '', expectedTime: '', budget: '', contactPhone: f.contactPhone, images: '', video: '', attachments: '' })
    fileList.value = []
  }
  loadRegions(); open.value = true
}
// 上传成功按后缀归类；回写url供缩略图展示
const onUp = (res, file) => {
  const code = res?.code
  if (code !== undefined && code !== 200) { ElMessage.error(res?.msg || '上传失败'); return }
  const url = res?.data?.url || res?.url || file?.response?.data?.url || ''
  if (!url) { ElMessage.error('上传无返回地址'); return }
  file.url = url
  if (/\.(jpg|jpeg|png|gif)$/i.test(url)) f.images = [f.images, url].filter(Boolean).join(',')
  else if (/\.(mp4|mov)$/i.test(url)) f.video = url
  else f.attachments = [f.attachments, url].filter(Boolean).join(',')
}
const onUpErr = () => { ElMessage.error('上传失败，请检查登录与文件大小') }
const onRm = (file) => {
  const url = file?.response?.data?.url || file?.url || ''
  f.images = (f.images || '').split(',').filter(x => x && x !== url).join(',')
  if (f.video === url) f.video = ''
  f.attachments = (f.attachments || '').split(',').filter(x => x && x !== url).join(',')
}
const save = async () => {
  if (!f.title) return ElMessage.warning('请填写需求标题')
  if (!f.regionId) return ElMessage.warning('请选择所在地域')
  if (!f.helpType) return ElMessage.warning('请选择服务类型')
  if (!/^1\d{10}$/.test(f.contactPhone || '')) return ElMessage.error('联系电话须为11位数字')
  saving.value = true
  try {
    if (editingId.value) { await api.put('/requests/' + editingId.value, f); ElMessage.success('已保存') }
    else { await api.post('/requests', f); ElMessage.success('已发布') }
    open.value = false; load()
  } catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
// 续期：有响应也可只改期望时间
const openRenew = (row) => { renewId.value = row.id; renewTime.value = ''; renewOpen.value = true }
const doRenew = async () => {
  if (!renewTime.value) return ElMessage.warning('请选择新的期望时间')
  saving.value = true
  try { await api.post(`/requests/${renewId.value}/renew`, { expectedTime: renewTime.value }); renewOpen.value = false; ElMessage.success('已续期'); load() }
  catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
// 取消需求（软删）
const cancelReq = async (row) => {
  try { await ElMessageBox.confirm('确认取消该需求吗？取消后不再展示于大厅，记录仍保留。', '取消需求') } catch { return }
  try { await api.post(`/requests/${row.id}/cancel`); ElMessage.success('已取消'); load() } catch (e) { ElMessage.error(e.message) }
}
const remove = async (row) => {
  try { await ElMessageBox.confirm('确认删除吗？此操作不可恢复，有响应不可删。', '确认') } catch { return }
  try { await api.delete('/requests/' + row.id); ElMessage.success('已删除'); load() } catch (e) { ElMessage.error(e.message) }
}
const showResponses = async (row) => {
  cur.value = row
  const { data } = await api.get(`/requests/${row.id}/responses`)
  resps.value = data.data; respOpen.value = true
}
// 响应者资料
const showProfile = async (rp) => {
  try {
    const { data } = await api.get('/users/' + rp.userId)
    profileUser.value = data.data; profileScore.value = rp.score
    profileOpen.value = true
  } catch (e) { ElMessage.error(e.message) }
}
const accept = async (row) => {
  try { await ElMessageBox.confirm('确认接受该响应吗？将生成成功明细。', '响应确认') } catch { return }
  try { await api.post(`/requests/${cur.value.id}/accept?responseId=${row.id}`); ElMessage.success('已接受'); respOpen.value = false; load() }
  catch (e) { ElMessage.error(e.message) }
}
const reject = async (row) => {
  try { await ElMessageBox.confirm('确认拒绝该响应吗？', '确认') } catch { return }
  try { await api.post(`/requests/${cur.value.id}/reject?responseId=${row.id}`); ElMessage.success('已拒绝'); respOpen.value = false }
  catch (e) { ElMessage.error(e.message) }
}
const completeResp = async (rp) => {
  try { await api.post(`/responses/${rp.id}/complete`); ElMessage.success('已确认'); showResponses(cur.value) }
  catch (e) { ElMessage.error(e.message) }
}
const toggleMsg = async (rp) => {
  rp._showMsg = !rp._showMsg
  if (rp._showMsg && !rp._msgs) {
    try { const { data } = await api.get(`/responses/${rp.id}/messages`); rp._msgs = data.data } catch (e) { ElMessage.error(e.message) }
  }
}
const sendMsg = async (rp) => {
  if (!(rp._draft || '').trim()) return
  try { await api.post(`/responses/${rp.id}/messages`, { content: rp._draft }); rp._draft = ''; const { data } = await api.get(`/responses/${rp.id}/messages`); rp._msgs = data.data }
  catch (e) { ElMessage.error(e.message) }
}
const openRate = (rp) => { rateForm.id = rp.id; rateForm.score = 5; rateForm.comment = ''; rateOpen.value = true }
const submitRate = async () => {
  saving.value = true
  try { await api.post(`/responses/${rateForm.id}/ratings`, { score: rateForm.score, comment: rateForm.comment }); rateOpen.value = false; ElMessage.success('评价成功'); showResponses(cur.value) }
  catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
load(); loadRegions(); loadMe()
</script>

<style scoped>
.head { display: flex; align-items: center; justify-content: space-between; }
.exp-alert { margin-bottom: 16px; }
.toolbar { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.sec { padding: 8px 0 16px; border-bottom: 1px solid var(--line); margin-bottom: 8px; }
.sec:last-of-type { border-bottom: 0; }
.sec h4 { margin: 0 0 12px; font-size: 15px; font-weight: 700; }
.sec label { display: grid; gap: 6px; font-size: 13px; color: var(--ink-700); margin-bottom: 12px; }
.grid2 { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.muted { color: var(--ink-500); font-size: 13px; margin: 0 0 8px; }
/* 响应富卡片 */
.resp-list { display: grid; gap: 12px; max-height: 60vh; overflow: auto; }
.resp-card { border: 1px solid var(--line); border-radius: 12px; padding: 16px; display: grid; gap: 8px; }
.resp-head { display: flex; align-items: center; gap: 8px; }
.avatar { width: 32px; height: 32px; border-radius: 50%; display: grid; place-items: center; font-size: 14px; font-weight: 700; color: #fff; background: linear-gradient(135deg, var(--brand-500), #0e7490); cursor: pointer; }
.who { display: grid; }
.name { font-weight: 700; font-size: 14px; }
.link { cursor: pointer; }
.link:hover { color: var(--brand-600); text-decoration: underline; }
.score { font-size: 12px; color: #b45309; }
.score.none { color: var(--ink-400); }
.resp-head .badge { margin-left: auto; }
.resp-desc { margin: 0; font-size: 14px; line-height: 1.7; }
.resp-meta { display: flex; gap: 16px; font-size: 13px; color: var(--ink-500); }
.resp-imgs { display: flex; gap: 8px; flex-wrap: wrap; }
.thumb { width: 72px; height: 72px; border-radius: 8px; }
.resp-op { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.msg-box { border-top: 1px dashed var(--line); padding-top: 8px; display: grid; gap: 6px; }
.msg { font-size: 13px; background: #f7f8fa; border-radius: 8px; padding: 6px 10px; }
.msg.mine { background: var(--brand-100); }
.msg-u { font-weight: 600; color: var(--brand-600); }
.msg-send { display: flex; gap: 8px; }
</style>
