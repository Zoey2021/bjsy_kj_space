/**
 * 六年级上册课时唯一标识（全册课序号 1～18）
 *
 * 唯一键：lessonNo（与课名「第N课」一致），不要用单元内 sortOrder。
 * 单元小测单独标识，不属于 1～18。
 */

/** @typedef {{ lessonNo: number, titlePrefix: string, titleHint: string, unit: number, lessonId?: number }} G6UpLessonRef */

/** @type {G6UpLessonRef[]} */
export const G6_UP_LESSONS = [
  { lessonNo: 1, titlePrefix: '第1课', titleHint: '算法与问题解决', unit: 1, lessonId: 143 },
  { lessonNo: 2, titlePrefix: '第2课', titleHint: '抽象与建模', unit: 1, lessonId: 144 },
  { lessonNo: 3, titlePrefix: '第3课', titleHint: '算法设计', unit: 1, lessonId: 145 },
  { lessonNo: 4, titlePrefix: '第4课', titleHint: '用程序设计语言描述算法', unit: 1, lessonId: 146 },
  { lessonNo: 5, titlePrefix: '第5课', titleHint: '算法执行', unit: 1, lessonId: 147 },
  { lessonNo: 6, titlePrefix: '第6课', titleHint: '猜数字', unit: 1, lessonId: 148 },
  { lessonNo: 7, titlePrefix: '第7课', titleHint: '人工智能辅助算法实现', unit: 1, lessonId: 149 },
  { lessonNo: 8, titlePrefix: '第8课', titleHint: '算法的多样性', unit: 2, lessonId: 150 },
  { lessonNo: 9, titlePrefix: '第9课', titleHint: '算法的评价方法', unit: 2, lessonId: 151 },
  { lessonNo: 10, titlePrefix: '第10课', titleHint: '韩信点兵', unit: 2, lessonId: 152 },
  { lessonNo: 11, titlePrefix: '第11课', titleHint: '筛选法', unit: 2, lessonId: 153 },
  { lessonNo: 12, titlePrefix: '第12课', titleHint: '人工智能解决', unit: 2, lessonId: 154 },
  { lessonNo: 13, titlePrefix: '第13课', titleHint: '在线生活中的算法', unit: 3, lessonId: 155 },
  { lessonNo: 14, titlePrefix: '第14课', titleHint: '智能寻路', unit: 3, lessonId: 173 },
  { lessonNo: 15, titlePrefix: '第15课', titleHint: '在线购物', unit: 3, lessonId: 174 },
  { lessonNo: 16, titlePrefix: '第16课', titleHint: '算法对生活的影响', unit: 3, lessonId: 156 },
  { lessonNo: 17, titlePrefix: '第17课', titleHint: '人机对话的实现', unit: 3, lessonId: 157 },
  { lessonNo: 18, titlePrefix: '第18课', titleHint: '对话机器人', unit: 3, lessonId: 175 }
]

export const G6_UP_UNIT1_QUIZ = {
  key: 'g6-up-unit1-quiz',
  titleIncludes: '第一单元小测',
  lessonId: 221,
  unit: 1
}

/** 从课名解析全册唯一课序号：第8课 → 8；非「第N课」返回 null */
export function parseG6UpLessonNo(title) {
  const m = String(title || '').trim().match(/^第(\d+)课/)
  if (!m) return null
  const no = Number(m[1])
  if (!Number.isFinite(no) || no < 1 || no > 18) return null
  return no
}

export function findG6UpLesson(lesson) {
  if (!lesson) return null
  const id = Number(lesson.id ?? lesson.lessonId)
  if (Number.isFinite(id) && id > 0) {
    const byId = G6_UP_LESSONS.find((x) => x.lessonId === id)
    if (byId) return byId
  }
  const no = parseG6UpLessonNo(lesson.title)
  if (no != null) {
    return G6_UP_LESSONS.find((x) => x.lessonNo === no) || null
  }
  return null
}

export function isG6UpUnit1Quiz(lesson) {
  const title = String(lesson?.title || '')
  if (title.includes(G6_UP_UNIT1_QUIZ.titleIncludes)) return true
  const id = Number(lesson?.id ?? lesson?.lessonId)
  return id === G6_UP_UNIT1_QUIZ.lessonId
}

/** 是否六年级上册（按年级名） */
export function isG6UpGradeName(gradeName = '') {
  return String(gradeName || '').includes('六年级上')
}
