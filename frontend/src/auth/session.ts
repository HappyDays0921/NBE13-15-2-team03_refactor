import { login } from '../api/auth.ts'
import { reissue } from '../api/client.ts'
import { getMe, type Me } from '../api/users.ts'
import type { Role } from '../lib/labels.ts'
import { queryClient } from '../queryClient.ts'
import { authStore, type AuthUser } from './authStore.ts'

export function homeOf(role: Role): string {
  return role === 'HOST' ? '/host' : '/'
}

export function toAuthUser(me: Me): AuthUser {
  return { userId: me.userId, loginId: me.loginId, nickname: me.nickname, role: me.role }
}

let booting: Promise<void> | null = null
let signedOut = false

// 직접 로그아웃한 뒤인지 알려 준다. 이때는 로그인 뒤 원래 화면으로 되돌리지 않는다
export function leftBySignOut(): boolean {
  return signedOut
}

// 새로고침 뒤 Refresh 쿠키로 토큰과 사용자 정보를 되살린다
export function bootstrap(): Promise<void> {
  booting ??= reissue()
    .then(getMe)
    .then((me) => authStore.setUser(toAuthUser(me)))
    .catch(() => authStore.clear())
  return booting
}

// 로그인해 토큰과 사용자 정보를 저장한다
export async function signIn(loginId: string, password: string): Promise<AuthUser> {
  const data = await login(loginId, password)
  signedOut = false
  queryClient.clear()
  authStore.setToken(data.accessToken, data.accessTokenExpiresIn)
  const user = { ...data.user, loginId }
  authStore.setUser(user)
  return user
}

// 토큰과 캐시를 지운다
export function signOutLocal() {
  signedOut = true
  authStore.clear()
  queryClient.clear()
}
