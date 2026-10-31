import { describe, expect, it } from 'vitest'
import { passwordError } from '../password'

describe('passwordError', () => {
  it('accepts 8+ chars with letters and digits', () => {
    expect(passwordError('Abc12345')).toBeNull()
  })

  it('rejects passwords shorter than 8 chars', () => {
    expect(passwordError('Ab1')).toContain('至少 8 位')
  })

  it('rejects letters-only passwords', () => {
    expect(passwordError('abcdefgh')).toContain('字母和数字')
  })

  it('rejects digits-only passwords', () => {
    expect(passwordError('12345678')).toContain('字母和数字')
  })

  it('rejects passwords longer than 30 chars', () => {
    expect(passwordError(`A1${'x'.repeat(29)}`)).toContain('最多 30 位')
  })
})
