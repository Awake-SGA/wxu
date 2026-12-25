<template>
  <el-container class="layout">
    <el-aside width="210px" class="aside">
      <div class="logo">教育资源推荐</div>
      <el-menu :default-active="$route.path" router background-color="#1f2d3d" text-color="#bfcbd9"
               active-text-color="#409eff">
        <el-menu-item index="/recommend">为你推荐</el-menu-item>
        <el-menu-item index="/resources">资源库</el-menu-item>
        <el-menu-item index="/my-courses">我的课程</el-menu-item>
        <el-menu-item index="/profile">个人中心</el-menu-item>
        <template v-if="auth.isAdmin">
          <el-menu-item index="/admin/resources">资源管理</el-menu-item>
          <el-menu-item index="/admin/recommend">推荐管理</el-menu-item>
          <el-menu-item index="/admin/evaluation">离线评测</el-menu-item>
        </template>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span class="title">{{ $route.meta.title }}</span>
        <div class="user-area">
          <el-tag size="small" type="info">{{ auth.user?.username }}</el-tag>
          <el-tag v-if="auth.isAdmin" size="small" type="warning">管理员</el-tag>
          <el-button link type="primary" @click="logout">退出</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()

function logout() {
  auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.layout { height: 100vh; }
.aside { background: #1f2d3d; }
.logo { color: #fff; font-size: 17px; font-weight: 600; padding: 18px 16px; text-align: center; }
.header { display: flex; align-items: center; justify-content: space-between; background: #fff; border-bottom: 1px solid #ebeef5; }
.title { font-size: 16px; font-weight: 600; }
.user-area { display: flex; align-items: center; gap: 8px; }
.main { background: #f5f7fa; padding: 16px; overflow: auto; }
</style>
