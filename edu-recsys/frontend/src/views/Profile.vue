<template>
  <div>
    <el-row :gutter="14">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>基本信息</span>
              <el-button size="small" @click="openPwd">修改密码</el-button>
            </div>
          </template>
          <el-form :model="form" label-width="90px">
            <el-form-item label="用户名"><el-input v-model="form.username" disabled /></el-form-item>
            <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
            <el-form-item label="专业">
              <el-select v-model="form.major" filterable clearable placeholder="请选择专业" style="width: 100%">
                <el-option v-for="m in MAJORS" :key="m" :value="m" :label="m" />
              </el-select>
            </el-form-item>
            <el-form-item label="年级">
              <el-select v-model="form.grade" style="width: 100%" clearable>
                <el-option :value="1" label="大一" />
                <el-option :value="2" label="大二" />
                <el-option :value="3" label="大三" />
                <el-option :value="4" label="大四" />
              </el-select>
            </el-form-item>
            <el-form-item label="兴趣标签">
              <el-select v-model="form.tags" multiple filterable allow-create default-first-option
                         placeholder="选择或输入后回车，可填多个，如 算法、心理学" style="width: 100%">
                <el-option v-for="t in TAG_OPTIONS" :key="t" :value="t" :label="t" />
              </el-select>
            </el-form-item>
            <el-button type="primary" @click="save">保存</el-button>
          </el-form>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>我的行为（{{ filteredBehaviors.length }}）</span>
              <el-select v-model="actionFilter" clearable placeholder="全部类型" size="small" style="width: 110px">
                <el-option value="ENROLL" label="选课" />
                <el-option value="FAVORITE" label="收藏" />
                <el-option value="PLAY" label="观看" />
                <el-option value="ANSWER" label="答题" />
              </el-select>
            </div>
          </template>
          <el-table :data="pagedBehaviors" size="small" max-height="360">
            <el-table-column label="课程/资源" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">
                <span :title="row.resourceSubject">{{ row.resourceTitle || ('资源 #' + row.resourceId) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="行为" width="90">
              <template #default="{ row }">
                <el-tag size="small" :type="actionType(row.action)">{{ actionLabel(row.action) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="时间" width="170">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
          <el-pagination style="margin-top: 10px; justify-content: flex-end" size="small"
                         layout="total, prev, pager, next"
                         :total="filteredBehaviors.length"
                         v-model:current-page="behaviorPage"
                         :page-size="10" />
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="pwdVisible" title="修改密码" width="420px">
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="90px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirm">
          <el-input v-model="pwdForm.confirm" type="password" show-password autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPwd">确定修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { behaviorApi, studentApi } from '../api'
import { MAJORS } from '../constants/majors'

const TAG_OPTIONS = [
  '算法', '编程', '数据结构', '机器学习', '人工智能', 'Python',
  '数学', '统计', '物理', '化学', '心理学', '英语',
  '历史', '文学', '艺术', '设计', '经济', '管理', '医学', '网络'
]

const form = reactive({ username: '', realName: '', major: '', grade: null, tags: [] })
const behaviors = ref([])
const actionFilter = ref('')
const behaviorPage = ref(1)

const filteredBehaviors = computed(() => {
  if (!actionFilter.value) return behaviors.value
  return behaviors.value.filter(b => b.action === actionFilter.value)
})

const pagedBehaviors = computed(() => {
  const start = (behaviorPage.value - 1) * 10
  return filteredBehaviors.value.slice(start, start + 10)
})

watch(actionFilter, () => {
  behaviorPage.value = 1
})

async function load() {
  const [me, beh] = await Promise.all([studentApi.me(), behaviorApi.mine()])
  const data = me.data || {}
  form.username = data.username || ''
  form.realName = data.realName || ''
  form.major = data.major || ''
  form.grade = data.grade ?? null
  form.tags = (data.interestTags || '').split(/[,，]/).map(t => t.trim()).filter(Boolean)
  behaviors.value = beh.data || []
}

async function save() {
  await studentApi.updateMe({
    realName: form.realName,
    major: form.major,
    grade: form.grade,
    interestTags: (form.tags || []).join(',')
  })
  ElMessage.success('已保存')
}

const pwdVisible = ref(false)
const pwdSaving = ref(false)
const pwdFormRef = ref()
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '新密码至少 6 位', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.newPassword) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

function openPwd() {
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirm = ''
  pwdVisible.value = true
}

async function submitPwd() {
  if (pwdSaving.value) return
  const valid = await pwdFormRef.value.validate().catch(() => false)
  if (!valid) return
  pwdSaving.value = true
  try {
    await studentApi.changePassword({
      oldPassword: pwdForm.oldPassword,
      newPassword: pwdForm.newPassword
    })
    ElMessage.success('密码修改成功，下次请使用新密码登录')
    pwdVisible.value = false
  } catch (e) {
    ElMessage.error(e?.response?.data?.message || '修改密码失败')
  } finally {
    pwdSaving.value = false
  }
}

const ACTION_LABEL = {
  ENROLL: '选课',
  FAVORITE: '收藏',
  PLAY: '观看',
  ANSWER: '答题'
}

const ACTION_TYPE = {
  ENROLL: 'primary',
  FAVORITE: 'success',
  PLAY: 'warning',
  ANSWER: 'danger'
}

function actionLabel(a) {
  return ACTION_LABEL[a] || a
}

function actionType(a) {
  return ACTION_TYPE[a] || 'info'
}

function formatTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : ''
}

onMounted(load)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>