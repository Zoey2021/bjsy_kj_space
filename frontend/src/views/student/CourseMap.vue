<template>
  <div class="map-page">
    <header class="page-header">
      <h1 class="page-title">课程内容</h1>
      <p class="page-sub">选择配套或校本教材，阅读电子课本或进入单元课时学习</p>
    </header>

    <div class="map-body">
    <!-- 配套课程：四个年级卡，每卡内上下册并排 -->
    <section class="panel panel-main">
      <h2 class="panel-title">配套课程</h2>
      <el-row :gutter="12" class="grade-row">
        <el-col
          v-for="g in visibleMainGroups"
          :key="g.key"
          :span="6"
        >
          <div
            class="grade-card"
            :class="{
              'grade-card-active': gradeAccess(g.key) === 'active',
              'grade-card-completed': gradeAccess(g.key) === 'completed',
              'grade-card-locked': gradeAccess(g.key) === 'not_started'
            }"
          >
            <button
              v-if="gradeBadge(g.key)"
              type="button"
              class="grade-badge"
              :class="'grade-badge-' + gradeBadge(g.key).type"
              :title="gradeBadge(g.key).type === 'completed' ? '查看成绩' : ''"
              @click.stop="onBadgeClick(g)"
            >
              {{ gradeBadge(g.key).label }}
            </button>
            <div class="grade-card-head">
              <button
                v-if="showPretest(g.key)"
                type="button"
                class="pretest-btn"
                @click.stop="openPretest(g.key)"
              >前测</button>
              <span>{{ g.cardTitle }}</span>
            </div>
            <div class="dual-covers">
              <div
                v-for="slot in g.slots"
                :key="slot.book.id"
                class="book-slot"
                :class="{ 'book-slot-locked': !canOpenVolume(g.key, slot.volume) }"
                @click="openBook(g.key, slot.book)"
              >
                <div class="book-thumb">
                  <img v-if="slot.book.coverUrl" :src="courseCoverSrc(slot.book.coverUrl)" :alt="slot.book.name" loading="lazy" decoding="async" />
                  <div v-else class="thumb-placeholder">封面</div>
                  <div v-if="!canOpenVolume(g.key, slot.volume)" class="slot-mask">
                    {{ volumeLockText(g.key, slot.volume) }}
                  </div>
                </div>
                <div class="book-label">{{ slot.book.name }}</div>
              </div>
            </div>
          </div>
        </el-col>
      </el-row>
    </section>

    <!-- 校本课程：按系列分组展示 + 融合探究课程 -->
    <section class="panel panel-school">
      <h2 class="panel-title">校本课程</h2>
      <el-row :gutter="12" class="grade-row">
        <el-col
          v-for="series in schoolSeriesGroups"
          :key="series.key"
          :span="6"
        >
          <div class="grade-card grade-card-school">
            <div class="grade-card-head">{{ series.cardTitle }}</div>
            <div class="dual-covers">
              <div
                v-for="book in series.books"
                :key="book.id"
                class="book-slot"
                :class="{ 'book-slot-locked': !schoolBookOpen(book) }"
                @click="openSchoolBook(book)"
              >
                <div class="book-thumb school-thumb">
                  <img v-if="book.coverUrl" :src="courseCoverSrc(book.coverUrl)" :alt="book.name" loading="lazy" decoding="async" />
                  <div v-else class="thumb-placeholder school-ph">本</div>
                  <div v-if="!schoolBookOpen(book)" class="slot-mask">{{ schoolLockText(book) }}</div>
                </div>
                <div class="book-label">{{ book.name }}</div>
              </div>
            </div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="grade-card grade-card-school">
            <div class="grade-card-head">{{ integratedInquiry.cardTitle }}</div>
            <div class="dual-covers">
              <div
                v-for="slot in integratedInquiry.slots"
                :key="slot.key"
                class="book-slot"
                :class="{ 'book-slot-locked': !slot.ready }"
                @click="openInquirySlot(slot)"
              >
                <div class="book-thumb school-thumb">
                  <img :src="courseCoverSrc(slot.coverUrl)" :alt="slot.label" loading="lazy" decoding="async" />
                  <div v-if="!slot.ready" class="slot-mask">资源正在建设中</div>
                </div>
                <div class="book-label">{{ slot.label }}</div>
              </div>
            </div>
          </div>
        </el-col>
      </el-row>
    </section>
    </div>

    <el-dialog
      v-model="gradeResultVisible"
      :title="gradeResultTitle + ' · 成绩'"
      width="360px"
      align-center
      append-to-body
      class="grade-result-dialog"
    >
      <div class="grade-result-body">
        <p><span class="result-label">上册</span><span class="result-value">{{ gradeResultUp }}</span></p>
        <p><span class="result-label">下册</span><span class="result-value">{{ gradeResultDown }}</span></p>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getTextbooks, getMe } from '../../api'
import { groupSchoolTextbooks, provincialCourseUrl, openProvincialCourse } from '../../utils/schoolTextbooks'
import { resolveTextbookPdfUrl } from '../../utils/textbookPdf'
import { INTEGRATED_INQUIRY_COURSE } from '../../constants/pblModule'
import { courseCoverSrc } from '../../utils/courseCover'
import {
  detectEnrollmentYear,
  getGradeAccess,
  getGradeBadge,
  canOpenBookVolume,
  isDownVolumeLocked,
  getDefaultGradeScores,
  GRADE_ACCESS
} from '../../utils/cohortGradeAccess'

const router = useRouter()
const mainBooks = ref([])
const schoolBooks = ref([])
const enrollmentYear = ref(null)
const gradeResultVisible = ref(false)
const gradeResultTitle = ref('')
const gradeResultUp = ref('优秀')
const gradeResultDown = ref('优秀')

/** 按「X年级上/下册」聚成四个年级卡，与版式图一致 */
const mainGradeGroups = computed(() => {
  const books = [...mainBooks.value].sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0))
  const order = ['三年级', '四年级', '五年级', '六年级']
  const byGrade = {}
  for (const g of order) {
    byGrade[g] = { key: g, cardTitle: `${g}课程`, up: null, down: null }
  }
  for (const b of books) {
    const m = String(b.name || '').match(/^(.+?)(上|下)册$/)
    if (!m) continue
    const gradePrefix = m[1]
    const vol = m[2]
    if (!byGrade[gradePrefix]) continue
    if (vol === '上') byGrade[gradePrefix].up = b
    if (vol === '下') byGrade[gradePrefix].down = b
  }
  return order
    .filter((g) => byGrade[g].up || byGrade[g].down)
    .map((g) => {
      const row = byGrade[g]
      const slots = []
      if (row.up) slots.push({ book: row.up, volume: '上' })
      if (row.down) slots.push({ book: row.down, volume: '下' })
      return { key: g, cardTitle: row.cardTitle, slots }
    })
})

const schoolSeriesGroups = computed(() => groupSchoolTextbooks(schoolBooks.value))
const integratedInquiry = INTEGRATED_INQUIRY_COURSE
const visibleMainGroups = computed(() => mainGradeGroups.value)

const gradeAccess = (gradeKey) => getGradeAccess(enrollmentYear.value, gradeKey)

const gradeBadge = (gradeKey) => getGradeBadge(enrollmentYear.value, gradeKey)

const canOpenVolume = (gradeKey, volume) => canOpenBookVolume(enrollmentYear.value, gradeKey, volume)

const volumeLockText = (gradeKey, volume) => {
  if (isDownVolumeLocked(gradeKey, volume)) return '暂未开放'
  if (gradeAccess(gradeKey) === GRADE_ACCESS.COMPLETED) return '已完成'
  return '尚未开始'
}

const schoolBookReady = (book) => {
  if (book?.hasResource === true) return true
  if (book?.hasResource === false) return false
  return !!resolveTextbookPdfUrl(book)
}

const schoolBookOpen = (book) => !!provincialCourseUrl(book) || schoolBookReady(book)

const schoolLockText = () => '资源正在建设中'

const showPretest = (gradeKey) => {
  const year = String(enrollmentYear.value)
  // 四年级前测先对学生端隐藏，教师端入口保留
  if (gradeKey === '四年级') return false
  if (gradeKey === '六年级') return year === '2021'
  return false
}

const openPretest = (gradeKey) => {
  if (gradeKey === '六年级') {
    router.push('/student/pretest/g6')
    return
  }
  router.push('/student/pretest/g4')
}

const onBadgeClick = (group) => {
  if (gradeAccess(group.key) !== GRADE_ACCESS.COMPLETED) return
  openGradeResult(group)
}

const openGradeResult = (group) => {
  const scores = getDefaultGradeScores(group.key)
  gradeResultTitle.value = group.cardTitle
  gradeResultUp.value = scores.up
  gradeResultDown.value = scores.down
  gradeResultVisible.value = true
}

onMounted(async () => {
  let meRes = { data: {} }
  try {
    // 配套课与个人信息先返回，校本列表并行但不阻塞首屏
    const mainPromise = getTextbooks('MAIN')
    const schoolPromise = getTextbooks('SCHOOL')
    meRes = await getMe().catch(() => ({ data: {} }))
    const main = await mainPromise
    mainBooks.value = main.data || []
    schoolPromise.then((school) => {
      schoolBooks.value = school.data || []
    }).catch(() => {})
  } catch {
    /* 拦截器已提示 */
  }
  const profile = meRes.data || {}
  enrollmentYear.value = detectEnrollmentYear(profile)
  if (profile.username) localStorage.setItem('username', profile.username)
  if (profile.realName) localStorage.setItem('realName', profile.realName)
  if (profile.className) localStorage.setItem('className', profile.className)
  if (enrollmentYear.value) {
    localStorage.setItem('enrollmentYear', enrollmentYear.value)
  }
})

const openBook = (gradeKey, book) => {
  const volume = book?.name ? String(book.name).match(/(上|下)册$/)?.[1] : null
  const access = gradeAccess(gradeKey)
  if (access === GRADE_ACCESS.COMPLETED) {
    ElMessage.info('该年级课程已完成，点击右上角「已完成」查看成绩')
    return
  }
  if (access === GRADE_ACCESS.NOT_STARTED) {
    ElMessage.info('该年级课程尚未开始')
    return
  }
  if (!canOpenVolume(gradeKey, volume)) {
    ElMessage.info('下册内容暂未开放')
    return
  }
  router.push(`/student/textbook/${book.id}`)
}

const openSchoolBook = (book) => {
  const external = provincialCourseUrl(book)
  if (external) {
    openProvincialCourse(external)
    return
  }
  if (!schoolBookReady(book)) {
    ElMessage.info('资源正在建设中')
    return
  }
  router.push(`/student/textbook/${book.id}`)
}

const openInquirySlot = (slot) => {
  if (!slot.ready) {
    ElMessage.info('资源正在建设中')
    return
  }
  router.push(slot.studentRoute)
}
</script>

<style scoped>
.map-page {
  height: auto;
  min-height: 100%;
  overflow: visible;
  display: flex;
  flex-direction: column;
  max-width: none;
  margin: 0;
  padding: 0 0 12px;
  width: 100%;
  box-sizing: border-box;
}

.page-header {
  flex-shrink: 0;
  margin-bottom: 8px;
}
.page-title {
  margin: 0 0 2px;
  font-size: 20px;
  font-weight: 700;
  color: #1e293b;
  letter-spacing: 0.02em;
}
.page-sub {
  margin: 0;
  font-size: 12px;
  color: #64748b;
}

.map-body {
  flex: none;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.panel {
  flex: none;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: rgba(255, 255, 255, 0.62);
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 22px;
  padding: 12px 14px 16px;
  margin-bottom: 0;
  box-shadow: 0 12px 36px rgba(15, 23, 42, 0.06);
  -webkit-backdrop-filter: saturate(160%) blur(16px);
  backdrop-filter: saturate(160%) blur(16px);
  overflow: visible;
}
.panel-main {
  box-shadow: inset 0 3px 0 #4f46e5, 0 12px 36px rgba(15, 23, 42, 0.06);
}
.panel-school {
  box-shadow: inset 0 3px 0 #0d9488, 0 12px 36px rgba(15, 23, 42, 0.06);
  background: rgba(240, 253, 250, 0.62);
  border-color: #d1e7dd;
}

.panel-title {
  flex-shrink: 0;
  margin: 0 0 8px;
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
}
.panel-main .panel-title {
  color: #1e40af;
}
.panel-school .panel-title {
  color: #0f766e;
}

.grade-row {
  flex: none;
  min-height: 0;
  height: auto;
  align-items: stretch;
  flex-wrap: wrap !important;
}
.grade-row :deep(.el-col) {
  display: flex;
  height: auto;
  min-height: 0;
  margin-bottom: 10px;
}

.grade-card {
  position: relative;
  width: 100%;
  height: auto;
  min-height: 240px;
  display: flex;
  flex-direction: column;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 18px;
  padding: 8px 8px 10px;
  overflow: hidden;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.75);
  transition: box-shadow 0.2s;
}
.grade-card:hover {
  box-shadow: 0 6px 20px rgba(37, 99, 235, 0.12);
}
.grade-card-active {
  border-color: #60a5fa;
  box-shadow: inset 0 0 0 1px rgba(37, 99, 235, 0.12);
}
.grade-card-completed {
  border-color: #86efac;
}
.grade-card-locked {
  opacity: 0.82;
  background: linear-gradient(165deg, #f8fafc 0%, #f1f5f9 100%);
  border-color: #e2e8f0;
}
.grade-card-locked:hover {
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.75);
}
.grade-card-head {
  position: relative;
  flex-shrink: 0;
  text-align: center;
  font-size: 14px;
  font-weight: 700;
  color: #0c4a6e;
  margin-bottom: 8px;
  padding-bottom: 6px;
  border-bottom: 1px dashed #94a3b8;
}
.pretest-btn {
  position: absolute;
  left: 4px;
  top: 50%;
  transform: translateY(-70%);
  border: none;
  border-radius: 999px;
  padding: 2px 8px;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #2563eb, #1d4ed8);
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(37, 99, 235, 0.28);
}
.pretest-btn:hover {
  background: linear-gradient(135deg, #1d4ed8, #1e40af);
}
.grade-card-locked .grade-card-head {
  color: #64748b;
}

.grade-badge {
  position: absolute;
  top: 8px;
  right: 8px;
  z-index: 2;
  font-size: 10px;
  font-weight: 700;
  padding: 3px 7px;
  border-radius: 999px;
  border: 1px solid transparent;
}
.grade-badge-completed {
  border-color: #86efac;
  background: rgba(255, 255, 255, 0.92);
  color: #15803d;
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(22, 163, 74, 0.15);
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}
.grade-badge-completed:hover {
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(22, 163, 74, 0.22);
  background: #f0fdf4;
}
.grade-badge-not_started {
  border-color: #cbd5e1;
  background: rgba(255, 255, 255, 0.92);
  color: #64748b;
  cursor: default;
}

.grade-result-body {
  padding: 4px 0 8px;
}
.grade-result-body p {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 0 0 12px;
  padding: 12px 14px;
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  border-radius: 10px;
  font-size: 15px;
}
.grade-result-body p:last-child {
  margin-bottom: 0;
}
.result-label {
  color: #64748b;
  font-weight: 600;
}
.result-value {
  color: #15803d;
  font-weight: 700;
}

.dual-covers {
  flex: 1;
  min-height: 180px;
  display: flex;
  gap: 8px;
  justify-content: center;
}
.book-slot {
  flex: 1;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  cursor: pointer;
  text-align: center;
  border-radius: 10px;
  padding: 2px;
  transition: background 0.2s;
}
.book-slot:hover {
  background: rgba(255, 255, 255, 0.65);
}
.book-slot-locked {
  cursor: not-allowed;
  opacity: 0.65;
}
.book-slot-locked:hover {
  background: transparent;
}

.book-thumb {
  position: relative;
  flex: none;
  height: 168px;
  min-height: 168px;
  width: 100%;
  margin: 0 auto 4px;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid #cbd5e1;
  background: #fff;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.06);
}
.slot-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 8px;
  text-align: center;
  font-size: 12px;
  font-weight: 700;
  line-height: 1.35;
  color: #fff;
  background: rgba(15, 23, 42, 0.55);
  letter-spacing: 0.04em;
}
.book-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.thumb-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  color: #64748b;
  background: linear-gradient(145deg, #f1f5f9, #e2e8f0);
}
.school-thumb {
  border-color: #99f6e4;
  background: linear-gradient(165deg, #0c4a6e 0%, #164e63 50%, #ecfdf5 100%);
}
.school-thumb img {
  object-fit: contain;
  object-position: center top;
}
.school-ph {
  background: linear-gradient(145deg, #ecfdf5, #d1fae5);
  color: #0f766e;
  font-size: 22px;
  font-weight: 700;
}

.book-label {
  flex-shrink: 0;
  font-size: 11px;
  font-weight: 600;
  color: #334155;
  line-height: 1.3;
  word-break: break-all;
}

.grade-card-school {
  background: linear-gradient(165deg, #ecfdf5 0%, #d1fae5 40%, #f8fafc 100%);
  border-color: #99f6e4;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.75);
}
.grade-card-school:hover {
  box-shadow: 0 6px 20px rgba(13, 148, 136, 0.12);
}
.grade-card-school .grade-card-head {
  color: #115e59;
  border-bottom-color: #5eead4;
}
.panel-school-empty {
  border-top-color: #94a3b8;
  background: #fafbfc;
}
</style>
