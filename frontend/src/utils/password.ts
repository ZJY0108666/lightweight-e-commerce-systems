export const PASSWORD_MIN_LENGTH = 8
export const PASSWORD_MAX_LENGTH = 30

export function passwordError(value: string): string | null {
  if (value.length < PASSWORD_MIN_LENGTH) {
    return `密码至少 ${PASSWORD_MIN_LENGTH} 位`
  }
  if (value.length > PASSWORD_MAX_LENGTH) {
    return `密码最多 ${PASSWORD_MAX_LENGTH} 位`
  }
  if (!/[A-Za-z]/.test(value) || !/\d/.test(value)) {
    return '密码需同时包含字母和数字'
  }
  return null
}
