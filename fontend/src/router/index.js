import { createRouter, createWebHistory } from 'vue-router'
import { getMe } from '../api'
import LoginView from '../views/LoginView.vue'
import CasesView from '../views/CasesView.vue'
import NewCaseView from '../views/NewCaseView.vue'
import CaseWorkspace from '../views/CaseWorkspace.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', redirect: '/cases' },
    { path: '/login', component: LoginView, meta: { public: true } },
    { path: '/cases', component: CasesView },
    { path: '/cases/new', component: NewCaseView },
    { path: '/cases/:id', component: CaseWorkspace },
  ],
})

router.beforeEach(async (to) => {
  if (to.meta.public) return true
  try {
    await getMe()
    return true
  } catch {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
})

export default router
