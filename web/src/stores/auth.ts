import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as authApi from '@/api/auth'
import { TOKEN_KEY } from '@/api/http'
import type { LoginResult } from '@/api/types'

/**
 * 登录态：token 持久化到 localStorage，用户信息只在内存；
 * 刷新页面后由 ensureUser() 调用 /api/auth/me 恢复，避免把角色信息交给前端伪造。
 */
export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(localStorage.getItem(TOKEN_KEY))
  const user = ref<LoginResult | null>(null)
  const loading = ref(false)

  const isLogin = computed(() => Boolean(token.value))
  const isStudent = computed(() => user.value?.userType === 'STUDENT')
  const isTeacher = computed(() => user.value?.userType === 'TEACHER')
  const displayName = computed(() => user.value?.realName || user.value?.username || '未登录')

  async function login(username: string, password: string) {
    loading.value = true
    try {
      const result = await authApi.login({ username, password })
      token.value = result.token
      user.value = result
      if (result.token) {
        localStorage.setItem(TOKEN_KEY, result.token)
      }
      return result
    } finally {
      loading.value = false
    }
  }

  /** 刷新页面后恢复登录态；失败即清理 token。 */
  async function ensureUser() {
    if (!token.value) return null
    if (user.value) return user.value
    try {
      user.value = await authApi.getMe()
      return user.value
    } catch {
      clear()
      return null
    }
  }

  async function logout() {
    try {
      if (token.value) {
        await authApi.logout()
      }
    } catch {
      // 注销失败不阻塞前端清理，本地 token 必须立即失效。
    } finally {
      clear()
    }
  }

  function clear() {
    token.value = null
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
  }

  return {
    token,
    user,
    loading,
    isLogin,
    isStudent,
    isTeacher,
    displayName,
    login,
    ensureUser,
    logout,
    clear
  }
})