<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <div>
          <el-radio-group v-model="mode" @change="load">
            <el-radio-button value="live">实时推荐</el-radio-button>
            <el-radio-button value="stored">离线推荐</el-radio-button>
          </el-radio-group>
          <el-select v-model="k" style="width: 100px; margin-left: 10px" @change="load">
            <el-option :value="10" label="Top 10" />
            <el-option :value="20" label="Top 20" />
          </el-select>
        </div>
        <div class="right-actions">
          <el-button v-if="dislikedIds.size > 0" plain type="warning" @click="restoreDisliked">
            恢复已屏蔽（{{ dislikedIds.size }}）
          </el-button>
          <el-button v-if="!auth.isAdmin" plain @click="reopenPref">重新选择兴趣</el-button>
          <el-switch v-model="onlyPersonalized" active-text="只看个性化" inline-prompt />
          <el-button type="primary" :loading="loading" @click="load">刷新</el-button>
        </div>
      </div>
      <el-alert v-if="mode === 'live'" type="info" :closable="false" style="margin-top: 12px"
                title="实时推荐基于当前评分矩阵现算（含解释）；离线推荐来自每日定时任务落表结果。" />
      <el-alert v-else-if="fallbackLive" type="info" :closable="false" style="margin-top: 12px"
                title="你的离线推荐尚未生成，已先展示实时推荐结果（含冷启动个性化）。" />
    </el-card>

    <div v-if="!loading && displayList.length === 0" style="margin-top: 16px">
      <el-empty v-if="dislikedIds.size > 0 && filteredList.length === 0"
                description="当前推荐已被全部屏蔽">
        <el-button type="primary" @click="restoreDisliked">恢复已屏蔽</el-button>
      </el-empty>
      <el-empty v-else-if="onlyPersonalized" description="暂无个性化推荐，请先在资源库选几门课或评分">
        <el-button type="primary" @click="$router.push('/resources')">浏览资源库</el-button>
      </el-empty>
      <el-empty v-else description="暂无推荐，请先在资源库选几门课" />
    </div>

    <el-row :gutter="12" style="margin-top: 14px" v-loading="loading">
      <template v-for="(item, idx) in displayList" :key="item.resourceId">
        <el-col v-if="item.algorithm === 'HOT' && (idx === 0 || displayList[idx - 1].algorithm !== 'HOT')"
                :span="24" class="hot-sep-col">
          <div class="hot-sep">以下为热门课程 · 完成选课或评分后可获得更精准的推荐</div>
        </el-col>
        <el-col :span="12">
          <el-card shadow="hover" :class="['rec-card', { 'rec-card-hot': item.algorithm === 'HOT' }]">
            <div class="rec-head">
              <span :class="['rank', { 'rank-hot': item.algorithm === 'HOT' }]">{{ item.rankNo }}</span>
              <span class="rec-title">{{ item.title }}</span>
              <el-tooltip :content="algDesc(item.algorithm)" placement="top">
                <el-tag size="small" :type="algType(item.algorithm)">{{ algLabel(item.algorithm) }}</el-tag>
              </el-tooltip>
            </div>
            <div class="meta">
              <el-tag size="small" type="info">{{ typeLabel(item.type) }}</el-tag>
              <span class="subject">{{ item.subject }}</span>
              <span v-if="item.teacherName" class="teacher">{{ item.teacherName }}</span>
              <el-tag v-if="item.difficulty" size="small" :type="difficultyTagType(item.difficulty)" effect="plain">
                {{ difficultyLabel(item.difficulty) }}
              </el-tag>
              <span v-if="gradeHint(item)" class="grade-hint muted">{{ gradeHint(item) }}</span>
              <el-tag v-if="isScoreShown(item)" size="small" type="success" effect="plain">
                匹配度 {{ Math.round(Number(item.score) * 100) }}%
              </el-tag>
              <el-tag v-else size="small" type="info" effect="plain">热门</el-tag>
            </div>
            <div v-if="item.description" class="desc" :title="item.description">{{ item.description }}</div>
            <div class="reason">
              <span class="reason-label">推荐理由</span> {{ item.reason }}
            </div>
            <ScoreBreakdownBar
              :ucf="Number(item.scoreUcf) || 0"
              :icf="Number(item.scoreIcf) || 0"
              :cb="Number(item.scoreCb) || 0"
            />
            <div class="actions">
              <el-button size="small" type="primary" :plain="!isEnrolled(item.resourceId)"
                         :loading="isLoading(item.resourceId)"
                         @click="toggleEnroll(item.resourceId)">
                {{ isEnrolled(item.resourceId) ? '已选' : '选课' }}
              </el-button>
              <el-button size="small" :type="isFavorite(item.resourceId) ? 'success' : ''"
                         :plain="!isFavorite(item.resourceId)"
                         :loading="isLoading(item.resourceId)"
                         @click="toggleFavorite(item.resourceId)">
                {{ isFavorite(item.resourceId) ? '已收藏' : '收藏' }}
              </el-button>
              <el-button size="small" link type="info" @click="hideItem(item, '不感兴趣')">不感兴趣</el-button>
              <el-button size="small" link type="info" @click="hideItem(item, '已学过')">已学过</el-button>
            </div>
          </el-card>
        </el-col>
      </template>
    </el-row>

    <el-dialog v-model="prefVisible" title="选择你的兴趣" width="500px"
               show-close :close-on-click-modal="false" :close-on-press-escape="true"
               @close="onPrefDialogClose">
      <p class="pref-intro">
        欢迎使用教育资源推荐系统！选几个你感兴趣的<b>兴趣标签</b>，我们会结合你的专业为你推荐更相关的课程。
      </p>
      <p class="pref-tip">选择的兴趣会用于内容推荐，可随时修改。</p>
      <el-form :model="prefForm" label-width="90px">
        <el-form-item label="兴趣标签">
          <el-select v-model="prefForm.tags" multiple filterable allow-create default-first-option
                     placeholder="选择或输入后回车，可填多个，如 算法、心理学" style="width: 100%">
            <el-option v-for="t in TAG_OPTIONS" :key="t" :value="t" :label="t" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button link type="info" @click="skipPref">跳过，稍后再选</el-button>
        <el-button type="primary" :loading="prefSaving" @click="savePref">保存并开始推荐</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { recommendationApi, behaviorApi, studentApi } from '../api'
import { useAuthStore } from '../stores/auth'
import ScoreBreakdownBar from '../components/ScoreBreakdownBar.vue'
import { useResourceActions } from '../composables/useResourceActions'
import { DIFFICULTY_LABEL, DIFFICULTY_TAG_TYPE, MIN_GRADE_LABEL } from '../constants/difficulty'

const auth = useAuthStore()
const userGrade = computed(() => {
  const g = auth.user?.grade
  return g === null || g === undefined ? null : Number(g)
})
const { isEnrolled, isFavorite, isLoading, toggleEnroll, toggleFavorite, syncFromItems } =
  useResourceActions()
const mode = ref('stored')
const k = ref(20)
const loading = ref(false)
const list = ref([])

// 不感兴趣 / 已学过：本地屏蔽集合（按学生隔离存储在 localStorage）
const dislikedIds = ref(new Set())
const filteredList = computed(() => list.value.filter(it => !dislikedIds.value.has(it.resourceId)))
const onlyPersonalized = ref(false)
const displayList = computed(() =>
  onlyPersonalized.value ? filteredList.value.filter(it => it.algorithm !== 'HOT') : filteredList.value
)

const prefVisible = ref(false)
const prefSaving = ref(false)
const fallbackLive = ref(false)
const prefForm = reactive({ tags: [] })

const TAG_OPTIONS = [
  '算法', '编程', '数据结构', '机器学习', '人工智能', 'Python',
  '数学', '统计', '物理', '化学', '心理学', '英语',
  '历史', '文学', '艺术', '设计', '经济', '管理', '医学', '网络'
]

function algLabel(a) {
  return { ITEM_CF: '物品协同', USER_CF: '用户协同', CONTENT: '内容匹配' }[a] || '热门'
}

function algDesc(a) {
  return {
    USER_CF: '基于和你学习偏好相近的同学的选课行为推荐',
    ITEM_CF: '基于“学过你已选课程的同学还选了哪些课”推荐',
    CONTENT: '基于课程知识点与你已学课程的相似度推荐',
    HOT: '当前热门课程推荐'
  }[a] || '当前热门课程推荐'
}

function typeLabel(t) {
  return { COURSE: '课程', VIDEO: '视频', EXERCISE: '习题', DOC: '文档' }[t] || t
}

function algType(a) {
  return { ITEM_CF: 'success', USER_CF: 'warning', CONTENT: 'primary' }[a] || 'info'
}

function isScoreShown(item) {
  return item.algorithm !== 'HOT' && Number(item.score) > 0
}

function difficultyLabel(d) {
  return DIFFICULTY_LABEL[d] || `难度 ${d}`
}

function difficultyTagType(d) {
  return DIFFICULTY_TAG_TYPE[d] || 'info'
}

function gradeHint(item) {
  if (userGrade.value === null) return ''
  const minG = item.minGrade === null || item.minGrade === undefined ? null : Number(item.minGrade)
  if (minG === null || minG <= userGrade.value) return ''
  return `建议${MIN_GRADE_LABEL[minG] || '大' + minG}及以上`
}

async function load() {
  loading.value = true
  fallbackLive.value = false
  try {
    if (mode.value === 'stored') {
      const res = await recommendationApi.stored()
      const stored = res.data || []
      // 新用户没有离线快照时，回退到实时推荐（含冷启动个性化）
      if (stored.length > 0) {
        list.value = stored
      } else {
        const live = await recommendationApi.me(k.value)
        list.value = live.data || []
        fallbackLive.value = true
      }
    } else {
      const res = await recommendationApi.me(k.value)
      list.value = res.data || []
    }
    // 推荐接口已返回 enrolled/favorited，直接同步状态，不再二次请求行为接口
    syncFromItems(list.value)
  } finally {
    loading.value = false
  }
}

function promptedKey() {
  const uid = JSON.parse(localStorage.getItem('user') || 'null')?.studentId || 'anon'
  return `profilePrompted_${uid}`
}

function dislikeKey() {
  const uid = JSON.parse(localStorage.getItem('user') || 'null')?.studentId || 'anon'
  return `dislike_${uid}`
}

function loadDisliked() {
  try {
    const raw = localStorage.getItem(dislikeKey())
    const arr = raw ? JSON.parse(raw) : []
    dislikedIds.value = new Set(Array.isArray(arr) ? arr.map(Number) : [])
  } catch {
    dislikedIds.value = new Set()
  }
}

function saveDisliked() {
  localStorage.setItem(dislikeKey(), JSON.stringify([...dislikedIds.value]))
}

function hideItem(item, label) {
  const next = new Set(dislikedIds.value)
  next.add(item.resourceId)
  dislikedIds.value = next
  saveDisliked()
  // 后端 behavior action 暂不支持 DISLIKE（ALLOWED_ACTIONS 仅 ENROLL/PLAY/ANSWER/FAVORITE），此处仅本地屏蔽
  ElMessage.info(`已标记「${label}」，不再出现在推荐中`)
}

function restoreDisliked() {
  const n = dislikedIds.value.size
  dislikedIds.value = new Set()
  localStorage.removeItem(dislikeKey())
  ElMessage.success(`已恢复 ${n} 个被屏蔽的资源`)
}

async function checkProfile() {
  if (localStorage.getItem(promptedKey())) return
  // 管理员账号不弹学生画像引导
  if (auth.isAdmin) {
    localStorage.setItem(promptedKey(), '1')
    return
  }
  const [meRes, behRes] = await Promise.all([studentApi.me(), behaviorApi.mine()])
  const me = meRes.data || {}
  const hasTags = !!(me.interestTags && String(me.interestTags).trim())
  const hasBehaviors = (behRes.data || []).length > 0
  // 已填兴趣或已有行为记录的老用户不再打扰（专业、年级在注册时已填写）
  if (hasTags || hasBehaviors) {
    localStorage.setItem(promptedKey(), '1')
    return
  }
  prefForm.tags = []
  prefVisible.value = true
}

async function savePref() {
  const tags = (prefForm.tags || []).map(t => String(t).trim()).filter(Boolean)
  if (tags.length === 0) {
    ElMessage.warning('请选择至少一个兴趣标签，或点击跳过')
    return
  }
  prefSaving.value = true
  try {
    await studentApi.updateMe({ interestTags: tags.join(',') })
    localStorage.setItem(promptedKey(), '1')
    prefVisible.value = false
    ElMessage.success('已保存，正在为你生成个性化推荐')
    mode.value = 'live'
    await load()
  } finally {
    prefSaving.value = false
  }
}

async function skipPref() {
  localStorage.setItem(promptedKey(), '1')
  prefVisible.value = false
  ElMessage.info('已跳过，稍后可在推荐页点「重新选择兴趣」再选')
}

function onPrefDialogClose() {
  localStorage.setItem(promptedKey(), '1')
}

async function reopenPref() {
  localStorage.removeItem(promptedKey())
  prefForm.tags = []
  try {
    const res = await studentApi.me()
    const raw = res.data?.interestTags || ''
    prefForm.tags = raw ? raw.split(/[,，]/).map(t => t.trim()).filter(Boolean) : []
  } catch (e) {
    prefForm.tags = []
  }
  prefVisible.value = true
}

onMounted(async () => {
  loadDisliked()
  await load()
  await checkProfile()
})
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; }
.right-actions { display: flex; gap: 8px; }
.pref-tip { margin: -8px 0 14px; font-size: 12px; color: #909399; }
.rec-card :deep(.el-card__body) { padding: 14px 16px; }
.rec-head { display: flex; align-items: center; gap: 8px; }
.rank { width: 22px; height: 22px; border-radius: 50%; background: #409eff; color: #fff;
  font-size: 12px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.rank-hot { color: #909399; background: #f4f4f5; }
.rec-card-hot .rec-title { color: #606266; }
.hot-sep-col { margin-bottom: 0; }
.hot-sep { display: flex; align-items: center; gap: 12px; font-size: 12px; color: #909399;
  text-align: center; margin: 4px 0 12px; }
.hot-sep::before, .hot-sep::after { content: ''; flex: 1; height: 1px; background: #dcdfe6; }
.rec-title { font-weight: 600; font-size: 15px; flex: 1; }
.meta { margin-top: 8px; display: flex; align-items: center; gap: 8px; font-size: 12px; color: #909399; }
.subject { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.teacher { font-size: 12px; color: #606266; white-space: nowrap; }
.muted { font-size: 12px; color: #909399; white-space: nowrap; }
.desc { margin-top: 6px; font-size: 12px; color: #909399; line-height: 1.5;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.reason { margin-top: 10px; padding: 8px 10px; background: #f4f9ff; border-left: 3px solid #409eff;
  font-size: 13px; color: #303133; line-height: 1.5; }
.reason-label { color: #409eff; font-weight: 600; }
.scores { margin-top: 8px; display: flex; gap: 6px; flex-wrap: wrap; }
.actions { margin-top: 10px; display: flex; gap: 6px; }
.pref-intro { font-size: 13px; color: #606266; line-height: 1.7; margin: 0 0 16px; }
</style>
