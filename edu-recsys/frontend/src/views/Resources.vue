<template>
  <div>
    <el-card shadow="never">
      <el-form :inline="true" :model="query">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="课程名称或资源ID" clearable @keyup.enter="load(1)" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="query.type" clearable placeholder="全部" style="width: 130px">
            <el-option value="COURSE" label="课程" />
            <el-option value="VIDEO" label="视频" />
            <el-option value="EXERCISE" label="习题" />
            <el-option value="DOC" label="文档" />
          </el-select>
        </el-form-item>
        <el-form-item label="学科">
          <el-select v-model="query.subjects" multiple filterable clearable collapse-tags
                     placeholder="可多选，如 计算机科学与技术" style="width: 260px">
            <el-option v-for="m in MAJORS" :key="m" :value="m" :label="m" />
          </el-select>
        </el-form-item>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </el-form>
      <div v-if="query.subjects.length > 1" class="subject-tip">
        已选多个学科：后端学科过滤仅支持单值，当前仅对当前页结果做前端过滤。
      </div>
    </el-card>

    <el-card shadow="never" style="margin-top: 14px">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="title" label="资源名称" min-width="220" sortable
                         :sort-method="(a, b) => (a.title || '').localeCompare(b.title || '', 'zh')"
                         show-overflow-tooltip />
        <el-table-column prop="type" label="类型" width="90" sortable
                         :sort-method="(a, b) => typeLabel(a.type).localeCompare(typeLabel(b.type), 'zh')">
          <template #default="{ row }">{{ typeLabel(row.type) }}</template>
        </el-table-column>
        <el-table-column prop="subject" label="学科" min-width="180" sortable
                         :sort-method="(a, b) => (a.subject || '').localeCompare(b.subject || '', 'zh')"
                         show-overflow-tooltip />
        <el-table-column prop="difficulty" label="难度" width="80" sortable
                         :sort-method="(a, b) => (a.difficulty ?? 0) - (b.difficulty ?? 0)">
          <template #default="{ row }">{{ row.difficulty ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="teacherName" label="教师" width="110" />
        <el-table-column label="状态" width="140">
          <template #default="{ row }">
            <div class="status-tags">
              <el-tag v-if="isEnrolled(row.id)" size="small" type="primary" effect="light">已选</el-tag>
              <el-tag v-if="isFavorite(row.id)" size="small" type="success" effect="light">已收藏</el-tag>
              <span v-if="!isEnrolled(row.id) && !isFavorite(row.id)" class="muted">未操作</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="250">
          <template #default="{ row }">
            <el-button size="small" type="primary" :plain="!isEnrolled(row.id)"
                       :loading="isLoading(row.id)" @click="toggleEnroll(row.id)">
              {{ isEnrolled(row.id) ? '已选' : '选课' }}
            </el-button>
            <el-button size="small" :type="isFavorite(row.id) ? 'success' : ''"
                       :plain="!isFavorite(row.id)"
                       :loading="isLoading(row.id)" @click="toggleFavorite(row.id)">
              {{ isFavorite(row.id) ? '已收藏' : '收藏' }}
            </el-button>
            <el-button size="small" link type="primary" @click="showDetail(row)">详情</el-button>
          </template>
        </el-table-column>
        <el-table-column prop="id" label="ID" width="80" />
      </el-table>
      <el-pagination style="margin-top: 14px; justify-content: flex-end"
                     layout="total, prev, pager, next, sizes"
                     :total="total" v-model:current-page="query.page"
                     v-model:page-size="query.size"
                     :page-sizes="[10, 20, 50]"
                     @current-change="load()" @size-change="load(1)" />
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
        <el-button @click="openRate(current)">评分</el-button>
        <el-button :type="isFavorite(current?.id) ? 'success' : ''"
                   :plain="!isFavorite(current?.id)"
                   :loading="isLoading(current?.id)"
                   @click="toggleFavorite(current.id)">
          {{ isFavorite(current?.id) ? '已收藏' : '收藏' }}
        </el-button>
        <el-button type="primary" :plain="!isEnrolled(current?.id)"
                   :loading="isLoading(current?.id)"
                   @click="toggleEnroll(current.id)">
          {{ isEnrolled(current?.id) ? '已选' : '选课' }}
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
import { ElMessage } from 'element-plus'
import { behaviorApi, ratingApi, resourceApi } from '../api'
import { MAJORS } from '../constants/majors'
import { useResourceActions } from '../composables/useResourceActions'

const { isEnrolled, isFavorite, isLoading, toggleEnroll, toggleFavorite, refresh: refreshActions } =
  useResourceActions()

const query = reactive({ keyword: '', type: '', subjects: [], page: 1, size: 20 })
const loading = ref(false)
const list = ref([])
const total = ref(0)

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

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const subjects = query.subjects || []
    // 后端 subject 仅支持单值精确匹配：单选走服务端过滤，多选只把当前页结果做前端过滤
    const params = {
      keyword: query.keyword,
      type: query.type,
      subject: subjects.length === 1 ? subjects[0] : '',
      page: query.page,
      size: query.size
    }
    const res = await resourceApi.search(params)
    let rows = res.data.list || []
    if (subjects.length > 1) {
      const set = new Set(subjects)
      rows = rows.filter(r =>
        (r.subject || '').split(/[,，]/).map(s => s.trim()).some(s => set.has(s))
      )
    }
    list.value = rows
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function reset() {
  query.keyword = ''
  query.type = ''
  query.subjects = []
  load(1)
}

function typeLabel(t) {
  return { COURSE: '课程', VIDEO: '视频', EXERCISE: '习题', DOC: '文档' }[t] || t || '-'
}

function openRate(row) {
  if (!row) return
  rateTarget.value = row
  rateValue.value = 0
  rateVisible.value = true
}

async function submitRate() {
  if (!rateValue.value) {
    ElMessage.warning('请选择评分')
    return
  }
  await ratingApi.rate({ resourceId: rateTarget.value.id, score: rateValue.value })
  ElMessage.success('评分已提交')
  rateVisible.value = false
}

async function showDetail(row) {
  current.value = row
  conceptsExpanded.value = false
  concepts.value = []
  prereqs.value = []
  detailVisible.value = true
  const [c, p] = await Promise.all([
    resourceApi.listConcepts(row.id),
    resourceApi.listPrerequisites(row.id)
  ])
  concepts.value = c.data || []
  prereqs.value = p.data || []
}

onMounted(async () => {
  await Promise.all([load(1), refreshActions()])
})
</script>

<style scoped>
.subject-tip { margin-top: 8px; font-size: 12px; color: #e6a23c; }
.status-tags { display: flex; flex-wrap: wrap; gap: 4px; }
.muted { color: #909399; font-size: 12px; }
</style>
