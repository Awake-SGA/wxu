import { createRouter, createWebHistory } from 'vue-router'
import NotFound from '../views/NotFound.vue'

const routes = [
  { path: '/', redirect: '/recommend' },
  { path: '/login', name: 'login', component: () => import('../views/Login.vue'), meta: { title: '登录' } },
  { path: '/register', name: 'register', component: () => import('../views/Register.vue'), meta: { title: '注册' } },
  {
    path: '/',
    component: () => import('../layout/MainLayout.vue'),
    children: [
      { path: 'recommend', name: 'recommend', component: () => import('../views/Recommend.vue'), meta: { title: '为你推荐' } },
      { path: 'resources', name: 'resources', component: () => import('../views/Resources.vue'), meta: { title: '资源库' } },
      { path: 'my-courses', name: 'myCourses', component: () => import('../views/MyCourses.vue'), meta: { title: '我的课程' } },
      { path: 'profile', name: 'profile', component: () => import('../views/Profile.vue'), meta: { title: '个人中心' } },
      {
        path: 'admin/resources',
        name: 'adminResources',
        component: () => import('../views/admin/ResourceAdmin.vue'),
        meta: { title: '资源管理', admin: true }
      },
      {
        path: 'admin/recommend',
        name: 'adminRecommend',
        component: () => import('../views/admin/RecommendAdmin.vue'),
        meta: { title: '推荐管理', admin: true }
      },
      {
        path: 'admin/evaluation',
        name: 'adminEvaluation',
        component: () => import('../views/admin/EvaluationAdmin.vue'),
        meta: { title: '离线评测', admin: true }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: NotFound,
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const token = localStorage.getItem('token')
  const user = JSON.parse(localStorage.getItem('user') || 'null')
  if (to.meta.admin && user?.role !== 'ADMIN') {
    return '/recommend'
  }
  if (!token && to.name !== 'login' && to.name !== 'register' && to.name !== 'NotFound') {
    return '/login'
  }
  return true
})

router.afterEach((to) => {
  const title = to.meta?.title
  document.title = title ? `${title} · 大学生教育资源推荐系统` : '大学生教育资源推荐系统'
})

export default router
