import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { behaviorApi } from '../api'

const ACTION_TYPE_LABEL = { ENROLL: '选课', FAVORITE: '收藏' }

export function useResourceActions() {
  const enrolledIds = ref(new Set())
  const favoriteIds = ref(new Set())
  const loadingIds = ref(new Set())

  function isEnrolled(id) {
    return enrolledIds.value.has(id)
  }

  function isFavorite(id) {
    return favoriteIds.value.has(id)
  }

  function isLoading(id) {
    return loadingIds.value.has(id)
  }

  function addTo(setRef, id) {
    const next = new Set(setRef.value)
    next.add(id)
    setRef.value = next
  }

  function removeFrom(setRef, id) {
    const next = new Set(setRef.value)
    next.delete(id)
    setRef.value = next
  }

  async function refresh() {
    const [e, f] = await Promise.all([behaviorApi.enrolled(), behaviorApi.favorites()])
    enrolledIds.value = new Set((e.data || []).map(r => r.resourceId))
    favoriteIds.value = new Set((f.data || []).map(r => r.resourceId))
  }

  /** 用推荐接口返回的 enrolled / favorited 字段直接初始化状态，避免二次请求 */
  function syncFromItems(items) {
    const eSet = new Set()
    const fSet = new Set()
    for (const it of items || []) {
      if (it.enrolled) eSet.add(it.resourceId)
      if (it.favorited) fSet.add(it.resourceId)
    }
    enrolledIds.value = eSet
    favoriteIds.value = fSet
  }

  async function toggleEnroll(id) {
    if (isLoading(id)) return
    const loadingNext = new Set(loadingIds.value)
    loadingNext.add(id)
    loadingIds.value = loadingNext
    try {
      if (isEnrolled(id)) {
        try {
          await ElMessageBox.confirm('确定取消选课吗？', '提示', { type: 'warning' })
        } catch {
          return
        }
        await behaviorApi.cancelEnroll(id)
        removeFrom(enrolledIds, id)
        ElMessage.success('已取消选课')
      } else {
        await behaviorApi.record({ resourceId: id, action: 'ENROLL', value: 1.0 })
        addTo(enrolledIds, id)
        ElMessage.success('已加入我的课程')
      }
    } finally {
      const next = new Set(loadingIds.value)
      next.delete(id)
      loadingIds.value = next
    }
  }

  async function toggleFavorite(id) {
    if (isLoading(id)) return
    const loadingNext = new Set(loadingIds.value)
    loadingNext.add(id)
    loadingIds.value = loadingNext
    try {
      if (isFavorite(id)) {
        try {
          await ElMessageBox.confirm('确定取消收藏吗？', '提示', { type: 'warning' })
        } catch {
          return
        }
        await behaviorApi.cancelFavorite(id)
        removeFrom(favoriteIds, id)
        ElMessage.success('已取消收藏')
      } else {
        await behaviorApi.record({ resourceId: id, action: 'FAVORITE', value: 1.0 })
        addTo(favoriteIds, id)
        ElMessage.success('已收藏')
      }
    } finally {
      const next = new Set(loadingIds.value)
      next.delete(id)
      loadingIds.value = next
    }
  }

  return { isEnrolled, isFavorite, isLoading, toggleEnroll, toggleFavorite, refresh, syncFromItems }
}
