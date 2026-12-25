/** 校本封面压缩后换新地址，避免浏览器继续用 30 天缓存里的旧大图。 */
const SCHOOL_COVER_VER = '20261225a'

export function courseCoverSrc(url) {
  const value = String(url || '').trim()
  if (!value) return ''
  if (!value.includes('/course-covers/')) return value
  if (/\/course-covers\/grade\d/.test(value)) return value
  if (/[?&]v=/.test(value)) return value
  return value + (value.includes('?') ? '&' : '?') + 'v=' + SCHOOL_COVER_VER
}
