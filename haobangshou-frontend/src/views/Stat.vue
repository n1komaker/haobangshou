<template>
  <!-- 统计分析：起止年月+地域+类型+分组维度 → 月×分组明细表 + 趋势/占比图 + CSV导出 -->
  <div class="page-wrap">
    <div class="card head">
      <div><h2>统计分析</h2><p class="sub">按帮忙类型（或地域）统计月累计发布需求数、月累计响应成功数；默认近 6 个月</p></div>
      <el-button @click="exportCsv" :disabled="!rows.length">导出CSV</el-button>
    </div>

    <div class="card toolbar">
      <el-input v-model="startMonth" placeholder="起始YYYYMM" style="width: 132px" />
      <el-input v-model="endMonth" placeholder="终止YYYYMM" style="width: 132px" />
      <el-select v-model="regionId" clearable filterable placeholder="地域(空=全部)" style="width: 180px">
        <el-option v-for="g in regions" :key="g.id" :label="labelOf(g)" :value="g.id" />
      </el-select>
      <el-select v-model="helpType" clearable filterable placeholder="类型(空=全部分组)" style="width: 160px">
        <el-option v-for="t in allTypes" :key="t" :label="t" :value="t" />
      </el-select>
      <el-select v-model="groupBy" style="width: 130px">
        <el-option label="按类型分组" value="type" /><el-option label="按地域分组" value="region" />
      </el-select>
      <el-select v-model="sort" style="width: 136px"><el-option label="按发布排序" value="publish" /><el-option label="按成功排序" value="success" /></el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>

    <!-- 图表：趋势 / 占比 切换 -->
    <div class="card">
      <el-radio-group v-model="chartTab" size="small" style="margin-bottom: 8px" @change="draw">
        <el-radio-button value="trend">趋势图</el-radio-button>
        <el-radio-button value="pie">占比图</el-radio-button>
      </el-radio-group>
      <div ref="chart" style="height: 320px" />
      <el-empty v-if="!hasData" description="该条件下暂无数据，换个时间段或地域试试" :image-size="80" />
    </div>

    <!-- 明细表：按月份分组罗列（月份列纵向合并），组内按发布/成功排序 + 合计行 -->
    <div class="card">
      <el-table :data="rows" :span-method="monthSpan" :show-summary="!!rows.length" :summary-method="() => ['合计', '', total.publishCount, total.successCount, fmtRate(total.rate)]" style="width: 100%">
        <el-table-column prop="month" label="月份" width="110" />
        <el-table-column prop="group" :label="groupBy === 'region' ? '地域' : '类型'" min-width="160" />
        <el-table-column prop="publishCount" label="发布数" width="100" />
        <el-table-column prop="successCount" label="成功数" width="100" />
        <el-table-column label="成功率" width="110">
          <template #default="{ row }">{{ fmtRate(row.rate) }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!rows.length" description="暂无明细数据" :image-size="80" />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { HELP_TYPES } from '../dict.js'
import api from '../api.js'

const startMonth = ref(''); const endMonth = ref('')
const regionId = ref(null); const helpType = ref(''); const sort = ref('publish')
const groupBy = ref('type'); const chartTab = ref('trend')
const rows = ref([]); const total = ref({ publishCount: 0, successCount: 0, rate: null })
const months = ref([]); const series = ref([])
const chart = ref(null); const regions = ref([])
const allTypes = HELP_TYPES
let c = null

const hasData = computed(() => total.value.publishCount > 0 || total.value.successCount > 0)
const fmtRate = (r) => r == null ? '—' : r + '%'
// 月份分组展示：同月份连续行的月份列纵向合并（后端已按月份分组罗列）
const monthSpan = ({ row, column, rowIndex, columnIndex }) => {
  if (column.property !== 'month') return
  let first = rowIndex
  while (first > 0 && rows.value[first - 1].month === row.month) first--
  if (first !== rowIndex) return [0, 0]
  let n = 1
  while (rowIndex + n < rows.value.length && rows.value[rowIndex + n].month === row.month) n++
  return [n, 1]
}
const labelOf = (g) => {
  const prov = g.province || '', city = g.city || '', name = g.name || ''
  if (prov === city) return prov || city
  const pre = `${prov}${city}`.trim()
  return (!name || name === city) ? pre : `${pre} ${name}`
}

const load = async () => {
  try {
    const { data } = await api.get('/stats/monthly', { params: {
      startMonth: startMonth.value || undefined, endMonth: endMonth.value || undefined,
      regionId: regionId.value || undefined, helpType: helpType.value || undefined,
      groupBy: groupBy.value, sort: sort.value,
    } })
    rows.value = data.data.rows || []; total.value = data.data.total || { publishCount: 0, successCount: 0, rate: null }
    months.value = data.data.months || []; series.value = data.data.series || []
    await nextTick(); draw()
  } catch (e) { ElMessage.error(e.message) }
}

// 趋势图：各分组发布堆叠柱 + 成功折线；占比图：发布占比饼
const palette = ['#4338ca', '#0e7490', '#b45309', '#15803d', '#be123c', '#6d28d9', '#0f766e', '#c026d3']
const draw = () => {
  if (!chart.value) return
  if (!c) c = echarts.init(chart.value)
  if (!hasData.value) { c.clear(); return }
  if (chartTab.value === 'pie') {
    c.setOption({
      tooltip: { trigger: 'item', formatter: '{b}：{c}（{d}%）' },
      legend: { type: 'scroll', bottom: 0 },
      series: [{ type: 'pie', radius: ['42%', '68%'],
        data: series.value.map((s, i) => ({ name: s.name, value: s.publish.reduce((a, b) => a + b, 0), itemStyle: { color: palette[i % palette.length] } })),
      }],
    }, true)
    return
  }
  const optSeries = []
  series.value.forEach((s, i) => {
    optSeries.push({ name: s.name + '·发布', type: 'bar', stack: 'pub', data: s.publish, itemStyle: { color: palette[i % palette.length] }, emphasis: { focus: 'series' } })
  })
  series.value.forEach((s, i) => {
    optSeries.push({ name: s.name + '·成功', type: 'line', data: s.success, lineStyle: { width: 2 }, itemStyle: { color: palette[i % palette.length] }, symbol: 'circle', symbolSize: 6 })
  })
  c.setOption({
    tooltip: { trigger: 'axis' }, legend: { type: 'scroll', top: 0 },
    grid: { left: 48, right: 16, top: 44, bottom: 32 },
    xAxis: { type: 'category', data: months.value }, yAxis: {},
    series: optSeries,
  }, true)
}

// 导出CSV：UTF-8 BOM（Excel中文不乱码），含合计行
const exportCsv = () => {
  const head = ['月份', groupBy.value === 'region' ? '地域' : '类型', '发布数', '成功数', '成功率']
  const lines = [head.join(',')]
  for (const r of rows.value) lines.push([r.month, `"${r.group}"`, r.publishCount, r.successCount, fmtRate(r.rate)].join(','))
  lines.push(['合计', '', total.value.publishCount, total.value.successCount, fmtRate(total.value.rate)].join(','))
  const blob = new Blob(['\ufeff' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = `好帮手统计_${startMonth.value || '近6月'}_${Date.now()}.csv`
  a.click(); URL.revokeObjectURL(a.href)
}

onMounted(async () => {
  try { const { data } = await api.get('/regions'); regions.value = (data.data || []).sort((a, b) => labelOf(a).localeCompare(labelOf(b), 'zh-CN')) } catch { /* 忽略 */ }
  await load()
  window.addEventListener('resize', draw)
})
onUnmounted(() => { window.removeEventListener('resize', draw); c && c.dispose(); c = null })
</script>

<style scoped>
.head { display: flex; align-items: center; justify-content: space-between; }
.toolbar { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
</style>
