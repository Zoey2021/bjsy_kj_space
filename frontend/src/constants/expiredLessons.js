/**
 * 已过期课时：学生端显示「已过期」，不可再进入互动学习。
 *
 * 六年级上册必须用全册唯一课序号 lessonNo（第1课～第18课），
 * 禁止使用单元内 sortOrder（第8课在第二单元也是 1，会误伤）。
 * 四年级上册第1～9课按课名「第N课」收回，第一、二单元小测不收回。
 */

import {
  findG6UpLesson,
  isG6UpGradeName,
  isG6UpUnit1Quiz,
  parseG6UpLessonNo
} from './g6UpLessons'

/** 六年级上已收回的课序号（全册唯一 1～18） */
export const G6_UP_EXPIRED_LESSON_NOS = [1, 2, 3, 4]

export const EXPIRED_LESSON_RULES = [
  {
    id: 'g6-up-by-lesson-no',
    gradeNameIncludes: '六年级上',
    /** 仅这些全册课序号视为已过期 */
    lessonNos: G6_UP_EXPIRED_LESSON_NOS,
    label: '已过期',
    tip: '本课学习资源已收回，腾出空间给后续新课。完成记录仍保留，无需再学。'
  },
  {
    id: 'g4-up-lessons-1-9',
    gradeNameIncludes: '四年级上',
    /** 全册课名「第1课」到「第9课」。第10课及以后、单元小测都对不上。 */
    titlePattern: /^第[1-9]课/,
    label: '已过期',
    tip: '本课学习资源已收回，腾出空间给后续新课。完成记录仍保留，无需再学。'
  }
]

function ruleMatches(rule, lesson, gradeName = '') {
  if (!lesson || !rule) return false
  const grade = String(gradeName || lesson.gradeName || '')
  if (rule.gradeNameIncludes && !grade.includes(rule.gradeNameIncludes)) {
    return false
  }

  // 单元小测等非「第N课」不按 1～4 收回
  if (isG6UpUnit1Quiz(lesson)) {
    return false
  }

  if (isG6UpGradeName(grade) || isG6UpGradeName(lesson.gradeName)) {
    const ref = findG6UpLesson(lesson)
    const no = ref?.lessonNo ?? parseG6UpLessonNo(lesson.title)
    if (no == null) return false
    const nos = rule.lessonNos || []
    return nos.includes(no)
  }

  // 其他年级：如有 titlePattern / titleStartsWith 再匹配
  const title = String(lesson.title || '')
  if (rule.titlePattern instanceof RegExp) {
    return rule.titlePattern.test(title)
  }
  return (rule.titleStartsWith || []).some((p) => title.startsWith(p))
}

export function isExpiredLesson(lesson, gradeName = '') {
  return EXPIRED_LESSON_RULES.some((rule) => ruleMatches(rule, lesson, gradeName))
}

export function expiredLessonMeta(lesson, gradeName = '') {
  const rule = EXPIRED_LESSON_RULES.find((r) => ruleMatches(r, lesson, gradeName))
  if (!rule) return null
  return {
    label: rule.label || '已过期',
    tip: rule.tip || '本课资源已收回。'
  }
}
