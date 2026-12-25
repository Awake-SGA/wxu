import http from './http'

export const authApi = {
  login: (data) => http.post('/auth/login', data),
  register: (data) => http.post('/auth/register', data)
}

export const studentApi = {
  me: () => http.get('/students/me'),
  updateMe: (data) => http.put('/students/me', data),
  changePassword: (data) => http.put('/students/me/password', data),
  list: () => http.get('/students')
}

export const resourceApi = {
  search: (params) => http.get('/resources', { params }),
  get: (id) => http.get(`/resources/${id}`),
  create: (data) => http.post('/resources', data),
  update: (id, data) => http.put(`/resources/${id}`, data),
  remove: (id) => http.delete(`/resources/${id}`),
  listConcepts: (id) => http.get(`/resources/${id}/concepts`),
  assignConcepts: (id, data) => http.put(`/resources/${id}/concepts`, data),
  listPrerequisites: (id) => http.get(`/resources/${id}/prerequisites`),
  assignPrerequisites: (id, data) => http.put(`/resources/${id}/prerequisites`, data)
}

export const teacherApi = {
  list: () => http.get('/teachers'),
  create: (data) => http.post('/teachers', data),
  update: (id, data) => http.put(`/teachers/${id}`, data),
  remove: (id) => http.delete(`/teachers/${id}`)
}

export const conceptApi = {
  list: () => http.get('/concepts'),
  create: (data) => http.post('/concepts', data),
  update: (id, data) => http.put(`/concepts/${id}`, data),
  remove: (id) => http.delete(`/concepts/${id}`)
}

export const behaviorApi = {
  record: (data) => http.post('/behaviors', data),
  mine: () => http.get('/behaviors/me'),
  enrolled: () => http.get('/behaviors/me/enrolled'),
  favorites: () => http.get('/behaviors/me/favorites'),
  cancelEnroll: (resourceId) => http.delete(`/behaviors/me/enrolled/${resourceId}`),
  cancelFavorite: (resourceId) => http.delete(`/behaviors/me/favorites/${resourceId}`)
}

export const ratingApi = {
  rate: (data) => http.post('/ratings', data),
  mine: () => http.get('/ratings/me')
}

export const recommendationApi = {
  me: (k = 10) => http.get('/recommendations/me', { params: { k } }),
  stored: () => http.get('/recommendations/me/stored'),
  rebuild: () => http.post('/recommendations/rebuild'),
  stats: () => http.get('/recommendations/stats')
}

export const evaluationApi = {
  run: (params) => http.post('/evaluation/run', null, { params }),
  grid: (params) => http.post('/evaluation/grid', null, { params })
}
