<template>
  <div>
    <el-card shadow="never">
      <el-tabs v-model="tab" @tab-change="load">
        <el-tab-pane name="enrolled">
          <template #label>
            已选课程 <el-badge :value="enrolled.length" type="primary" class="tab-badge" />
          </template>
        </el-tab-pane>
        <el-tab-pane name="favorite">
          <template #label>
            收藏课程 <el-badge :value="favorites.length" type="success" class="tab-badge" />
          </template>
        </el-tab-pane>
      </el-tabs>

      <el-table :data="currentList" v-loading="loading" stripe>
        <el-table-column prop="resourceId" label="资源ID" width="90" />
        <el-table-column prop="title" label="课程名称" min-width="220" show-overflow-tooltip />
        <el-table-column prop="type" label="类型" width="90">
          <template #default="{ row }">{{ typeLabel(row.type) }}</template>
        </el-table-column>
        <el-table-column prop="subject" label="学科" min-width="160" show-overflow-tooltip />
        <el-table-column prop="teacherName" label="教师" width="110" />
        <el-table-column label="我的评分" width="120">
          <template #default="{ row }">
            <el-rate v-if="myRatings[row.resourceId]" :model-value="myRatings[row.resourceId]"
                     disabled size="small" />
            <span v-else class="muted">未评分</span>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatTime(row.time) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="230">
          <template #default="{ row }">
            <el-button size="small" link type="primary" @click="showDetail(row)">详情</el-button>
            <el-button size="small" link type="warning" @click="openRate(row)">评分</el-button>
            <el-button size="small" type="danger" plain @click="cancel(row)">
              {{ tab === 'enrolled' ? '退课' : '取消收藏' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && currentList.length === 0"
                :description="tab === 'enrolled' ? '还没有选课' : '还没有收藏'">
        <el-button type="primary" @click="$router.push('/resources')">去挑选课程</el-button>
      </el-empty>
    </el-card>

    <el-dialog v-model="detailVisible" title="资源详情" width="680px">
      <el-descriptions :column="2" border v-if="current">
        <el-descriptions-item label="名称" :span="2">{{ current.title }}</el-descriptions-item>
        <el-descriptions-item label="类型">{{ typeLabel(current.type) }}</el-descriptions-item>
        <el-descriptions-item label="学科">{{ current.subject }}</el-descriptions-item>
        <el-descriptions-item label="教师">{{ current.teacherName }}</el-descriptions-item>
        <el-descriptions-item label="年级要求">{{ current.minGrade ?? '不限' }}</el-descriptions-item>
        <el-descriptions-item label="简介" :span="2">{{ current.description || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-divider content-position="left">关联知识点（{{ concepts.length }}）</el-divider>
      <div v-if="concepts.length > 0">
        <el-tag v-for="c in visibleConcepts" :key="c.conceptId" style="margin: 3px" size="small">
          {{ c.conceptName }}
        </el-tag>
        <div v-if="concepts.length > 10" style="margin-top: 8px">
          <el-button link type="primary" @click="conceptsExpanded = !conceptsExpanded">
            {{ conceptsExpanded ? '收起' : `展开全部 ${concepts.length} 个` }}
          </el-button>
        </div>
      </div>
      <div v-else class="muted">暂无知识点</div>
      <el-divider content-position="left">先修课程（{{ prereqs.length }}）</el-divider>
      <div v-if="prereqs.length > 0">
        <el-tag v-for="p in prereqs" :key="p.prerequisiteId" type="warning" style="margin: 3px" size="small">
          {{ p.prerequisiteTitle }}（置信度 {{ Number(p.confidence).toFixed(2) }}）
        </el-tag>
      </div>
      <div v-else class="muted">暂无先修课程</div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button type="warning" plain @click="openRate(current)">评分</el-button>
        <el-button type="danger" plain @click="cancel(current)">
          {{ tab === 'enrolled' ? '退课' : '取消收藏' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="rateVisible" title="评分" width="360px">
      <el-rate v-model="rateValue" allow-half show-score />
      <template #footer>
        <el-button @click="rateVisible = false">取消</el-button>
        <el-button type="primary" @click="submitRate">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { behaviorApi, ratingApi, resourceApi } from '../api'

const tab = ref('enrolled')
const loading = ref(false)
const enrolled = ref([])
const favorites = ref([])
const myRatings = reactive({})

const currentList = computed(() => (tab.value === 'enrolled' ? enrolled.value : favorites.value))

const detailVisible = ref(false)
const current = ref(null)
const concepts = ref([])
const prereqs = ref([])
const conceptsExpanded = ref(false)
const visibleConcepts = computed(() =>
  conceptsExpanded.value ? concepts.value : concepts.value.slice(0, 10)
)

const rateVisible = ref(false)
const rateValue = ref(0)
const rateTarget = ref(null)

function formatTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : ''
}

function typeLabel(t) {
  return { COURSE: '课程', VIDEO: '视频', EXERCISE: '习题', DOC: '文档' }[t] || t || '-'
}

async function load() {
  loading.value = true
  try {
    if (tab.value === 'enrolled') {
      const res = await behaviorApi.enrolled()
      enrolled.value = res.data || []
    } else {
      const res = await behaviorApi.favorites()
      favorites.value = res.data || []
    }
  } finally {
    loading.value = false
  }
}

async function loadRatings() {
  try {
    const res = await ratingApi.mine()
    Object.keys(myRatings).forEach(k => delete myRatings[k])
    for (const r of res.data || []) {
      if (r.resourceId != null && r.score != null) {
        myRatings[r.resourceId] = Number(r.score)
      }
    }
  } catch (e) {
    // 评分加载失败不影响列表展示
  }
}

async function loadBoth() {
  const [e, f] = await Promise.all([behaviorApi.enrolled(), behaviorApi.favorites()])
  enrolled.value = e.data || []
  favorites.value = f.data || []
}

async function cancel(row) {
  const isEnroll = tab.value === 'enrolled'
  const label = isEnroll ? '退课' : '取消收藏'
  try {
    await ElMessageBox.confirm(
      `确定${label}「${row.title}」吗？`,
      `${label}确认`,
      { type: 'warning', confirmButtonText: `确定${label}`, cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  if (isEnroll) {
    await behaviorApi.cancelEnroll(row.resourceId)
  } else {
    await behaviorApi.cancelFavorite(row.resourceId)
  }
  ElMessage.success(`已${label}`)
  if (detailVisible.value) {
    detailVisible.value = false
  }
  await loadBoth()
}

function openRate(row) {
  if (!row) return
  rateTarget.value = row
  rateValue.value = Number(myRatings[row.resourceId] || 0)
  rateVisible.value = true
}

async function submitRate() {
  if (!rateValue.value) {
    ElMessage.warning('请选择评分')
    return
  }
  await ratingApi.rate({ resourceId: rateTarget.value.resourceId ?? rateTarget.value.id, score: rateValue.value })
  myRatings[rateTarget.value.resourceId ?? rateTarget.value.id] = Number(rateValue.value)
  ElMessage.success('评分已提交')
  rateVisible.value = false
}

async function showDetail(row) {
  const rid = row.resourceId
  detailVisible.value = true
  conceptsExpanded.value = false
  concepts.value = []
  prereqs.value = []
  try {
    const res = await resourceApi.get(rid)
    current.value = res.data
  } catch (e) {
    current.value = row
  }
  const [c, p] = await Promise.all([
    resourceApi.listConcepts(rid),
    resourceApi.listPrerequisites(rid)
  ])
  concepts.value = c.data || []
  prereqs.value = p.data || []
}

onMounted(async () => {
  await Promise.all([loadBoth(), loadRatings()])
})
</script>

<style scoped>
.tab-badge { margin-left: 4px; }
.muted { color: #909399; font-size: 12px; }
</style>
