import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi } from '@/services/api'
import { setUnauthorizedHandler } from '@/services/apiClient'

export const ROLES = Object.freeze({
  MEMBER: 'MEMBER',
  LIBRARIAN: 'LIBRARIAN',
  ADMIN: 'ADMIN',
})

const TOKEN_KEY = 'libra-token'
const USER_KEY = 'libra-user'

function loadStoredUser() {
  try {
    const raw = window.localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export function dashboardRouteForRole(role) {
  if (role === ROLES.LIBRARIAN) return '/librarian/dashboard'
  if (role === ROLES.ADMIN) return '/admin/dashboard'
  return '/member/dashboard'
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref((() => {
    try {
      return window.localStorage.getItem(TOKEN_KEY)
    } catch {
      return null
    }
  })())
  const user = ref(loadStoredUser())
  const loading = ref(false)

  const role = computed(() => user.value?.role ?? null)
  const isAuthenticated = computed(() => Boolean(token.value && user.value))

  function persist(nextToken, nextUser) {
    token.value = nextToken
    user.value = nextUser
    try {
      if (nextToken) window.localStorage.setItem(TOKEN_KEY, nextToken)
      else window.localStorage.removeItem(TOKEN_KEY)
      if (nextUser) window.localStorage.setItem(USER_KEY, JSON.stringify(nextUser))
      else window.localStorage.removeItem(USER_KEY)
    } catch {
      // Ignore storage access errors
    }
  }

  async function login(email, password) {
    loading.value = true
    try {
      const res = await authApi.login({ email, password })
      persist(res.token, res.user)
      return res.user
    } finally {
      loading.value = false
    }
  }

  async function register(payload) {
    loading.value = true
    try {
      return await authApi.register(payload)
    } finally {
      loading.value = false
    }
  }

  async function fetchCurrentUser() {
    if (!token.value) return null
    const me = await authApi.me()
    persist(token.value, me)
    return me
  }

  function clearSession() {
    persist(null, null)
  }

  setUnauthorizedHandler(() => {
    clearSession()
  })

  return {
    token,
    user,
    role,
    loading,
    isAuthenticated,
    login,
    register,
    fetchCurrentUser,
    clearSession,
  }
})
