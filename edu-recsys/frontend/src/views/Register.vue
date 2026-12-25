<template>
  <div class="auth-page">
    <el-card class="auth-card">
      <template v-if="!registered">
        <h2>学生注册</h2>
        <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" @submit.prevent="onSubmit">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" autocomplete="username" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" show-password autocomplete="new-password" />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirm">
            <el-input v-model="form.confirm" type="password" show-password autocomplete="new-password" />
          </el-form-item>
          <el-form-item label="真实姓名" prop="realName">
            <el-input v-model="form.realName" autocomplete="name" />
          </el-form-item>
          <el-form-item label="专业" prop="major">
            <el-select v-model="form.major" filterable placeholder="请选择专业" style="width: 100%">
              <el-option v-for="m in MAJORS" :key="m" :value="m" :label="m" />
            </el-select>
          </el-form-item>
          <el-form-item label="年级" prop="grade">
            <el-select v-model="form.grade" placeholder="请选择年级" style="width: 100%">
              <el-option :value="1" label="大一" />
              <el-option :value="2" label="大二" />
              <el-option :value="3" label="大三" />
              <el-option :value="4" label="大四" />
            </el-select>
          </el-form-item>
          <el-form-item label="兴趣标签" prop="tags">
            <el-select v-model="form.tags" multiple filterable allow-create default-first-option
                       placeholder="输入后回车，可填多个，如 算法、心理学" style="width: 100%">
              <el-option v-for="t in TAG_OPTIONS" :key="t" :value="t" :label="t" />
            </el-select>
          </el-form-item>
          <el-button type="primary" native-type="submit" :loading="loading" style="width: 100%">注 册</el-button>
        </el-form>
        <div class="tips">已有账号？<router-link to="/login">返回登录</router-link></div>
      </template>
      <template v-else>
        <el-result icon="success" title="注册成功" :sub-title="`账号 ${form.username} 已创建，请前往登录`">
          <template #extra>
            <el-button type="primary" @click="goLogin">前往登录</el-button>
          </template>
        </el-result>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import { MAJORS } from '../constants/majors'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(false)
const registered = ref(false)
const formRef = ref()
const form = reactive({
  username: '',
  password: '',
  confirm: '',
  realName: '',
  major: '',
  grade: null,
  tags: []
})

const TAG_OPTIONS = [
  '算法', '编程', '数据结构', '机器学习', '人工智能', 'Python',
  '数学', '统计', '物理', '化学', '心理学', '英语',
  '历史', '文学', '艺术', '设计', '经济', '管理', '医学', '网络'
]

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 32, message: '用户名长度为 3-32 位', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少 6 位', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  major: [{ required: true, message: '请选择专业', trigger: 'change' }],
  grade: [{ required: true, message: '请选择年级', trigger: 'change' }]
}

async function onSubmit() {
  if (loading.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const payload = {
      username: form.username,
      password: form.password,
      realName: form.realName,
      major: form.major,
      grade: form.grade,
      interestTags: form.tags.join(',')
    }
    await auth.register(payload)
    registered.value = true
  } catch (e) {
    ElMessage.error(e?.response?.data?.message || '注册失败')
  } finally {
    loading.value = false
  }
}

function goLogin() {
  router.push({ path: '/login', query: { username: form.username } })
}
</script>

<style scoped>
.auth-page { height: 100vh; display: flex; align-items: center; justify-content: center; background: #eef3f8; }
.auth-card { width: 440px; }
.auth-card h2 { text-align: center; font-size: 18px; margin-bottom: 18px; }
.tips { margin-top: 14px; font-size: 12px; color: #909399; text-align: center; }
</style>