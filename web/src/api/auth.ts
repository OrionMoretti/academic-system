import { request } from './http'
import type { LoginResult } from './types'

export interface LoginPayload {
  username: string
  password: string
}

/** POST /api/auth/login */
export function login(payload: LoginPayload): Promise<LoginResult> {
  return request<LoginResult>({
    url: '/auth/login',
    method: 'post',
    data: payload
  })
}

/** GET /api/auth/me */
export function getMe(): Promise<LoginResult> {
  return request<LoginResult>({ url: '/auth/me', method: 'get' })
}

/** POST /api/auth/logout */
export function logout(): Promise<void> {
  return request<void>({ url: '/auth/logout', method: 'post' })
}

/** PUT /api/auth/password（成功后旧 token 失效） */
export function changePassword(payload: { oldPassword: string; newPassword: string }): Promise<void> {
  return request<void>({ url: '/auth/password', method: 'put', data: payload })
}