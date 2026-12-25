<template>
  <div class="auth-page">
    <el-card class="auth-card">
      <h2>大学生教育资源推荐系统</h2>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px"
               @submit.prevent="onSubmit">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" autocomplete="username" placeholder="如 admin 或 U_1547" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password
                    autocomplete="current-password" placeholder="MOOC 学生默认 123456" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="loading" style="width: 100%">登 录</el-button>
      </el-form>
      <div class="tips">
        没有账号？<router-link to="/register">立即注册</router-link>
        <template v-if="isDev">
          <br />{{ devTip }}
        </template>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const loading = ref(false)
const formRef = ref()
const form = reactive({ username: route.query.username || '', password: '' })

const isDev = computed(() => import.meta.env.DEV)
const devTip = import.meta.env.DEV
  ? '默认管理员：admin / admin123  |  导入学生：U_xxx / 123456'
  : ''

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 32, message: '用户名长度为 3-32 位', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少 6 位', trigger: 'blur' }
  ]
}

async function onSubmit() {
  if (loading.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await auth.login(form)
    ElMessage.success('登录成功')
    router.push(auth.isAdmin ? '/admin/recommend' : '/recommend')
  } catch (e) {
    const msg = e?.response?.data?.message || e?.response?.data?.error || '登录失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page { height: 100vh; display: flex; align-items: center; justify-content: center; background: #eef3f8; }
.auth-card { width: 400px; }
.auth-card h2 { text-align: center; font-size: 18px; margin-bottom: 18px; }
.auth-card :deep(.el-form-item__label) { white-space: nowrap; }
.tips { margin-top: 14px; font-size: 12px; color: #909399; line-height: 1.7; }
</style>
