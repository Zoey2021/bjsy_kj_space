<template>
  <div class="advice-page" v-loading="loading">
    <header class="head">
      <el-page-header @back="goBack" content="学习建议" />
      <p class="sub">{{ title }} · 按你的作答生成，每位同学看到的内容不同</p>
    </header>

    <template v-if="data">
      <section class="summary-card" :class="'lv-' + (data.gradeLevel || 'D')">
        <div class="lv">等级 {{ data.gradeLevel || '—' }}</div>
        <p class="feedback">{{ data.feedback }}</p>
        <p class="summary">{{ data.summary }}</p>
        <p class="meta">
          全对 {{ data.fullCount }}/{{ data.itemCount }}
          · 需订正 {{ data.wrongCount }}
          <span v-if="data.halfCount"> · 部分正确 {{ data.halfCount }}</span>
        </p>
      </section>

      <section v-if="(data.weakDomains || []).length" class="block">
        <h2>优先加强的方面</h2>
        <div v-for="d in data.weakDomains" :key="d.id" class="domain-card">
          <div class="domain-title">{{ d.name }}（相关题错 {{ d.wrong }}/{{ d.total }}）</div>
          <p>{{ d.advice }}</p>
        </div>
      </section>

      <section v-if="(data.wrongItems || []).length" class="block">
        <h2>错题解析</h2>
        <article v-for="item in data.wrongItems" :key="item.id" class="item wrong">
          <div class="item-head">
            <span class="badge">第 {{ item.no }} 题</span>
            <span v-if="item.label" class="label">{{ item.label }}</span>
          </div>
          <p v-if="item.stem" class="stem">{{ item.stem }}</p>
          <ul v-if="(item.options || []).length" class="opts">
            <li
              v-for="opt in item.options"
              :key="opt.value"
              :class="optClass(item, opt.value)"
            >
              <span class="opt-key">{{ opt.value }}.</span>
              <span class="opt-text">{{ opt.label }}</span>
              <em v-if="isStudentPick(item, opt.value) && isAnswerPick(item, opt.value)">你的选择 · 正确答案</em>
              <em v-else-if="isStudentPick(item, opt.value)">你的选择</em>
              <em v-else-if="isAnswerPick(item, opt.value)">正确答案</em>
            </li>
          </ul>
          <div class="ans">
            <div><em>你的作答</em>{{ item.student }}</div>
            <div><em>参考答案</em>{{ item.answer }}</div>
          </div>
          <p class="explain"><strong>解析：</strong>{{ item.explain }}</p>
          <p class="tip"><strong>建议：</strong>{{ item.advice }}</p>
        </article>
      </section>

      <section v-if="(data.halfItems || []).length" class="block">
        <h2>部分正确（再巩固一下）</h2>
        <article v-for="item in data.halfItems" :key="item.id" class="item half">
          <div class="item-head">
            <span class="badge half-b">第 {{ item.no }} 题</span>
            <span v-if="item.label" class="label">{{ item.label }}</span>
          </div>
          <p v-if="item.stem" class="stem">{{ item.stem }}</p>
          <ul v-if="(item.options || []).length" class="opts">
            <li
              v-for="opt in item.options"
              :key="opt.value"
              :class="optClass(item, opt.value)"
            >
              <span class="opt-key">{{ opt.value }}.</span>
              <span class="opt-text">{{ opt.label }}</span>
              <em v-if="isStudentPick(item, opt.value) && isAnswerPick(item, opt.value)">你的选择 · 正确答案</em>
              <em v-else-if="isStudentPick(item, opt.value)">你的选择</em>
              <em v-else-if="isAnswerPick(item, opt.value)">正确答案</em>
            </li>
          </ul>
          <div class="ans">
            <div><em>你的作答</em>{{ item.student }}</div>
            <div><em>参考答案</em>{{ item.answer }}</div>
          </div>
          <p class="explain"><strong>解析：</strong>{{ item.explain }}</p>
          <p class="tip"><strong>建议：</strong>{{ item.advice }}</p>
        </article>
      </section>

      <section v-if="!(data.wrongItems || []).length && !(data.halfItems || []).length" class="block ok">
        <h2>太棒了</h2>
        <p>本卷没有需要订正的题目。可以试着把投票或猜数程序独立默写一遍，或者当小老师讲给同学听。</p>
      </section>

      <div class="footer-actions">
        <el-button @click="goQuiz">返回小测页</el-button>
        <el-button v-if="!limited2023" type="primary" @click="goPark">申请游学乐园</el-button>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getUnitQuizAdvice } from '../../api'
import { studentUnitQuizPath } from '../../utils/unitQuiz'
import { isLimited2023Student } from '../../utils/studentModuleAccess'

const route = useRoute()
const router = useRouter()
const lessonId = computed(() => Number(route.params.lessonId))
const loading = ref(false)
const data = ref(null)
const title = ref('第一单元小测')
const limited2023 = isLimited2023Student()

const goBack = () => {
  if (window.history.length > 1) router.back()
  else router.push(studentUnitQuizPath(lessonId.value))
}
const goQuiz = () => router.push(studentUnitQuizPath(lessonId.value))
const goPark = () => router.push('/student/park')

function pickSet(raw) {
  if (raw == null) return new Set()
  if (Array.isArray(raw)) {
    return new Set(raw.map((x) => String(x).trim().toUpperCase()).filter(Boolean))
  }
  const s = String(raw).trim().toUpperCase()
  if (!s || s.includes('未作答')) return new Set()
  // 「A、B、D」或「ABD」
  const parts = s.split(/[、,，\s]+/).filter(Boolean)
  if (parts.length > 1) return new Set(parts)
  return new Set(s.replace(/[^A-Z]/g, '').split('').filter(Boolean))
}

function isStudentPick(item, value) {
  return pickSet(item?.student).has(String(value).toUpperCase())
}
function isAnswerPick(item, value) {
  return pickSet(item?.answer).has(String(value).toUpperCase())
}
function optClass(item, value) {
  const mine = isStudentPick(item, value)
  const ok = isAnswerPick(item, value)
  if (mine && ok) return 'opt both'
  if (ok) return 'opt ok'
  if (mine) return 'opt mine'
  return 'opt'
}

const load = async () => {
  loading.value = true
  try {
    const res = await getUnitQuizAdvice(lessonId.value)
    data.value = res.data || null
    title.value = data.value?.title || title.value
  } catch (e) {
    ElMessage.error(e?.message || '暂时无法加载学习建议')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.advice-page {
  max-width: 820px;
  margin: 0 auto;
  padding: 12px 16px 48px;
}
.head .sub {
  margin: 8px 0 0;
  color: #64748b;
  font-size: 13px;
}
.summary-card {
  margin-top: 16px;
  padding: 18px 20px;
  border-radius: 14px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}
.summary-card.lv-A { border-color: #86efac; background: #f0fdf4; }
.summary-card.lv-B { border-color: #93c5fd; background: #eff6ff; }
.summary-card.lv-C { border-color: #fcd34d; background: #fffbeb; }
.summary-card.lv-D { border-color: #fca5a5; background: #fef2f2; }
.lv {
  font-size: 20px;
  font-weight: 700;
  color: #0f172a;
}
.feedback { margin: 8px 0; color: #334155; }
.summary { margin: 0; color: #1e293b; line-height: 1.6; }
.meta { margin: 10px 0 0; font-size: 13px; color: #64748b; }
.block { margin-top: 28px; }
.block h2 {
  margin: 0 0 12px;
  font-size: 17px;
  color: #0f172a;
}
.domain-card {
  padding: 12px 14px;
  border-radius: 10px;
  background: #fff7ed;
  border: 1px solid #fed7aa;
  margin-bottom: 10px;
}
.domain-title { font-weight: 600; margin-bottom: 6px; color: #9a3412; }
.domain-card p { margin: 0; color: #7c2d12; line-height: 1.55; font-size: 14px; }
.item {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  background: #fff;
  margin-bottom: 12px;
}
.item.wrong { border-color: #fecaca; }
.item.half { border-color: #fde68a; background: #fffbeb; }
.item-head { display: flex; gap: 8px; align-items: center; margin-bottom: 8px; }
.badge {
  font-size: 12px;
  font-weight: 700;
  color: #b91c1c;
  background: #fee2e2;
  padding: 2px 8px;
  border-radius: 999px;
}
.half-b { color: #92400e; background: #fef3c7; }
.label { font-size: 13px; color: #475569; }
.stem { margin: 0 0 10px; color: #334155; line-height: 1.55; font-size: 14px; }
.opts {
  list-style: none;
  margin: 0 0 12px;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.opt {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 6px 8px;
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  font-size: 13.5px;
  line-height: 1.55;
  color: #334155;
}
.opt-key { font-weight: 700; color: #475569; flex: none; }
.opt-text { flex: 1; min-width: 0; }
.opt em {
  flex: none;
  font-style: normal;
  font-size: 11px;
  font-weight: 700;
  padding: 1px 8px;
  border-radius: 999px;
}
.opt.mine {
  border-color: #fca5a5;
  background: #fef2f2;
}
.opt.mine em { background: #fee2e2; color: #b91c1c; }
.opt.ok {
  border-color: #86efac;
  background: #f0fdf4;
}
.opt.ok em { background: #dcfce7; color: #166534; }
.opt.both {
  border-color: #93c5fd;
  background: #eff6ff;
}
.opt.both em { background: #dbeafe; color: #1d4ed8; }
.ans {
  display: grid;
  gap: 6px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f8fafc;
  font-size: 14px;
  color: #0f172a;
  margin-bottom: 10px;
}
.ans em {
  font-style: normal;
  color: #64748b;
  margin-right: 8px;
  font-size: 12px;
}
.explain, .tip {
  margin: 6px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: #334155;
}
.tip { color: #1d4ed8; }
.ok p { color: #166534; line-height: 1.6; }
.footer-actions {
  margin-top: 28px;
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}
</style>
