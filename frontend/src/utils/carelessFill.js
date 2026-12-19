/** 判断学生是不是在乱填。正常的中文答案、公式、取件码不会被拦住。 */

const JUNK = /^(哈+|呵+|嘿+|啊+|嗯+|哦+|不知道+|随便写*|乱写+|乱填+|无|没有|111+|666+|233+|test|abc+|asdf+|qwer+|zxcv+|qwerty|asdfghjkl*|hjkl+)$/i

const ALLOW_LATIN = /^(max|sum|count|print|input|python|true|false|none|range|else|elif|while|for|def|int|str|list|and|or|not|pass|break|len|min)$/i

const KEY_ROWS = ['qwertyuiop', 'asdfghjkl', 'zxcvbnm']

function isKeyboardWalk(text) {
  const t = text.toLowerCase()
  if (t.length < 4) return false
  return KEY_ROWS.some((row) => {
    const rev = row.split('').reverse().join('')
    return row.includes(t) || rev.includes(t)
  })
}

export function isCarelessFill(raw) {
  const compact = String(raw || '').replace(/\s/g, '')
  if (compact.length < 2) return false
  if (JUNK.test(compact)) return true
  if (compact.length >= 3 && /^(.)\1+$/.test(compact)) return true
  if (/^[\d]+(-[\d]+)+$/.test(compact)) return false
  if (/^=/.test(compact) && /\d/.test(compact)) return false
  if (/[\u4e00-\u9fff]/.test(compact)) return false
  if (/^[a-z]{4,}$/i.test(compact)) {
    if (ALLOW_LATIN.test(compact)) return false
    if (!/[aeiou]/i.test(compact) || isKeyboardWalk(compact)) return true
  }
  if (/^\d{6,}$/.test(compact)) return true
  if (/^[^\u4e00-\u9fff\w]+$/.test(compact)) return true
  return false
}

export function hasCarelessAnswers(values) {
  const texts = (values || []).map((v) => String(v ?? '').trim()).filter(Boolean)
  if (texts.some(isCarelessFill)) return true
  if (texts.length >= 3 && new Set(texts).size === 1 && texts[0].length <= 2) return true
  return false
}
