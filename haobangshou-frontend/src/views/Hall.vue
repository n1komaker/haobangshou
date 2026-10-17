<template>
  <!-- 需求大厅：Boss直聘式筛选栏（每维度下拉面板 + 可自输入模糊匹配）+ 后端分页随机序 -->
  <div class="page-wrap hall">
    <header class="hero">
      <div>
        <h1>需求大厅</h1>
        <p>发现身边需要帮助的人，伸出你的手</p>
      </div>
      <div class="hero-op">
        <el-input v-model="keyword" placeholder="搜索主题或类型" style="width: 220px" @keyup.enter="reload" clearable />
        <el-button type="primary" @click="reload">搜索</el-button>
        <el-button class="refresh" :icon="Refresh" @click="reshuffle">换一批</el-button>
      </div>
    </header>

    <!-- 筛选栏：横向下拉触发器，选中后高亮 -->
    <div class="fbar card">
      <el-popover v-for="d in dims" :key="d.k" placement="bottom-start" :width="320" trigger="click"
        @show="openDim = d.k" @hide="openDim = ''">
        <template #reference>
          <button class="ftrigger" :class="{ on: !!valueOf(d.k), open: openDim === d.k }">
            {{ labelOfDim(d.k) }}<span class="caret">▾</span>
          </button>
        </template>
        <div class="panel">
          <!-- 自输入模糊：输入即本地过滤，回车直接作为模糊条件提交（时间维度除外） -->
          <el-input v-model="draft[d.k]" :placeholder="d.ph" clearable size="small"
            @keyup.enter="applyFree(d.k)" />
          <div class="opts">
            <span class="opt" :class="{ on: !valueOf(d.k) }" @click="applyChoice(d.k, '')">不限</span>
            <span v-for="o in filteredOpts(d)" :key="o.v" class="opt" :class="{ on: valueOf(d.k) === o.v }"
              @click="applyChoice(d.k, o.v)">{{ o.l }}</span>
          </div>
          <div class="panel-foot">
            <el-button size="small" link @click="clearDim(d.k)">清空</el-button>
            <el-button size="small" type="primary" @click="applyFree(d.k)">确定</el-button>
          </div>
        </div>
      </el-popover>
      <el-button v-if="hasAny" link type="primary" @click="resetAll" style="margin-left:auto">清空全部</el-button>
    </div>

    <div v-if="visible.length" class="grid">
      <article v-for="r in visible" :key="r.id" class="req-card" @click="go(r.id)">
        <div class="row-top">
          <span class="type">{{ r.helpType || '其他' }}</span>
          <span class="time">{{ fmt(r.createTime) }}</span>
        </div>
        <h3 class="title">{{ r.title }}</h3>
        <p class="desc">{{ r.description || '暂无补充说明' }}</p>
        <div class="row-bottom">
          <span class="budget" v-if="r.budget">{{ r.budget }}</span>
          <span class="budget muted" v-else>预算面议</span>
          <span class="more">查看详情 →</span>
        </div>
      </article>
    </div>
    <el-empty v-else-if="!loading" description="暂时没有匹配的需求" />

    <!-- 分页：后端分页（随机顺序按 seed 稳定，翻页不重不漏） -->
    <div class="pager" v-if="total">
      <el-pagination background layout="prev, pager, next, jumper, total"
        :total="total" :current-page="page" :page-size="pageSize" @current-change="onPage" />
    </div>
  </div>
</template>
<script setup>
import { ref, reactive, computed, onMounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh } from '@element-plus/icons-vue'
import { HELP_TYPES } from '../dict.js'
import api from '../api.js'

const router = useRouter()
const loading = ref(false)
// 后端分页：固定每页20张卡片；seed 决定随机顺序（翻页沿用同 seed，换一批则换 seed）
const list = ref([]); const total = ref(0)
const page = ref(1); const pageSize = 20
const newSeed = () => Math.floor(Math.random() * 1e9) + 1
const seed = ref(newSeed())
const visible = computed(() => list.value)
const onPage = (p) => { page.value = p; window.scrollTo({ top: 0, behavior: 'smooth' }); fetchPage() }

// 已生效的筛选值
const f = reactive({ type: '', regionId: null, regionKeyword: '', budget: '', time: 0 })
const keyword = ref('')
// 面板内输入草稿（自输入模糊）
const draft = reactive({ type: '', region: '', budget: '' })
const openDim = ref('')
const regions = ref([])

// 维度定义
const dims = [
  { k: 'type', label: '服务类型', ph: '输入类型，如 代' },
  { k: 'region', label: '所在地域', ph: '输入省市，如 杭州' },
  { k: 'budget', label: '预算范围', ph: '输入预算，如 200' },
  { k: 'time', label: '期望时间', ph: '' },
]
const typeOpts = HELP_TYPES.map(v => ({ v, l: v }))
const budgetOpts = ['50元以下', '50-200元', '200-500元', '500元以上', '面议'].map(v => ({ v, l: v }))
const timeOpts = [{ v: 1, l: '今天' }, { v: 3, l: '三天内' }, { v: 7, l: '一周内' }, { v: 30, l: '一月内' }]
// 地域选项：本地过滤 + 常用城市兜底
const regionOpts = computed(() => regions.value.map(g => ({ v: g.id, l: labelOf(g) })))
const commonRegionOpts = computed(() => {
  const names = ['北京市', '上海市', '广州市', '深圳市', '杭州市', '成都市']
  return regions.value.filter(g => names.includes(g.city)).map(g => ({ v: g.id, l: labelOf(g) }))
})

const fmt = (t) => t ? String(t).replace('T', ' ').slice(0, 16) : ''
const labelOf = (g) => {
  const prov = g.province || '', city = g.city || '', name = g.name || ''
  if (prov === city) return prov || city
  const pre = `${prov}${city}`.trim()
  return (!name || name === city) ? pre : `${pre} ${name}`
}
// 触发器文案
const labelOfDim = (k) => {
  const map = { type: '服务类型', region: '所在地域', budget: '预算范围', time: '期望时间' }
  const v = valueOf(k)
  if (v === '' || v == null || v === 0) return map[k]
  if (k === 'region') { const g = regions.value.find(x => x.id === v); return g ? labelOf(g) : map[k] }
  if (k === 'time') return (timeOpts.find(t => t.v === v) || {}).l || map[k]
  return v
}
const valueOf = (k) => (k === 'region' ? f.regionId : f[k])
const hasAny = computed(() => !!(f.type || f.regionId || f.regionKeyword || f.budget || f.time || keyword.value))

// 面板选项：按草稿本地过滤；类型/预算可无匹配时仍允许把草稿作为模糊条件
const filteredOpts = (d) => {
  const q = (draft[d.k] || '').trim().toLowerCase()
  let list = d.k === 'type' ? typeOpts : d.k === 'budget' ? budgetOpts : d.k === 'time' ? timeOpts : regionOpts.value
  if (d.k === 'region' && !q) list = commonRegionOpts.value // 未输入时只展示常用城市
  if (q && d.k !== 'time') list = list.filter(o => String(o.l).toLowerCase().includes(q))
  return list.slice(0, 60)
}
// 选择选项
const applyChoice = (k, v) => {
  if (k === 'region') { f.regionId = v || null; f.regionKeyword = '' }
  else if (k === 'time') f.time = v || 0
  else f[k] = v || ''
  draft[k] = ''
  openDim.value = ''
  reload()
}
// 自输入提交：类型/预算作为模糊值；地域作为regionKeyword模糊；时间走选项
const applyFree = (k) => {
  const q = (draft[k] || '').trim()
  if (k === 'time') return
  if (k === 'region') { f.regionKeyword = q; f.regionId = null }
  else f[k] = q
  openDim.value = ''
  reload()
}
const clearDim = (k) => {
  if (k === 'region') { f.regionId = null; f.regionKeyword = '' }
  else if (k === 'time') f.time = 0
  else f[k] = ''
  draft[k] = ''
  openDim.value = ''
  reload()
}
const resetAll = () => {
  Object.assign(f, { type: '', regionId: null, regionKeyword: '', budget: '', time: 0 })
  Object.assign(draft, { type: '', region: '', budget: '' })
  keyword.value = ''
  reload()
}

const fetchPage = async () => {
  loading.value = true
  try {
    const { data } = await api.get('/requests', { params: {
      helpType: f.type, keyword: keyword.value, regionId: f.regionId || undefined,
      regionKeyword: f.regionKeyword || undefined, budget: f.budget,
      withinDays: f.time || undefined, seed: seed.value, page: page.value, size: pageSize,
    } })
    list.value = data.data || []; total.value = data.total || 0
  } finally { loading.value = false; await nextTick() }
}
// 筛选变化/搜索：回到第1页并换新随机序（换一批同义）
const reload = () => { page.value = 1; seed.value = newSeed(); window.scrollTo({ top: 0 }); fetchPage() }
const reshuffle = () => { page.value = 1; seed.value = newSeed(); window.scrollTo({ top: 0 }); fetchPage() }
onMounted(async () => {
  try { const { data } = await api.get('/regions'); regions.value = (data.data || []).sort((a, b) => labelOf(a).localeCompare(labelOf(b), 'zh-CN')) } catch { /* 忽略 */ }
  await fetchPage()
})
const go = (id) => router.push('/request/' + id)
</script>
<style scoped>
.hall { gap: 16px; }
.hero { display: flex; align-items: flex-end; justify-content: space-between; flex-wrap: wrap; gap: 12px; }
.hero h1 { font-size: 28px; margin: 0 0 4px; font-weight: 700; letter-spacing: -0.5px; }
.hero p { margin: 0; color: var(--ink-500); font-size: 14px; }
.hero-op { display: flex; gap: 8px; align-items: center; }
.refresh { border-radius: 999px; }
/* Boss式筛选栏 */
.fbar { display: flex; align-items: center; gap: 8px; padding: 12px 16px; flex-wrap: wrap; }
.ftrigger { border: 1px solid var(--line); background: #fff; border-radius: 10px; padding: 8px 14px; font-size: 14px; color: var(--ink-700); cursor: pointer; display: inline-flex; align-items: center; gap: 6px; transition: all .2s; }
.ftrigger:hover { border-color: var(--brand-500); color: var(--brand-600); }
.ftrigger.on { border-color: var(--brand-600); color: var(--brand-600); background: var(--brand-100); font-weight: 600; }
.ftrigger.open { border-color: var(--brand-600); }
.caret { font-size: 10px; color: var(--ink-400); }
.panel { display: grid; gap: 10px; }
.opts { display: flex; flex-wrap: wrap; gap: 6px; max-height: 220px; overflow: auto; }
.opt { font-size: 13px; color: var(--ink-700); padding: 4px 10px; border-radius: 8px; cursor: pointer; }
.opt:hover { color: var(--brand-600); background: var(--brand-100); }
.opt.on { color: #fff; background: var(--brand-600); font-weight: 600; }
.panel-foot { display: flex; justify-content: space-between; border-top: 1px solid var(--line); padding-top: 8px; }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr)); gap: 16px; }
.req-card { background: #fff; border: 1px solid rgba(0,0,0,0.04); border-radius: 16px; padding: 20px; cursor: pointer; box-shadow: 0 1px 2px rgba(0,0,0,0.04); transition: transform .25s ease, box-shadow .25s ease; display: grid; gap: 12px; }
.req-card:hover { transform: translateY(-4px); box-shadow: 0 12px 32px rgba(17,24,39,0.10); }
.row-top { display: flex; align-items: center; justify-content: space-between; }
.type { font-size: 12px; color: var(--brand-600); background: var(--brand-100); padding: 3px 10px; border-radius: 999px; font-weight: 600; }
.time { font-size: 12px; color: var(--ink-400); }
.title { margin: 0; font-size: 17px; font-weight: 600; line-height: 1.4; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.desc { margin: 0; color: var(--ink-500); font-size: 13px; line-height: 1.7; display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; }
.row-bottom { display: flex; align-items: center; justify-content: space-between; margin-top: 4px; }
.budget { font-size: 14px; font-weight: 700; color: var(--ink-900); }
.budget.muted { font-weight: 500; color: var(--ink-400); }
.more { font-size: 13px; color: var(--brand-600); opacity: 0; transition: opacity .25s; }
.req-card:hover .more { opacity: 1; }
.pager { display: flex; justify-content: center; padding: 24px 0 8px; }
</style>
