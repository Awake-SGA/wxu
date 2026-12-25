<template>
  <div>
    <el-card shadow="never">
      <el-form :inline="true" :model="query">
        <el-form-item label="关键词"><el-input v-model="query.keyword" placeholder="课程名称" clearable @keyup.enter="load(1)" /></el-form-item>
        <el-form-item label="学科"><el-input v-model="query.subject" placeholder="如 计算机科学与技术" clearable /></el-form-item>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button type="success" @click="openEdit()">新增资源</el-button>
      </el-form>
    </el-card>

    <el-card shadow="never" style="margin-top: 14px">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="title" label="名称" min-width="200" show-overflow-tooltip />
        <el-table-column prop="type" label="类型" width="90">
          <template #default="{ row }">{{ typeLabel(row.type) }}</template>
        </el-table-column>
        <el-table-column prop="subject" label="学科" min-width="160" show-overflow-tooltip />
        <el-table-column prop="minGrade" label="最低年级" width="90" />
        <el-table-column prop="teacherName" label="教师" width="100" />
        <el-table-column label="操作" width="330">
          <template #default="{ row }">
            <el-button size="small" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" link type="warning" @click="openConcepts(row)">知识点</el-button>
            <el-button size="small" link type="success" @click="openPrereq(row)">先修</el-button>
            <el-button size="small" link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination style="margin-top: 14px; justify-content: flex-end"
                     layout="total, prev, pager, next" :total="total"
                     v-model:current-page="query.page" :page-size="query.size"
                     @current-change="load()" />
    </el-card>

    <!-- 编辑资源 -->
    <el-dialog v-model="editVisible" :title="editForm.id ? '编辑资源' : '新增资源'" width="560px">
      <el-form :model="editForm" label-width="90px">
        <el-form-item label="名称"><el-input v-model="editForm.title" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="editForm.type" style="width: 100%">
            <el-option value="COURSE" label="课程" />
            <el-option value="VIDEO" label="视频" />
            <el-option value="EXERCISE" label="习题" />
            <el-option value="DOC" label="文档" />
          </el-select>
        </el-form-item>
        <el-form-item label="学科"><el-input v-model="editForm.subject" /></el-form-item>
        <el-form-item label="难度(1-5)"><el-input-number v-model="editForm.difficulty" :min="1" :max="5" /></el-form-item>
        <el-form-item label="最低年级">
          <el-input-number v-model="editForm.minGrade" :min="1" :max="4" />
        </el-form-item>
        <el-form-item label="教师">
          <el-select v-model="editForm.teacherId" clearable filterable placeholder="选择教师" style="width: 100%">
            <el-option v-for="t in teachers" :key="t.id" :value="t.id" :label="`${t.id} - ${t.name}(${t.orgName || ''})`" />
          </el-select>
        </el-form-item>
        <el-form-item label="简介"><el-input v-model="editForm.description" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="editForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 知识点关联 -->
    <el-dialog v-model="conceptVisible" title="关联知识点（全量覆盖）" width="620px">
      <p class="hint">当前资源：{{ currentRow?.title }}（请输入知识点 ID 与权重）</p>
      <el-tag v-for="c in currentConcepts" :key="c.conceptId" closable style="margin: 3px"
              @close="removeConcept(c.conceptId)">
        {{ c.conceptId }}:{{ c.conceptName }} ({{ c.weight }})
      </el-tag>
      <el-divider />
      <el-form :inline="true">
        <el-input-number v-model="addConceptForm.conceptId" :min="1" placeholder="知识点ID" style="width: 140px" />
        <el-input-number v-model="addConceptForm.weight" :min="0.1" :max="5" :step="0.1" style="width: 130px; margin-left: 8px" />
        <el-button type="primary" style="margin-left: 8px" @click="addConcept">添加</el-button>
      </el-form>
      <template #footer>
        <el-button @click="conceptVisible = false">取消</el-button>
        <el-button type="primary" @click="saveConcepts">保存</el-button>
      </template>
    </el-dialog>

    <!-- 先修关系 -->
    <el-dialog v-model="prereqVisible" title="先修关系（全量覆盖）" width="620px">
      <p class="hint">当前资源：{{ currentRow?.title }}</p>
      <el-tag v-for="p in currentPrereqs" :key="p.prerequisiteId" closable type="warning" style="margin: 3px"
              @close="removePrereq(p.prerequisiteId)">
        {{ p.prerequisiteId }}:{{ p.prerequisiteTitle }} ({{ p.confidence }})
      </el-tag>
      <el-divider />
      <el-form :inline="true">
        <el-input-number v-model="addPrereqForm.prerequisiteId" :min="1" placeholder="先修资源ID" style="width: 160px" />
        <el-input-number v-model="addPrereqForm.confidence" :min="0.05" :max="1" :step="0.05" style="width: 130px; margin-left: 8px" />
        <el-button type="primary" style="margin-left: 8px" @click="addPrereq">添加</el-button>
      </el-form>
      <template #footer>
        <el-button @click="prereqVisible = false">取消</el-button>
        <el-button type="primary" @click="savePrereqs">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { conceptApi, resourceApi, teacherApi } from '../../api'

const query = reactive({ keyword: '', subject: '', page: 1, size: 10 })
const loading = ref(false)
const list = ref([])
const total = ref(0)

const teachers = ref([])

const editVisible = ref(false)
const editForm = reactive({})
const currentRow = ref(null)

const conceptVisible = ref(false)
const currentConcepts = ref([])
const addConceptForm = reactive({ conceptId: null, weight: 1.0 })

const prereqVisible = ref(false)
const currentPrereqs = ref([])
const addPrereqForm = reactive({ prerequisiteId: null, confidence: 0.5 })

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const res = await resourceApi.search(query)
    list.value = res.data.list
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function typeLabel(t) {
  return { COURSE: '课程', VIDEO: '视频', EXERCISE: '习题', DOC: '文档' }[t] || t || '-'
}

function openEdit(row) {
  if (row) {
    Object.assign(editForm, { ...row, teacherId: row.teacherId ?? null, status: row.status ?? 1 })
  } else {
    Object.assign(editForm, {
      id: null, title: '', type: 'COURSE', subject: '', difficulty: 1, minGrade: 1,
      teacherId: null, description: '', status: 1
    })
  }
  editVisible.value = true
}

async function saveEdit() {
  if (!editForm.title) {
    ElMessage.warning('请填写名称')
    return
  }
  const payload = {
    title: editForm.title, type: editForm.type, subject: editForm.subject,
    difficulty: editForm.difficulty, minGrade: editForm.minGrade,
    teacherId: editForm.teacherId, description: editForm.description,
    status: editForm.status, coverUrl: editForm.coverUrl, url: editForm.url
  }
  if (editForm.id) {
    await resourceApi.update(editForm.id, payload)
    ElMessage.success('已更新')
  } else {
    await resourceApi.create(payload)
    ElMessage.success('已新增')
  }
  editVisible.value = false
  load()
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除资源「${row.title}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await resourceApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

async function openConcepts(row) {
  currentRow.value = row
  const res = await resourceApi.listConcepts(row.id)
  currentConcepts.value = res.data || []
  conceptVisible.value = true
}

function addConcept() {
  if (!addConceptForm.conceptId) {
    ElMessage.warning('请输入知识点 ID')
    return
  }
  currentConcepts.value.push({
    conceptId: addConceptForm.conceptId, conceptName: '待保存', weight: addConceptForm.weight
  })
  addConceptForm.conceptId = null
  addConceptForm.weight = 1.0
}

function removeConcept(id) {
  currentConcepts.value = currentConcepts.value.filter((c) => c.conceptId !== id)
}

async function saveConcepts() {
  await resourceApi.assignConcepts(currentRow.value.id, {
    items: currentConcepts.value.map((c) => ({ conceptId: c.conceptId, weight: c.weight }))
  })
  ElMessage.success('知识点已保存')
  conceptVisible.value = false
}

async function openPrereq(row) {
  currentRow.value = row
  const res = await resourceApi.listPrerequisites(row.id)
  currentPrereqs.value = res.data || []
  prereqVisible.value = true
}

function addPrereq() {
  if (!addPrereqForm.prerequisiteId) {
    ElMessage.warning('请输入先修资源 ID')
    return
  }
  currentPrereqs.value.push({
    prerequisiteId: addPrereqForm.prerequisiteId, prerequisiteTitle: '待保存', confidence: addPrereqForm.confidence
  })
  addPrereqForm.prerequisiteId = null
  addPrereqForm.confidence = 0.5
}

function removePrereq(id) {
  currentPrereqs.value = currentPrereqs.value.filter((p) => p.prerequisiteId !== id)
}

async function savePrereqs() {
  await resourceApi.assignPrerequisites(currentRow.value.id, {
    items: currentPrereqs.value.map((p) => ({ prerequisiteId: p.prerequisiteId, confidence: p.confidence }))
  })
  ElMessage.success('先修关系已保存')
  prereqVisible.value = false
}

onMounted(async () => {
  load(1)
  const t = await teacherApi.list()
  teachers.value = t.data || []
})
</script>

<style scoped>
.hint { color: #909399; font-size: 13px; margin-bottom: 8px; }
</style>
