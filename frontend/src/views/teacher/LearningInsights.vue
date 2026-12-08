<template>
  <div class="insights-page" v-loading="loading">
    <header class="insights-header">
      <div class="header-main">
        <h1>学情看板</h1>
        <p>与「班级学情」分开：班级看完成率，点选学生看个人学习数据。首期支持第6课、第7课、第一单元小测。</p>
      </div>
      <div class="header-filters">
        <el-select v-model="classId" placeholder="选择班级" filterable style="width:200px" @change="onClassOrLessonChange">
          <el-option v-for="c in classes" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select v-model="lessonId" placeholder="选择课时" filterable style="width:280px" @change="onClassOrLessonChange">
          <el-option
            v-for="l in lessons"
            :key="l.lessonId"
            :label="l.title"
            :value="l.lessonId"
          />
        </el-select>
        <button type="button" class="action-btn indigo" :disabled="!classId || !lessonId" @click="reloadClass">刷新</button>
        <button
          type="button"
          class="action-btn mint"
          :disabled="!classId || !lessonId || exporting"
          @click="doExport"
        >
          {{ exportLabel }}
        </button>
      </div>
    </header>

    <div class="insights-body">
      <el-alert
        v-if="classesReady && !classes.length"
        type="info"
        show-icon
        :closable="false"
        title="暂无任课班级。请先在学校管理中匹配班级。"
      />

      <el-alert
        v-else-if="!classId || !lessonId"
        type="info"
        show-icon
        :closable="false"
        title="请选择班级与课时。"
      />

      <template v-else>
        <div class="view-tabs">
          <button type="button" class="view-tab" :class="{ on: viewMode === 'class' }" @click="viewMode = 'class'">
            班级层面 · 完成率
          </button>
          <button type="button" class="view-tab" :class="{ on: viewMode === 'student' }" @click="goStudentView()">
            学生层面 · 个人数据
          </button>
        </div>

        <!-- ========== 班级层面 ========== -->
        <template v-if="viewMode === 'class' && data">
          <div class="summary-bar">
            <div class="sum-item" v-for="item in rateKpis" :key="item.label">
              <span>{{ item.label }}</span>
              <b>{{ item.value }}</b>
              <em v-if="item.sub">{{ item.sub }}</em>
            </div>
          </div>

          <div v-if="data.kind === 'activity'" class="panel">
            <div class="panel-head">
              <h2>探究完成率</h2>
              <p class="hint">{{ data.className }} · {{ data.title }}</p>
            </div>
            <div class="rate-list">
              <div v-for="a in (data.inquiryStats || [])" :key="a.index" class="rate-row">
                <div class="rate-meta">
                  <strong>{{ a.title }}</strong>
                  <span>{{ a.doneCount }} 人 · {{ a.rate }}%</span>
                </div>
                <div class="rate-bar"><i :style="{ width: Math.min(100, a.rate || 0) + '%' }" /></div>
              </div>
            </div>
          </div>

          <div v-if="data.kind === 'unit_quiz'" class="panel">
            <div class="panel-head">
              <h2>等级分布</h2>
              <p class="hint">已批改学生</p>
            </div>
            <div class="chip-row">
              <div v-for="lv in levelChips" :key="lv.key" class="chip" :class="'lv-' + lv.key">
                <strong>{{ lv.key }} 档</strong>
                <span>{{ lv.count }} 人</span>
              </div>
            </div>
          </div>

          <div v-if="data.kind === 'unit_quiz' && (data.domains || []).length" class="panel">
            <div class="panel-head"><h2>六域得分率</h2></div>
            <div class="rate-list">
              <div v-for="d in data.domains" :key="d.domain" class="rate-row">
                <div class="rate-meta">
                  <strong>{{ d.domain }} · {{ d.name }}</strong>
                  <span>{{ d.correctRate == null ? '—' : d.correctRate + '%' }}</span>
                </div>
                <div class="rate-bar">
                  <i :style="{ width: (d.correctRate == null ? 0 : Math.min(100, d.correctRate)) + '%' }" />
                </div>
              </div>
            </div>
          </div>

          <div v-if="weakList.length" class="panel">
            <div class="panel-head">
              <h2>{{ data.kind === 'unit_quiz' ? '难倒题' : '薄弱点 · 课堂小测' }}</h2>
              <p class="hint">按错题率从高到低</p>
            </div>
            <el-table :data="weakList" stripe size="small" class="soft-table">
              <el-table-column prop="questionId" label="题号" width="90" />
              <el-table-column prop="stem" label="题目" min-width="220" show-overflow-tooltip />
              <el-table-column label="错题率" width="100">
                <template #default="{ row }">{{ row.wrongRate }}%</template>
              </el-table-column>
              <el-table-column label="答错/作答" width="110">
                <template #default="{ row }">{{ row.wrongCount }}/{{ row.answeredCount }}</template>
              </el-table-column>
            </el-table>
          </div>

          <div class="panel" v-if="concernList.length">
            <div class="panel-head">
              <h2>关注名单</h2>
              <p class="hint">点击姓名进入该生个人数据</p>
            </div>
            <div class="name-tags">
              <button
                v-for="s in concernList"
                :key="s.studentId + '-' + (s.reason || '')"
                type="button"
                class="name-tag clickable"
                @click="openStudent(s.studentId)"
              >
                {{ s.realName }}
                <em v-if="s.reason">{{ s.reason }}</em>
              </button>
            </div>
          </div>

          <div class="panel">
            <div class="panel-head">
              <h2>学生一览</h2>
              <p class="hint">点击「查看」进入学生层面</p>
            </div>

            <el-table
              v-if="data.kind === 'activity'"
              :data="data.students || []"
              stripe
              size="small"
              class="soft-table"
              :row-class-name="rowClass"
            >
              <el-table-column label="学号" width="70">
                <template #default="{ row }">{{ row.studentNo || '—' }}</template>
              </el-table-column>
              <el-table-column prop="realName" label="姓名" width="100" />
              <el-table-column label="探究" width="100">
                <template #default="{ row }">{{ row.inquiryDone }}/{{ row.inquiryTotal }}</template>
              </el-table-column>
              <el-table-column label="小测" width="100">
                <template #default="{ row }">
                  <span v-if="!row.quizSubmitted">未交</span>
                  <span v-else>{{ row.quizPercent == null ? '已交' : row.quizPercent + '%' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="评价" width="80">
                <template #default="{ row }">{{ row.evaluationSubmitted ? '已交' : '未交' }}</template>
              </el-table-column>
              <el-table-column label="关注" min-width="110">
                <template #default="{ row }">
                  <span v-if="row.concern" class="warn">{{ row.concern }}</span>
                  <span v-else class="ok">正常</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="90" fixed="right">
                <template #default="{ row }">
                  <button type="button" class="link-btn" @click="openStudent(row.studentId)">查看</button>
                </template>
              </el-table-column>
            </el-table>

            <el-table
              v-else
              :data="data.students || []"
              stripe
              size="small"
              class="soft-table"
              :row-class-name="rowClass"
            >
              <el-table-column label="学号" width="70">
                <template #default="{ row }">{{ row.studentNo || '—' }}</template>
              </el-table-column>
              <el-table-column prop="realName" label="姓名" width="100" />
              <el-table-column label="提交" width="80">
                <template #default="{ row }">{{ row.submitted ? '是' : '否' }}</template>
              </el-table-column>
              <el-table-column label="分数" width="80">
                <template #default="{ row }">{{ row.score == null ? '—' : row.score }}</template>
              </el-table-column>
              <el-table-column label="等级" width="80">
                <template #default="{ row }">
                  <span v-if="row.gradeLevel" class="level-tag" :class="'lv-' + row.gradeLevel">{{ row.gradeLevel }}</span>
                  <span v-else>—</span>
                </template>
              </el-table-column>
              <el-table-column label="关注" min-width="110">
                <template #default="{ row }">
                  <span v-if="row.concern" class="warn">{{ row.concern }}</span>
                  <span v-else class="ok">正常</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="90" fixed="right">
                <template #default="{ row }">
                  <button type="button" class="link-btn" @click="openStudent(row.studentId)">查看</button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </template>

        <!-- ========== 学生层面 ========== -->
        <template v-else-if="viewMode === 'student'">
          <div class="student-split">
            <aside class="student-list-panel">
              <div class="list-head">
                <strong>本班学生</strong>
                <el-input v-model="studentKeyword" size="small" clearable placeholder="搜姓名/学号" />
              </div>
              <div class="student-list">
                <button
                  v-for="s in filteredStudents"
                  :key="s.studentId"
                  type="button"
                  class="stu-item"
                  :class="{ on: String(s.studentId) === String(selectedStudentId), warn: !!s.concern }"
                  @click="openStudent(s.studentId)"
                >
                  <span class="stu-name">{{ s.realName || '—' }}</span>
                  <span class="stu-no">{{ s.studentNo || '' }}</span>
                  <em v-if="s.concern">{{ s.concern }}</em>
                </button>
                <p v-if="!filteredStudents.length" class="empty-tip">暂无学生</p>
              </div>
            </aside>

            <section class="student-detail-panel" v-loading="studentLoading">
              <el-alert
                v-if="!selectedStudentId"
                type="info"
                show-icon
                :closable="false"
                title="请在左侧选择一名学生，查看其个人学习数据。"
              />
              <template v-else-if="studentData">
                <div class="detail-hero">
                  <div>
                    <h2>{{ studentData.student?.realName || '学生' }}</h2>
                    <p>
                      学号 {{ studentData.student?.studentNo || '—' }}
                      · {{ studentData.className }}
                      · {{ studentData.title }}
                    </p>
                  </div>
                  <span v-if="studentData.concern" class="concern-badge">{{ studentData.concern }}</span>
                  <span v-else class="ok-badge">正常</span>
                </div>

                <!-- 活动课个人 -->
                <template v-if="studentData.kind === 'activity'">
                  <div class="panel compact">
                    <div class="panel-head"><h2>学习进度</h2></div>
                    <div class="chip-row">
                      <div class="chip">
                        <strong>进度</strong>
                        <span>{{ studentData.progressPercent || 0 }}%</span>
                      </div>
                      <div class="chip">
                        <strong>探究</strong>
                        <span>{{ studentData.inquiryDone }}/{{ studentData.inquiryTotal }}</span>
                      </div>
                      <div class="chip">
                        <strong>小测</strong>
                        <span v-if="!studentData.quizSubmitted">未交</span>
                        <span v-else>{{ studentData.quizPercent == null ? '已交' : studentData.quizPercent + '%' }}</span>
                      </div>
                      <div class="chip">
                        <strong>评价</strong>
                        <span>{{ studentData.evaluationSubmitted ? '已交' : '未交' }}</span>
                      </div>
                      <div class="chip" v-if="studentData.exportPython">
                        <strong>Python</strong>
                        <span>{{ studentData.hasPythonCode ? '有代码' : '无' }}</span>
                      </div>
                    </div>
                  </div>

                  <div class="panel compact">
                    <div class="panel-head"><h2>探究完成情况</h2></div>
                    <div class="inquiry-flags">
                      <div
                        v-for="a in (studentData.inquiries || [])"
                        :key="a.index"
                        class="flag"
                        :class="{ done: a.done }"
                      >
                        <b>{{ a.title }}</b>
                        <span>{{ a.done ? '已完成' : '未完成' }}</span>
                      </div>
                    </div>
                  </div>

                  <div class="panel compact" v-if="(studentData.quizItems || []).length">
                    <div class="panel-head"><h2>小测逐题</h2></div>
                    <el-table :data="studentData.quizItems" stripe size="small" class="soft-table">
                      <el-table-column prop="questionId" label="题号" width="80" />
                      <el-table-column prop="stem" label="题目" min-width="200" show-overflow-tooltip />
                      <el-table-column label="结果" width="90">
                        <template #default="{ row }">
                          <span :class="row.correct ? 'ok' : 'warn'">{{ row.correct ? '对' : '错' }}</span>
                        </template>
                      </el-table-column>
                      <el-table-column prop="answer" label="作答" min-width="100" show-overflow-tooltip />
                    </el-table>
                  </div>

                  <div class="panel compact" v-if="(studentData.evaluationLabels || []).length">
                    <div class="panel-head"><h2>学习评价</h2></div>
                    <div class="name-tags">
                      <span v-for="(lb, i) in studentData.evaluationLabels" :key="i" class="name-tag soft">{{ lb || '—' }}</span>
                    </div>
                  </div>

                  <div class="panel compact" v-if="studentData.exportPython && studentData.hasPythonCode">
                    <div class="panel-head"><h2>探究三 Python</h2></div>
                    <p v-if="studentData.prompt" class="hint" style="margin-bottom:8px">提示词：{{ studentData.prompt }}</p>
                    <pre class="code-block">{{ studentData.pythonCode }}</pre>
                  </div>
                </template>

                <!-- 单元小测个人 -->
                <template v-else>
                  <div class="panel compact">
                    <div class="panel-head"><h2>测验结果</h2></div>
                    <div class="chip-row">
                      <div class="chip">
                        <strong>提交</strong>
                        <span>{{ studentData.submitted ? '是' : '否' }}</span>
                      </div>
                      <div class="chip">
                        <strong>分数</strong>
                        <span>{{ studentData.score == null ? '—' : studentData.score }}</span>
                      </div>
                      <div class="chip">
                        <strong>等级</strong>
                        <span v-if="studentData.gradeLevel" class="level-tag" :class="'lv-' + studentData.gradeLevel">
                          {{ studentData.gradeLevel }}
                        </span>
                        <span v-else>—</span>
                      </div>
                    </div>
                  </div>
                </template>
              </template>
            </section>
          </div>
        </template>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  exportLearningInsights,
  getClasses,
  getLearningInsightLessons,
  getLearningInsightStudent,
  getLearningInsights
} from '../../api'

const loading = ref(false)
const studentLoading = ref(false)
const exporting = ref(false)
const classesReady = ref(false)
const classes = ref([])
const lessons = ref([])
const classId = ref(null)
const lessonId = ref(null)
const data = ref(null)
const viewMode = ref('class')
const selectedStudentId = ref(null)
const studentData = ref(null)
const studentKeyword = ref('')

const selectedLesson = computed(() => lessons.value.find((l) => l.lessonId === lessonId.value))

const exportLabel = computed(() => {
  if (exporting.value) return '导出中…'
  if (selectedLesson.value?.exportPython) return '导出学情 + Python'
  return '导出本班学情'
})

/** 班级层面：突出完成率 */
const rateKpis = computed(() => {
  const d = data.value
  if (!d?.kpi) return []
  const k = d.kpi
  if (d.kind === 'unit_quiz') {
    const lc = k.levelCount || {}
    return [
      { label: '提交率', value: `${k.submitRate ?? 0}%`, sub: `${k.submittedCount ?? 0}/${k.totalStudents ?? 0} 人` },
      { label: '均分', value: k.avgScore == null ? '—' : String(k.avgScore), sub: '已批改' },
      { label: 'A 档', value: `${lc.A || 0} 人` },
      { label: 'D 档', value: `${lc.D || 0} 人`, sub: '需关注' }
    ]
  }
  const items = [
    { label: '有数据', value: `${k.withDataCount ?? 0}/${k.totalStudents ?? 0}` },
    { label: '探究完成率', value: `${k.inquiryCompleteRate ?? 0}%`, sub: `${k.inquiryCompleteCount ?? 0} 人完成` },
    { label: '小测提交率', value: `${k.quizSubmitRate ?? 0}%`, sub: k.quizAvgPercent == null ? '—' : `均分率 ${k.quizAvgPercent}%` },
    { label: '评价提交率', value: `${k.evaluationSubmitRate ?? 0}%`, sub: `${k.evaluationSubmittedCount ?? 0} 人` }
  ]
  if (k.pythonCodeRate != null) {
    items.push({ label: 'Python 提交率', value: `${k.pythonCodeRate}%`, sub: `${k.pythonCodeCount ?? 0} 人` })
  }
  return items
})

const levelChips = computed(() => {
  const lc = data.value?.kpi?.levelCount || {}
  return ['A', 'B', 'C', 'D'].map((key) => ({ key, count: lc[key] || 0 }))
})

const weakList = computed(() => {
  const d = data.value
  if (!d) return []
  if (d.kind === 'unit_quiz') return d.hardQuestions || []
  return d.weakQuestions || []
})

const concernList = computed(() => {
  const d = data.value
  if (!d) return []
  if (d.kind === 'unit_quiz') {
    const list = []
    for (const s of d.missingStudents || []) list.push({ ...s, reason: '未交' })
    for (const s of d.dLevelStudents || []) list.push({ ...s, reason: 'D档' })
    return list
  }
  return (d.concernStudents || []).map((s) => ({ ...s, reason: s.reason || s.concern }))
})

const filteredStudents = computed(() => {
  const list = data.value?.students || []
  const q = studentKeyword.value.trim().toLowerCase()
  if (!q) return list
  return list.filter((s) => {
    const name = String(s.realName || '').toLowerCase()
    const no = String(s.studentNo || '').toLowerCase()
    return name.includes(q) || no.includes(q)
  })
})

function rowClass({ row }) {
  return row.concern ? 'row-warn' : ''
}

function goStudentView() {
  viewMode.value = 'student'
  if (!selectedStudentId.value && filteredStudents.value.length) {
    openStudent(filteredStudents.value[0].studentId)
  }
}

async function openStudent(studentId) {
  if (!studentId || !classId.value || !lessonId.value) return
  viewMode.value = 'student'
  selectedStudentId.value = studentId
  studentLoading.value = true
  try {
    const res = await getLearningInsightStudent(lessonId.value, classId.value, studentId)
    studentData.value = res.data
  } catch (e) {
    studentData.value = null
  } finally {
    studentLoading.value = false
  }
}

async function loadMeta() {
  const [clsRes, lessonRes] = await Promise.all([getClasses(), getLearningInsightLessons()])
  classes.value = clsRes.data || []
  lessons.value = lessonRes.data || []
  classesReady.value = true
  if (!classId.value && classes.value.length) classId.value = classes.value[0].id
  if (!lessonId.value && lessons.value.length) lessonId.value = lessons.value[0].lessonId
}

async function reloadClass() {
  if (!classId.value || !lessonId.value) {
    data.value = null
    return
  }
  loading.value = true
  try {
    const res = await getLearningInsights(lessonId.value, classId.value)
    data.value = res.data
    if (viewMode.value === 'student' && selectedStudentId.value) {
      await openStudent(selectedStudentId.value)
    }
  } catch (e) {
    data.value = null
  } finally {
    loading.value = false
  }
}

async function onClassOrLessonChange() {
  selectedStudentId.value = null
  studentData.value = null
  viewMode.value = 'class'
  await reloadClass()
}

function filenameFromDisposition(header) {
  if (!header) return null
  const star = /filename\*\s*=\s*UTF-8''([^;]+)/i.exec(header)
  if (star) {
    try { return decodeURIComponent(star[1].trim()) } catch { return star[1].trim() }
  }
  const plain = /filename\s*=\s*"?([^";]+)"?/i.exec(header)
  return plain ? plain[1] : null
}

async function doExport() {
  if (!classId.value || !lessonId.value) return
  exporting.value = true
  try {
    const res = await exportLearningInsights(lessonId.value, classId.value)
    const blob = res.data
    if (blob && blob.type && blob.type.includes('application/json')) {
      const text = await blob.text()
      try {
        const json = JSON.parse(text)
        ElMessage.error(json.message || '导出失败')
      } catch {
        ElMessage.error('导出失败')
      }
      return
    }
    const name =
      filenameFromDisposition(res.headers?.['content-disposition']) ||
      `学情导出_${Date.now()}.csv`
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = name
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('已开始下载')
  } catch (e) {
    ElMessage.error('导出失败')
  } finally {
    exporting.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    await loadMeta()
    await reloadClass()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.insights-page {
  min-height: calc(100vh - 56px);
  background: #f5f3ff;
}
.insights-header {
  padding: 14px 20px 16px;
  background: linear-gradient(135deg, #5b4fc7 0%, #7c3aed 45%, #9333ea 100%);
  color: #fff;
  box-shadow: 0 4px 20px rgba(91, 79, 199, 0.35);
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  justify-content: space-between;
  align-items: flex-end;
}
.header-main h1 { margin: 0 0 4px; font-size: 18px; font-weight: 700; }
.header-main p {
  margin: 0; font-size: 12px; opacity: 0.92; line-height: 1.5; max-width: 720px;
}
.header-filters { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
.insights-body { padding: 16px 20px 32px; max-width: 1240px; }
.view-tabs {
  display: flex; gap: 8px; margin-bottom: 14px; flex-wrap: wrap;
}
.view-tab {
  border: 1px solid #ddd6fe; background: #fff; color: #5b4fc7;
  border-radius: 999px; padding: 8px 16px; font-size: 13px; font-weight: 700;
  cursor: pointer; font-family: inherit;
}
.view-tab.on {
  background: #5b4fc7; color: #fff; border-color: #5b4fc7;
}
.summary-bar { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 14px; }
.sum-item {
  background: #fff; border: 1px solid #e9e5ff; border-radius: 12px;
  padding: 12px 16px; min-width: 120px;
}
.sum-item span { display: block; font-size: 12px; color: #64748b; }
.sum-item b { font-size: 22px; color: #312e81; line-height: 1.3; }
.sum-item em { display: block; font-style: normal; font-size: 11px; color: #94a3b8; margin-top: 2px; }
.panel {
  background: #fff; border: 1px solid #e9e5ff; border-radius: 14px;
  padding: 14px 16px 18px; box-shadow: 0 2px 12px rgba(91, 79, 199, 0.06); margin-bottom: 14px;
}
.panel.compact { padding: 12px 14px 14px; }
.panel-head {
  display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between;
  gap: 8px; margin-bottom: 10px;
}
.panel-head h2 { margin: 0; font-size: 16px; color: #312e81; }
.hint { margin: 0; color: #64748b; font-size: 12px; }
.rate-list { display: flex; flex-direction: column; gap: 10px; }
.rate-row { display: flex; flex-direction: column; gap: 6px; }
.rate-meta { display: flex; justify-content: space-between; gap: 10px; font-size: 13px; }
.rate-meta strong { color: #312e81; }
.rate-meta span { color: #64748b; }
.rate-bar {
  height: 10px; border-radius: 999px; background: #ede9fe; overflow: hidden;
}
.rate-bar i {
  display: block; height: 100%; background: linear-gradient(90deg, #6366f1, #8b5cf6);
  border-radius: 999px;
}
.chip-row { display: flex; flex-wrap: wrap; gap: 10px; }
.chip {
  background: #faf9ff; border: 1px solid #e9e5ff; border-radius: 12px;
  padding: 10px 14px; min-width: 110px;
}
.chip strong { display: block; color: #312e81; font-size: 13px; }
.chip span { font-size: 12px; color: #64748b; }
.chip.lv-A { background: #dcfce7; border-color: #bbf7d0; }
.chip.lv-B { background: #dbeafe; border-color: #bfdbfe; }
.chip.lv-C { background: #fef9c3; border-color: #fde68a; }
.chip.lv-D { background: #fee2e2; border-color: #fecaca; }
.name-tags { display: flex; flex-wrap: wrap; gap: 8px; }
.name-tag {
  display: inline-flex; align-items: center; gap: 6px; padding: 4px 10px;
  border-radius: 999px; background: #fff7ed; border: 1px solid #fed7aa;
  color: #9a3412; font-size: 13px;
}
.name-tag.soft { background: #f5f3ff; border-color: #ddd6fe; color: #5b4fc7; }
.name-tag.clickable {
  cursor: pointer; font-family: inherit;
}
.name-tag.clickable:hover { filter: brightness(0.97); }
.name-tag em { font-style: normal; font-size: 11px; opacity: 0.85; }
.action-btn {
  padding: 8px 16px; border: none; border-radius: 999px; font-size: 13px;
  font-weight: 600; color: #fff; cursor: pointer;
}
.action-btn:disabled { opacity: 0.55; cursor: not-allowed; }
.action-btn.indigo { background: linear-gradient(135deg, #4338ca, #6366f1); }
.action-btn.mint { background: linear-gradient(135deg, #0f766e, #14b8a6); }
.link-btn {
  border: 0; background: transparent; color: #4f46e5; font-weight: 700;
  cursor: pointer; font-size: 13px; font-family: inherit; padding: 0;
}
.warn { color: #b91c1c; font-weight: 600; }
.ok { color: #64748b; }
.level-tag {
  display: inline-flex; padding: 2px 10px; border-radius: 999px;
  font-size: 12px; font-weight: 700;
}
.level-tag.lv-A { background: #dcfce7; color: #166534; }
.level-tag.lv-B { background: #dbeafe; color: #1d4ed8; }
.level-tag.lv-C { background: #fef9c3; color: #a16207; }
.level-tag.lv-D { background: #fee2e2; color: #b91c1c; }
:deep(.row-warn) { --el-table-tr-bg-color: #fff7ed; }
.soft-table { width: 100%; }

.student-split {
  display: grid; grid-template-columns: 260px minmax(0, 1fr); gap: 14px; align-items: start;
}
.student-list-panel {
  background: #fff; border: 1px solid #e9e5ff; border-radius: 14px; overflow: hidden;
  position: sticky; top: 12px; max-height: calc(100vh - 180px); display: flex; flex-direction: column;
}
.list-head {
  padding: 12px; border-bottom: 1px solid #e9e5ff; display: flex; flex-direction: column; gap: 8px;
}
.list-head strong { color: #312e81; font-size: 14px; }
.student-list { overflow: auto; padding: 8px; }
.stu-item {
  width: 100%; text-align: left; border: 1px solid transparent; background: #faf9ff;
  border-radius: 10px; padding: 10px 12px; margin-bottom: 6px; cursor: pointer;
  font-family: inherit; display: grid; grid-template-columns: 1fr auto; gap: 2px 8px;
}
.stu-item.on { border-color: #5b4fc7; background: #eef2ff; }
.stu-item.warn { background: #fff7ed; }
.stu-name { font-weight: 700; color: #312e81; font-size: 13px; }
.stu-no { font-size: 12px; color: #94a3b8; }
.stu-item em {
  grid-column: 1 / -1; font-style: normal; font-size: 11px; color: #b91c1c;
}
.empty-tip { color: #94a3b8; font-size: 13px; text-align: center; padding: 20px 8px; }
.student-detail-panel { min-width: 0; }
.detail-hero {
  display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between;
  gap: 10px; background: #fff; border: 1px solid #e9e5ff; border-radius: 14px;
  padding: 14px 16px; margin-bottom: 14px;
}
.detail-hero h2 { margin: 0 0 4px; font-size: 18px; color: #312e81; }
.detail-hero p { margin: 0; font-size: 12px; color: #64748b; }
.concern-badge {
  background: #fee2e2; color: #b91c1c; border-radius: 999px; padding: 6px 12px;
  font-size: 12px; font-weight: 700;
}
.ok-badge {
  background: #dcfce7; color: #166534; border-radius: 999px; padding: 6px 12px;
  font-size: 12px; font-weight: 700;
}
.inquiry-flags { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; }
.flag {
  border: 1px dashed #ddd6fe; border-radius: 12px; padding: 12px; background: #faf9ff;
}
.flag.done { border-style: solid; border-color: #86efac; background: #f0fdf4; }
.flag b { display: block; color: #312e81; margin-bottom: 4px; }
.flag span { font-size: 12px; color: #64748b; }
.code-block {
  margin: 0; padding: 12px; border-radius: 10px; background: #0f172a; color: #e2e8f0;
  font-size: 12px; line-height: 1.55; overflow: auto; max-height: 360px;
}
@media (max-width: 900px) {
  .student-split { grid-template-columns: 1fr; }
  .student-list-panel { position: static; max-height: 280px; }
  .inquiry-flags { grid-template-columns: 1fr; }
}
</style>
