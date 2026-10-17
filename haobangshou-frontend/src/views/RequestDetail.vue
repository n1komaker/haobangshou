<template>
  <!-- 需求详情：完整展示 + “我来也”接取（含描述/图片/视频），已响应则回显状态 -->
  <div class="page-wrap detail" v-if="r">
    <el-button link class="back" @click="$router.back()">← 返回大厅</el-button>
    <!-- 过期横幅 -->
    <el-alert v-if="expired" type="warning" show-icon :closable="false" class="exp-alert">
      该需求已过期望时间（{{ fmt(r.expectedTime) }}），不再接受新的接取与响应处理
    </el-alert>
    <div class="card">
      <div class="head">
        <span class="type">{{ r.helpType || '其他' }}</span>
        <span class="time">{{ fmt(r.createTime) }} 发布</span>
      </div>
      <h1 class="title">{{ r.title }}</h1>
      <p class="desc">{{ r.description || '暂无补充说明' }}</p>
      <div class="facts">
        <div class="fact"><label>所在地域</label><span>{{ regionName || '—' }}</span></div>
        <div class="fact"><label>期望时间</label><span>{{ r.expectedTime ? fmt(r.expectedTime) : '不限' }}</span></div>
        <div class="fact"><label>预算范围</label><span>{{ r.budget || '面议' }}</span></div>
        <div class="fact"><label>联系电话</label><span>{{ r.contactPhone || '—' }}</span></div>
        <div class="fact"><label>发布者</label><span>{{ publisher?.username || '—' }}</span></div>
      </div>
      <!-- 接取区：未响应显示按钮；已响应显示状态与管理入口 -->
      <div class="action">
        <template v-if="myResp">
          <span class="badge" :class="respBadge">我的响应：{{ respText }}</span>
          <template v-if="myResp.status === 0">
            <el-button @click="openResp(true)">修改响应</el-button>
            <el-button link type="danger" @click="cancelMine">取消响应</el-button>
          </template>
          <template v-if="myResp.status === 1">
            <span class="muted" v-if="myResp.respConfirm">已确认完成，待对方确认</span>
            <el-button v-else type="primary" @click="completeMine">确认完成</el-button>
          </template>
          <el-button v-if="myResp.status === 1 || myResp.status === 4" link type="warning" @click="rateOpen = true; rateForm.score = 5; rateForm.comment = ''">评价发布者</el-button>
          <el-button link @click="msgOpen = !msgOpen; msgOpen && loadMsgs()">{{ msgOpen ? '收起留言' : '留言沟通' }}</el-button>
        </template>
        <template v-else-if="r.status === 0">
          <el-button v-if="!expired" type="primary" size="large" class="go" @click="openResp(false)">我来也 · 接取此需求</el-button>
          <span v-else class="muted">已过期望时间，无法接取（发布者可修改期望时间后重新开放）</span>
        </template>
        <span v-else class="muted">该需求已结束，无法接取</span>
      </div>
      <!-- 留言 thread -->
      <div v-if="myResp && msgOpen" class="msg-box">
        <div v-for="m in msgs" :key="m.id" class="msg" :class="{ mine: m.mine }">
          <span class="msg-u">{{ m.username }}：</span>{{ m.content }}
        </div>
        <div class="msg-send">
          <el-input v-model="msgDraft" placeholder="输入留言…" maxlength="500" @keyup.enter="sendMsg" />
          <el-button size="small" type="primary" @click="sendMsg">发送</el-button>
        </div>
      </div>
      <!-- 评价区 -->
      <div v-if="ratings.length" class="rate-box">
        <h4>双方评价</h4>
        <div v-for="(t, i) in ratings" :key="i" class="rate">
          <span class="rate-u">{{ t.direction === 0 ? '发布者' : '响应者' }} {{ t.rater }}：</span>
          <el-rate :model-value="t.score" disabled size="small" />
          <span class="muted">{{ t.comment }}</span>
        </div>
      </div>
    </div>

    <!-- 图片资源 -->
    <div class="card" v-if="imgs.length">
      <h3 class="sec-t">图片</h3>
      <div class="img-grid">
        <el-image v-for="(u, i) in imgs" :key="i" :src="u" :preview-src-list="imgs" fit="cover" class="pic" />
      </div>
    </div>
    <!-- 视频资源 -->
    <div class="card" v-if="vdo">
      <h3 class="sec-t">视频</h3>
      <video :src="vdo" controls style="width: 100%; border-radius: 12px" />
    </div>
    <!-- 文件附件 -->
    <div class="card" v-if="files.length">
      <h3 class="sec-t">附件</h3>
      <a v-for="(u, i) in files" :key="i" class="file" :href="u" target="_blank">{{ u.split('/').pop() }}</a>
    </div>

    <!-- 我来也 响应表单 -->
    <el-dialog v-model="respOpen" :title="editing ? '修改我的响应' : '提交我来也响应'" width="560px">
      <label class="f">响应描述<el-input v-model="form.description" type="textarea" :rows="4" placeholder="说明你能提供的帮助、时间与方式…" maxlength="500" show-word-limit /></label>
      <div class="grid2">
        <label class="f">我的报价<el-input v-model="form.price" placeholder="如 200元 / 面议" maxlength="50" /></label>
        <label class="f">可服务时间<el-input v-model="form.eta" placeholder="如 周末全天可约" maxlength="100" /></label>
      </div>
      <label class="f">图片介绍
        <el-upload action="/api/files/upload" :headers="headers" v-model:file-list="imgList" :on-success="onImg" :on-remove="onImgRm" list-type="picture-card" :limit="6">
          <el-icon><Plus /></el-icon>
        </el-upload>
      </label>
      <label class="f">视频介绍
        <el-upload action="/api/files/upload" :headers="headers" :show-file-list="false" :on-success="onVideo">
          <el-button>上传视频（mp4/mov）</el-button>
        </el-upload>
        <span v-if="form.video" class="muted">已上传：{{ form.video }}</span>
      </label>
      <template #footer>
        <el-button @click="respOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitResp">提交</el-button>
      </template>
    </el-dialog>
    <!-- 评价发布者 -->
    <el-dialog v-model="rateOpen" title="评价发布者" width="440px">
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
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import api from '../api.js'
const route = useRoute()
const r = ref(null); const regionName = ref(''); const publisher = ref(null); const myResp = ref(null); const expired = ref(false)
const respOpen = ref(false); const editing = ref(false); const saving = ref(false)
const form = ref({ description: '', images: '', video: '', price: '', eta: '' })
const imgList = ref([])
const msgOpen = ref(false); const msgs = ref([]); const msgDraft = ref('')
const rateOpen = ref(false); const rateForm = ref({ score: 5, comment: '' }); const ratings = ref([])
const headers = computed(() => ({ Authorization: 'Bearer ' + localStorage.getItem('token') }))

const fmt = (t) => t ? String(t).replace('T', ' ').slice(0, 16) : ''
const imgs = computed(() => (r.value?.images || '').split(',').filter(Boolean))
const vdo = computed(() => r.value?.video || '')
const files = computed(() => (r.value?.attachments || '').split(',').filter(Boolean))
const respText = computed(() => ['待接受', '服务中', '已拒绝', '已取消', '已完成'][myResp.value?.status] || '')
const respBadge = computed(() => (myResp.value?.status === 1 || myResp.value?.status === 4) ? 'ok' : myResp.value?.status === 0 ? 'warn' : 'mute')

const load = async () => {
  const { data } = await api.get('/requests/' + route.params.id)
  r.value = data.data.request; regionName.value = data.data.regionName
  publisher.value = data.data.publisher; myResp.value = data.data.myResponse; expired.value = !!data.data.expired
  if (myResp.value) loadRatings()
}
// 评价列表（双方可见）
const loadRatings = async () => {
  try { const { data } = await api.get(`/responses/${myResp.value.id}/ratings`); ratings.value = data.data } catch { /* 忽略 */ }
}
// 取消我的响应
const cancelMine = async () => {
  try { await ElMessageBox.confirm('确认取消这条响应吗？取消后可重新响应。', '确认') } catch { return }
  try { await api.post(`/responses/${myResp.value.id}/cancel`); ElMessage.success('已取消'); load() } catch (e) { ElMessage.error(e.message) }
}
// 确认完成（响应者视角）
const completeMine = async () => {
  try { await api.post(`/responses/${myResp.value.id}/complete`); ElMessage.success('已确认'); load() } catch (e) { ElMessage.error(e.message) }
}
// 留言
const loadMsgs = async () => {
  try { const { data } = await api.get(`/responses/${myResp.value.id}/messages`); msgs.value = data.data } catch (e) { ElMessage.error(e.message) }
}
const sendMsg = async () => {
  if (!msgDraft.value.trim()) return
  try { await api.post(`/responses/${myResp.value.id}/messages`, { content: msgDraft.value }); msgDraft.value = ''; loadMsgs() } catch (e) { ElMessage.error(e.message) }
}
// 评价发布者
const submitRate = async () => {
  saving.value = true
  try { await api.post(`/responses/${myResp.value.id}/ratings`, { score: rateForm.value.score, comment: rateForm.value.comment }); rateOpen.value = false; ElMessage.success('评价成功'); loadRatings() }
  catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
const openResp = (edit) => {
  editing.value = edit
  if (edit && myResp.value) {
    form.value = { description: myResp.value.description, images: myResp.value.images, video: myResp.value.video, price: myResp.value.price, eta: myResp.value.eta }
    imgList.value = (myResp.value.images || '').split(',').filter(Boolean).map((u, i) => ({ name: 'img' + i, url: u }))
  } else {
    form.value = { description: '', images: '', video: '', price: '', eta: '' }; imgList.value = []
  }
  respOpen.value = true
}
// 上传成功回写url并归类
const onImg = (res, file) => {
  const url = res?.data?.url || ''
  if (!url) return ElMessage.error(res?.msg || '上传失败')
  file.url = url
  form.value.images = [form.value.images, url].filter(Boolean).join(',')
}
const onImgRm = (file) => {
  const url = file?.response?.data?.url || file?.url || ''
  form.value.images = (form.value.images || '').split(',').filter(x => x && x !== url).join(',')
}
const onVideo = (res) => {
  const url = res?.data?.url || ''
  if (!url) return ElMessage.error(res?.msg || '上传失败')
  form.value.video = url
}
const submitResp = async () => {
  if (!form.value.description) return ElMessage.warning('请填写响应描述')
  saving.value = true
  try {
    if (editing.value) await api.put('/responses/' + myResp.value.id, form.value)
    else await api.post('/responses', { requestId: r.value.id, ...form.value })
    ElMessage.success('提交成功'); respOpen.value = false; load()
  } catch (e) { ElMessage.error(e.message) } finally { saving.value = false }
}
onMounted(load)
</script>
<style scoped>
.detail { gap: 16px; }
.back { align-self: flex-start; color: var(--ink-500); }
.exp-alert { border-radius: 12px; }
.head { display: flex; align-items: center; justify-content: space-between; }
.type { font-size: 12px; color: var(--brand-600); background: var(--brand-100); padding: 3px 10px; border-radius: 999px; font-weight: 600; }
.time { font-size: 13px; color: var(--ink-400); }
.title { font-size: 26px; font-weight: 700; margin: 16px 0 8px; letter-spacing: -0.5px; }
.desc { color: var(--ink-700); line-height: 1.9; margin: 0 0 24px; white-space: pre-wrap; }
.facts { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 16px; border-top: 1px solid var(--line); padding-top: 16px; }
.fact { display: grid; gap: 4px; }
.fact label { font-size: 12px; color: var(--ink-400); }
.fact span { font-size: 15px; font-weight: 600; }
.action { margin-top: 24px; padding-top: 16px; border-top: 1px solid var(--line); display: flex; align-items: center; gap: 16px; }
.go { border-radius: 12px; }
.sec-t { font-size: 15px; margin: 0 0 16px; }
.img-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(160px, 1fr)); gap: 12px; }
.pic { width: 100%; aspect-ratio: 1; border-radius: 12px; }
.file { display: block; padding: 12px; background: #f7f8fa; border-radius: 10px; margin-bottom: 8px; color: var(--brand-600); text-decoration: none; font-size: 14px; }
.file:hover { background: var(--brand-100); }
.f { display: grid; gap: 6px; font-size: 13px; color: var(--ink-700); margin-bottom: 14px; }
.grid2 { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.grid2 .f { margin-bottom: 14px; }
.muted { color: var(--ink-500); font-size: 13px; }
.msg-box { border-top: 1px solid var(--line); margin-top: 16px; padding-top: 12px; display: grid; gap: 6px; }
.msg { font-size: 13px; background: #f7f8fa; border-radius: 8px; padding: 6px 10px; }
.msg.mine { background: var(--brand-100); }
.msg-u { font-weight: 600; color: var(--brand-600); }
.msg-send { display: flex; gap: 8px; }
.rate-box { border-top: 1px solid var(--line); margin-top: 16px; padding-top: 12px; display: grid; gap: 8px; }
.rate-box h4 { margin: 0; font-size: 14px; }
.rate { display: flex; align-items: center; gap: 8px; font-size: 13px; }
.rate-u { color: var(--ink-500); }
</style>
