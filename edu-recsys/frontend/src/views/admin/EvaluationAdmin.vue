<template>
  <div>
    <el-card shadow="never">
      <template #header>离线评测参数</template>
      <el-form :inline="true">
        <el-form-item label="Top-K（可多选）">
          <el-select v-model="form.topKs" multiple placeholder="选择 Top-K" style="width: 220px">
            <el-option :value="5" label="Top 5" />
            <el-option :value="10" label="Top 10" />
            <el-option :value="20" label="Top 20" />
          </el-select>
        </el-form-item>
        <el-form-item label="抽样用户数">
          <el-select v-model="form.sampleUsers" filterable allow-create default-first-option
                     placeholder="300 / 800，可输入" style="width: 160px">
            <el-option :value="300" label="300" />
            <el-option :value="800" label="800" />
          </el-select>
        </el-form-item>
        <el-button type="primary" :loading="running" :disabled="running || gridding" @click="runEval">
          {{ running ? '评测中…' : '运行对比+消融评测' }}
        </el-button>
        <el-button :loading="gridding" :disabled="running || gridding" @click="runGrid">
          {{ gridding ? '网格搜索中…' : '融合权重网格搜索' }}
        </el-button>
      </el-form>
      <el-alert type="info" :closable="false"
                title="时间切分：按 behavior.created_at 前 80% 训练 / 后 20% 测试。单个 Top-K 评测约需 10–30 秒，网格搜索约需 1–3 分钟。" />
      <div v-if="running || gridding" class="running-hint">
        <el-alert type="warning" :closable="false" show-icon :title="runningHint" />
      </div>
    </el-card>

    <el-card shadow="never" style="margin-top: 14px" v-if="result">
      <template #header>
        <div class="card-header">
          <span>
            对比与消融结果（Top-{{ result.topK }}，测试用户 {{ result.testUsers }}，切分点 {{ result.splitTime }}）
          </span>
          <span class="run-time">生成时间：{{ latestEntry?.time || '-' }}</span>
        </div>
      </template>
      <el-tabs v-if="ranTopKs.length > 1" v-model="activeTopK">
        <el-tab-pane v-for="k in ranTopKs" :key="k" :name="k" :label="`Top-${k}`" />
      </el-tabs>
      <el-table :data="tableData" stripe>
        <el-table-column prop="method" label="方法" width="190" />
        <el-table-column v-for="m in METRICS" :key="m.key" :prop="m.key" min-width="110">
          <template #header>
            <el-tooltip :content="m.tip" placement="top">
              <span class="metric-header">{{ m.label(result.topK) }}</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">
            <span :class="{ best: row[m.key].isBest }">{{ row[m.key].text }}</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="chart-box" ref="chartRef" style="margin-top: 14px"></div>
    </el-card>

    <el-card shadow="never" style="margin-top: 14px" v-if="comparison">
      <template #header>
        <div class="card-header">
          <span>历史对比（Top-{{ activeTopK }}：最新一次 vs 上一次）</span>
          <span class="run-time" v-if="!comparison.hasPrev">仅 1 次记录，再运行一次即可对比</span>
        </div>
      </template>
      <el-table :data="comparison.rows" stripe :cell-class-name="cellClass">
        <el-table-column prop="method" label="方法" width="190" fixed />
        <el-table-column v-for="m in METRICS" :key="m.key" align="center">
          <template #header>
            <el-tooltip :content="m.tip" placement="top">
              <span class="metric-header">{{ m.label(activeTopK) }}</span>
            </el-tooltip>
          </template>
          <el-table-column label="最新" min-width="100" align="center">
            <template #default="{ row }">
              <span :class="{ best: isBestCell(row, m.key, 'latest') }">
                {{ row[m.key].latestText }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="上一次" min-width="100" align="center">
            <template #default="{ row }">
              <span :class="{ best: isBestCell(row, m.key, 'prev') }">
                {{ row[m.key].prevText }}
              </span>
            </template>
          </el-table-column>
        </el-table-column>
      </el-table>
      <div class="cmp-meta">
        最新：{{ comparison.latest.time }}（抽样 {{ comparison.latest.sampleUsers }} 人）
        <template v-if="comparison.prev"> ｜ 上一次：{{ comparison.prev.time }}（抽样 {{ comparison.prev.sampleUsers }} 人）</template>
      </div>
    </el-card>

    <el-card shadow="never" style="margin-top: 14px" v-if="gridTop.length">
      <template #header>权重网格搜索结果（Top {{ gridTopK }}，抽样 {{ gridSampleUsers }} 人，α+β+γ=1，按 NDCG 降序）</template>
      <el-table :data="gridTop" stripe size="small" :row-class-name="gridRowClass">
        <el-table-column label="排名" width="70" align="center">
          <template #default="{ $index }">{{ $index + 1 }}</template>
        </el-table-column>
        <el-table-column label="备注" width="110">
          <template #default="{ $index }">
            <el-tag v-if="$index === 0" size="small" type="success" effect="dark">最佳组合</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="alpha" label="α(UserCF)" />
        <el-table-column prop="beta" label="β(ItemCF)" />
        <el-table-column prop="gamma" label="γ(Content)" />
        <el-table-column prop="precision" label="P@K" />
        <el-table-column prop="recall" label="R@K" />
        <el-table-column prop="ndcg" label="NDCG@K" />
        <el-table-column prop="coverage" label="Coverage" />
        <el-table-column prop="novelty" label="Novelty" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { evaluationApi } from '../../api'

const HISTORY_KEY = 'eval_history'
const MAX_HISTORY = 60

const METRICS = [
  { key: 'precision', label: k => `Precision@${k}`, tip: 'Precision@K：推荐列表中命中的比例' },
  { key: 'recall', label: k => `Recall@${k}`, tip: 'Recall@K：测试集中被召回的比例' },
  { key: 'ndcg', label: k => `NDCG@${k}`, tip: 'NDCG@K：考虑排序位置的增益' },
  { key: 'coverage', label: () => 'Coverage', tip: 'Coverage：被推荐资源占全部资源的比例' },
  { key: 'novelty', label: () => 'Novelty', tip: 'Novelty：推荐资源的平均冷门程度，−log₂ 流行度' }
]

const form = reactive({ topKs: [10], sampleUsers: 300 })
const running = ref(false)
const gridding = ref(false)
const resultsByTopK = reactive({})
const activeTopK = ref(10)
const history = ref([])
const chartRef = ref(null)
let chart = null

const gridTop = ref([])
const gridTopK = ref(10)
const gridSampleUsers = ref(0)

const ranTopKs = computed(() => Object.keys(resultsByTopK).map(Number).sort((a, b) => a - b))
const result = computed(() => (activeTopK.value ? resultsByTopK[activeTopK.value] : null))
const latestEntry = computed(() => {
  const k = Number(activeTopK.value)
  const list = history.value.filter(h => Number(h.topK) === k)
  return list.length ? list[list.length - 1] : null
})

const runningHint = computed(() => {
  if (running.value) {
    const total = runQueue.value.length || 1
    const cur = Math.min(runDone.value + 1, total)
    const k = runQueue.value[runDone.value]
    const perMin = Math.round(total * 10)
    const perMax = Math.round(total * 30)
    return `正在评测 Top-K=${k}（${cur}/${total}），单项约 10–30 秒，本次预计耗时约 ${perMin}–${perMax} 秒，请勿重复点击。`
  }
  if (gridding.value) {
    return '正在执行融合权重网格搜索（α+β+γ=1，步长 0.1），约需 1–3 分钟，请勿重复点击。'
  }
  return ''
})

const runQueue = ref([])
const runDone = ref(0)

function fmt(v, key) {
  if (v === null || v === undefined) return '-'
  if (key === 'coverage') return Number(v).toFixed(3)
  if (key === 'novelty') return Number(v).toFixed(2)
  return Number(v).toFixed(4)
}

const tableData = computed(() => {
  const r = result.value
  if (!r) return []
  const methods = Object.values(r.methods || {})
  const best = {}
  for (const m of METRICS) {
    best[m.key] = Math.max(...methods.map(x => Number(x[m.key]) || 0))
  }
  return methods.map(m => {
    const row = { method: m.method }
    for (const metric of METRICS) {
      const v = Number(m[metric.key]) || 0
      row[metric.key] = {
        text: fmt(v, metric.key),
        isBest: methods.length > 1 && Math.abs(v - best[metric.key]) < 1e-12
      }
    }
    return row
  })
})

const comparison = computed(() => {
  const k = Number(activeTopK.value)
  if (!k) return null
  const list = history.value.filter(h => Number(h.topK) === k)
  if (!list.length) return null
  const latest = list[list.length - 1]
  const prev = list.length > 1 ? list[list.length - 2] : null
  const keys = Object.keys(latest.methods || {})
  // 每个指标分别找出最新一次 / 上一次所有方法中的最优值（越大越好）
  const bestLatest = {}
  const bestPrev = {}
  for (const metric of METRICS) {
    bestLatest[metric.key] = Math.max(...keys.map(key => Number(latest.methods[key]?.[metric.key]) || 0))
    bestPrev[metric.key] = prev
      ? Math.max(...keys.map(key => Number(prev.methods[key]?.[metric.key]) || 0))
      : null
  }
  const rows = keys.map(key => {
    const lm = latest.methods[key]
    const pm = prev ? (prev.methods[key] || {}) : null
    const row = { method: lm.method || key }
    for (const metric of METRICS) {
      const lv = lm[metric.key] == null ? null : Number(lm[metric.key])
      const pv = pm && pm[metric.key] != null ? Number(pm[metric.key]) : null
      row[metric.key] = {
        latest: lv,
        prev: pv,
        latestText: fmt(lv, metric.key),
        prevText: pv === null ? '-' : fmt(pv, metric.key),
        bestLatest: lv !== null && keys.length > 1 && Math.abs(lv - bestLatest[metric.key]) < 1e-12,
        bestPrev: pv !== null && keys.length > 1 && Math.abs(pv - bestPrev[metric.key]) < 1e-12
      }
    }
    return row
  })
  return { latest, prev, hasPrev: !!prev, rows }
})

function isBestCell(row, key, side) {
  return side === 'latest' ? row[key].bestLatest : row[key].bestPrev
}

function cellClass() {
  return ''
}

function gridRowClass({ rowIndex }) {
  return rowIndex === 0 ? 'best-grid-row' : ''
}

function loadHistory() {
  try {
    const raw = localStorage.getItem(HISTORY_KEY)
    const arr = raw ? JSON.parse(raw) : []
    history.value = Array.isArray(arr) ? arr : []
  } catch {
    history.value = []
  }
}

function appendHistory(entry) {
  history.value = [...history.value, entry].slice(-MAX_HISTORY)
  try {
    localStorage.setItem(HISTORY_KEY, JSON.stringify(history.value))
  } catch {
    // 存储不可用时不阻塞评测展示
  }
}

async function runEval() {
  if (running.value || gridding.value) return
  const topKs = [...form.topKs].map(Number).filter(n => n > 0).sort((a, b) => a - b)
  if (!topKs.length) {
    ElMessage.warning('请至少选择一个 Top-K')
    return
  }
  const sampleUsers = Number(form.sampleUsers)
  if (!sampleUsers || sampleUsers < 50) {
    ElMessage.warning('抽样用户数需不小于 50')
    return
  }
  running.value = true
  runQueue.value = topKs
  runDone.value = 0
  try {
    for (const topK of topKs) {
      const res = await evaluationApi.run({ topK, sampleUsers })
      const data = res.data
      resultsByTopK[topK] = data
      activeTopK.value = topK
      const entry = {
        time: formatNow(),
        topK,
        sampleUsers,
        testUsers: data.testUsers,
        splitTime: data.splitTime,
        methods: data.methods
      }
      appendHistory(entry)
      runDone.value += 1
      await nextTick()
      renderChart()
      ElMessage.success(`Top-${topK} 评测完成，用户数 ${data.testUsers}`)
    }
  } catch (e) {
    ElMessage.error(e?.response?.data?.message || '评测失败')
  } finally {
    running.value = false
    runQueue.value = []
  }
}

async function runGrid() {
  if (running.value || gridding.value) return
  const sampleUsers = Math.min(Number(form.sampleUsers) || 300, 1000)
  const topK = Number(form.topKs[0]) || 10
  gridding.value = true
  try {
    const res = await evaluationApi.grid({ topK, sampleUsers, step: 0.1 })
    const items = (res.data.items || []).slice()
    items.sort((a, b) => Number(b.ndcg) - Number(a.ndcg))
    gridTopK.value = res.data.topK ?? topK
    gridSampleUsers.value = res.data.sampleUsers ?? sampleUsers
    gridTop.value = items.slice(0, 20).map(i => ({
      alpha: Number(i.alpha).toFixed(2),
      beta: Number(i.beta).toFixed(2),
      gamma: Number(i.gamma).toFixed(2),
      precision: Number(i.precision).toFixed(4),
      recall: Number(i.recall).toFixed(4),
      ndcg: Number(i.ndcg).toFixed(4),
      coverage: Number(i.coverage).toFixed(3),
      novelty: Number(i.novelty).toFixed(2)
    }))
    ElMessage.success('网格搜索完成')
  } catch (e) {
    ElMessage.error(e?.response?.data?.message || '网格搜索失败')
  } finally {
    gridding.value = false
  }
}

function formatNow() {
  const d = new Date()
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

function renderChart() {
  if (!chartRef.value || !result.value) return
  if (!chart) chart = echarts.init(chartRef.value)
  const rows = Object.values(result.value.methods || {})
  const k = result.value.topK
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: [`Precision@${k}`, `Recall@${k}`, `NDCG@${k}`] },
    xAxis: { type: 'category', data: rows.map(r => r.method), axisLabel: { rotate: 20 } },
    yAxis: { type: 'value' },
    series: [
      { name: `Precision@${k}`, type: 'bar', data: rows.map(r => +Number(r.precision).toFixed(4)) },
      { name: `Recall@${k}`, type: 'bar', data: rows.map(r => +Number(r.recall).toFixed(4)) },
      { name: `NDCG@${k}`, type: 'bar', data: rows.map(r => +Number(r.ndcg).toFixed(4)) }
    ]
  }, true)
}

watch(activeTopK, async () => {
  await nextTick()
  renderChart()
})

onMounted(() => {
  loadHistory()
})
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; }
.run-time { font-size: 12px; color: #909399; font-weight: 400; }
.running-hint { margin-top: 12px; }
.metric-header { border-bottom: 1px dashed #909399; cursor: help; }
.best { font-weight: 700; color: #303133; }
.cmp-meta { margin-top: 10px; font-size: 12px; color: #909399; }
.chart-box { height: 320px; }
:deep(.best-grid-row) { background: #f0f9eb !important; }
:deep(.best-grid-row td) { font-weight: 600; }
</style>