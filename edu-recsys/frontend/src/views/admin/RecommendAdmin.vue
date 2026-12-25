<template>
  <div>
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>推荐效果统计</span>
          <span v-if="lastBuiltAt" class="last-built">上次生成：{{ lastBuiltAt }}</span>
        </div>
      </template>
      <div v-if="!loaded" v-loading="true" class="stats-loading"></div>
      <el-row v-else-if="stats" :gutter="14">
        <el-col :span="6">
          <el-statistic title="学生总数" :value="stats.studentCount" />
        </el-col>
        <el-col :span="6">
          <el-statistic title="推荐总数" :value="stats.recommendationCount" />
        </el-col>
        <el-col :span="6">
          <el-statistic title="解释覆盖率" :value="stats.explainCoverage * 100" :precision="1" suffix="%" />
        </el-col>
        <el-col :span="6">
          <el-statistic title="资源覆盖率" :value="stats.resourceCoverage * 100" :precision="1" suffix="%" />
        </el-col>
      </el-row>
      <el-alert v-else type="info" :closable="false" title="尚未运行离线重建，点击下方按钮生成推荐结果" />
    </el-card>

    <el-card shadow="never" style="margin-top: 14px">
      <template #header>
        <div class="card-header">
          <span>离线重建</span>
          <span v-if="lastBuiltAt" class="last-built">上次生成：{{ lastBuiltAt }}</span>
        </div>
      </template>
      <p class="hint">
        流程：行为 → 评分合成（rating 表）→ 构建相似度矩阵与内容模型 → 为全部学生生成 Top-20 推荐并写入 recommendation 表。
        <br />约需 2–4 分钟。默认每日 02:00 由定时任务自动执行（rec.job.cron）。
      </p>
      <el-button type="primary" :loading="rebuilding" :disabled="rebuilding" @click="rebuild">
        {{ rebuilding ? '重建中，请稍候…' : '重新生成' }}
      </el-button>
      <el-button :loading="statsLoading" :disabled="rebuilding" @click="loadStats">刷新统计</el-button>

      <div v-if="rebuilding" class="progress-box">
        <el-alert type="info" :closable="false" show-icon :title="progressTitle" />
        <div class="progress-meta">
          <span>已用时 {{ elapsedText }}</span>
          <span v-if="stats && baseline">
            学生 {{ baseline.studentCount }} → {{ stats.studentCount }}，
            推荐 {{ baseline.recommendationCount }} → {{ stats.recommendationCount }}，
            解释覆盖 {{ pct(baseline.explainCoverage) }} → {{ pct(stats.explainCoverage) }}，
            资源覆盖 {{ pct(baseline.resourceCoverage) }} → {{ pct(stats.resourceCoverage) }}
          </span>
        </div>
      </div>
    </el-card>

    <el-card shadow="never" style="margin-top: 14px" v-if="stats">
      <template #header>覆盖率概览</template>
      <div class="chart-box" ref="chartRef"></div>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, nextTick, ref, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import { recommendationApi } from '../../api'

const LAST_BUILT_KEY = 'recommend_lastBuiltAt'
const POLL_INTERVAL = 5000
const REBUILD_TIMEOUT = 5 * 60 * 1000

const stats = ref(null)
const loaded = ref(false)
const statsLoading = ref(false)
const rebuilding = ref(false)
const chartRef = ref(null)
const lastBuiltAt = ref(localStorage.getItem(LAST_BUILT_KEY) || '')
const baseline = ref(null)
const elapsedSec = ref(0)
let chart = null
let elapsedTimer = null

const elapsedText = computed(() => {
  const s = elapsedSec.value
  const m = Math.floor(s / 60)
  const r = s % 60
  return m > 0 ? `${m} 分 ${String(r).padStart(2, '0')} 秒` : `${r} 秒`
})

const progressTitle = computed(() => {
  if (stats.value) {
    return `正在重建推荐结果（约 2–4 分钟）… 当前快照：学生 ${stats.value.studentCount} / 推荐 ${stats.value.recommendationCount} / 解释覆盖 ${pct(stats.value.explainCoverage)} / 资源覆盖 ${pct(stats.value.resourceCoverage)}`
  }
  return '正在重建推荐结果（约 2–4 分钟），请稍候…'
})

function pct(v) {
  return `${((Number(v) || 0) * 100).toFixed(1)}%`
}

function formatTime(d) {
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

async function loadStats() {
  statsLoading.value = true
  try {
    const res = await recommendationApi.stats()
    stats.value = res.data
    await nextTick()
    renderChart()
  } finally {
    statsLoading.value = false
    loaded.value = true
  }
}

function renderChart() {
  if (!chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)
  const s = stats.value
  if (!s) return
  chart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [{
      type: 'pie', radius: ['40%', '68%'],
      data: [
        { name: '解释覆盖率', value: +(s.explainCoverage * 100).toFixed(2) },
        { name: '资源覆盖率', value: +(s.resourceCoverage * 100).toFixed(2) }
      ],
      label: { formatter: '{b}: {c}%' }
    }]
  })
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms))
}

async function rebuild() {
  if (rebuilding.value) return
  try {
    await ElMessageBox.confirm(
      '离线重建需要约 2–4 分钟，期间会重写全部学生的推荐结果，确定继续吗？',
      '重新生成推荐',
      { type: 'warning', confirmButtonText: '开始重建', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  rebuilding.value = true
  baseline.value = stats.value ? { ...stats.value } : null
  elapsedSec.value = 0
  elapsedTimer = setInterval(() => { elapsedSec.value += 1 }, 1000)

  const startedAt = Date.now()
  let stopped = false
  let timedOut = false

  // 后台发起重建请求（后端同步执行，约 2–4 分钟）
  const rebuildPromise = recommendationApi.rebuild()
    .then(res => ({ ok: true, res }))
    .catch(err => ({ ok: false, err }))

  // 每 5 秒轮询统计，直到重建完成或超时
  const pollTask = (async () => {
    while (!stopped && Date.now() - startedAt < REBUILD_TIMEOUT) {
      await sleep(POLL_INTERVAL)
      if (stopped) break
      try {
        const res = await recommendationApi.stats()
        stats.value = res.data
        await nextTick()
        renderChart()
      } catch {
        // 重建期间统计可能出现瞬时波动，忽略单次失败
      }
    }
  })()

  const timeoutPromise = sleep(REBUILD_TIMEOUT).then(() => {
    timedOut = true
    return { ok: false, timeout: true }
  })

  const result = await Promise.race([rebuildPromise, timeoutPromise])
  stopped = true
  clearInterval(elapsedTimer)
  elapsedTimer = null

  if (timedOut) {
    ElMessage.warning('重建超过 5 分钟仍未返回，已停止等待，可稍后点「刷新统计」查看结果')
  } else if (result.ok) {
    const now = formatTime(new Date())
    lastBuiltAt.value = now
    localStorage.setItem(LAST_BUILT_KEY, now)
    ElMessage.success('离线重建完成')
  } else {
    ElMessage.error(result.err?.response?.data?.message || '离线重建失败')
  }

  rebuilding.value = false
  try {
    await loadStats()
  } catch {
    // 忽略
  }
}

onMounted(async () => {
  try {
    await loadStats()
  } catch {
    loaded.value = true
  }
})

onBeforeUnmount(() => {
  if (elapsedTimer) clearInterval(elapsedTimer)
  if (chart) {
    chart.dispose()
    chart = null
  }
})
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; }
.last-built { font-size: 12px; color: #909399; font-weight: 400; }
.stats-loading { min-height: 80px; }
.hint { color: #909399; font-size: 13px; line-height: 1.8; margin-bottom: 14px; }
.progress-box { margin-top: 14px; }
.progress-meta { margin-top: 8px; display: flex; flex-direction: column; gap: 4px; font-size: 12px; color: #606266; }
.chart-box { height: 280px; }
</style>