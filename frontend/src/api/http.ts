import axios from 'axios'

const http = axios.create({
  baseURL: '/api',
  withCredentials: true,
  timeout: 30000,
})

const authPaths = ['/auth/login', '/auth/register', '/auth/me', '/auth/logout']
let redirectingToLogin = false

http.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status
    const requestUrl = String(error?.config?.url ?? '')
    const isAuthRequest = authPaths.some((path) => requestUrl.startsWith(path))
    const onLoginPage = window.location.pathname.startsWith('/login')

    if (status === 401 && !isAuthRequest && !onLoginPage) {
      if (!redirectingToLogin) {
        redirectingToLogin = true
        const redirect = window.location.pathname + window.location.search
        window.location.assign(`/login?redirect=${encodeURIComponent(redirect)}`)
      }
      return Promise.reject(new Error('登录已过期，请重新登录'))
    }

    const message =
      error?.response?.data?.message ??
      (error?.code === 'ECONNABORTED' ? '请求超时，请稍后重试' : '网络异常，请稍后重试')
    const normalized = new Error(message) as Error & { status?: number }
    normalized.status = status
    return Promise.reject(normalized)
  },
)

export default http
