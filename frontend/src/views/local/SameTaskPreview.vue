<template>
  <div class="page">
    <header class="top">
      <div>
        <p class="kicker">本地预览 · 不上线</p>
        <h1>同题异架 · {{ board.className || '2021级1班' }}</h1>
        <p class="lead">左边是学生看到的页面，不出现档位。右边是教师当堂看板，用的是这一班 12 月 4 日导出的单元小测和探究记录。</p>
      </div>
    </header>

    <div v-if="error" class="error">{{ error }}</div>

    <div v-else class="split">
      <section class="student">
        <div class="student-bar">
          <span>学生正在看</span>
          <strong>{{ current ? current.name : '…' }}</strong>
        </div>
        <div class="stages" role="tablist">
          <button
            v-for="(stage, i) in stages"
            :key="stage.id"
            type="button"
            :class="{ on: stageId === stage.id }"
            @click="stageId = stage.id"
          >{{ i + 1 }}. {{ stage.name }}</button>
        </div>
        <ActivityScaffoldPanel
          v-if="current && stage"
          :key="current.no + '-' + stage.id"
          :lesson-id="0"
          :activity-index="stage.index"
          :level="current.tier"
          :content="stageContent"
          preview
          @hint="onHint"
        />
        <p class="same-note">四个环节全班任务相同。帮助在什么时候出现，学生自己看不出来是哪一档。</p>
      </section>

      <section class="board">
        <h2>当堂看板</h2>
        <div class="metrics">
          <article>
            <p>提交率</p>
            <strong>{{ board.submitRate }}%</strong>
            <small>{{ board.submitted }}/{{ board.total }} 人交了单元小测</small>
          </article>
          <article>
            <p>未交</p>
            <strong>{{ board.unsubmitted.length }} 人</strong>
            <small>{{ missingNames }}</small>
          </article>
          <article>
            <p>提示次数</p>
            <strong>{{ hintTotal }}</strong>
            <small>左边刚才推送、求助、领取的次数。12 月 4 日的导出里没有按人留下的历史次数。</small>
          </article>
        </div>

        <p class="quiz-line">
          单元小测均分 <b>{{ board.avg }}</b> 分，及格率 <b>{{ board.passRate }}%</b>
          （已交 {{ board.submitted }} 人里，{{ board.passLine }} 分及以上）。
        </p>

        <h3>当堂先看这 {{ board.intervene.length }} 人</h3>
        <p class="hint">低分 5 人、未交 {{ board.unsubmitted.length }} 人、需关注 5 人。需关注是已交、不到 60 分、又不在最低那 5 人里的下一组。</p>
        <ul class="people">
          <li v-for="p in board.intervene" :key="p.kind + p.no">
            <span class="tag" :class="tagClass(p.kind)">{{ p.kind }}</span>
            <span>{{ p.no }} {{ p.name }}</span>
            <small>{{ p.note }}</small>
          </li>
        </ul>

        <h3>换一个学生看投放</h3>
        <p class="hint">档位只写在这里，学生那一栏不显示。未测的学生按标准帮助投放。</p>
        <div class="picker">
          <button
            v-for="s in board.students"
            :key="s.no"
            type="button"
            :class="{ on: current && current.no === s.no }"
            @click="pick(s)"
          >{{ s.no }} {{ s.name }}</button>
        </div>
        <p v-if="current" class="hidden-tier">
          内部档位 {{ current.tier }}
          <template v-if="studentHints"> · 刚才 {{ studentHints }} 次提示</template>
        </p>
        <p class="source">{{ board.source }}</p>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import ActivityScaffoldPanel from '../../components/student/ActivityScaffoldPanel.vue'

const stages = [
  {
    id: 'intro',
    index: 1,
    name: '情境导入',
    task: '全班同一个问题：在 1～33 里找 23。先想一想，一个一个试要试几次。',
    A: { hints: ['先写下你会从几开始试。'] },
    B: { ui: { steps: [{ clue: '先写下起点是 1，终点是 33。' }, { clue: '一个一个试，最多要试 33 次。' }] } },
    C: { ui: { steps: [{ demo: '起点写 1，终点写 33。' }, { demo: '一个一个试，最多次数就是 33。' }] } }
  },
  {
    id: 'explore',
    index: 2,
    name: '探究学习',
    task: '从右边选出两张卡片，放进空位①和空位②。',
    A: { hints: ['先看空位①上面一格写了什么，再想 cai 从几开始。'] },
    B: { ui: { steps: [{ clue: '空位①在 da = 23 下面，是 cai 的开始。' }, { clue: '空位②在「没猜中」的那条路上。' }] } },
    C: { ui: { steps: [{ demo: '从最小的数开始。这一格放 cai = 1。' }, { demo: '没猜中就试下一个。这一格放 cai = cai+1。' }] } }
  },
  {
    id: 'think',
    index: 3,
    name: '思辨拓展',
    task: '在 1～33 里找 23。每次自己判断，第③次停下来时把三个数填上。',
    A: { hints: ['中间数用起点加终点，再除以 2，只留整数。'] },
    B: { ui: { steps: [{ clue: '先比 17 和 23 谁大，再点按钮。' }, { clue: '猜小了改起点，猜大了改终点。' }, { clue: '先把 A、B、cai 三个空填上，再继续。' }] } },
    C: { ui: { steps: [{ demo: '17 比 23 小，点「猜小了」。' }, { demo: '猜小了，起点变成 18，终点还是 33。' }, { demo: '这时起点 18，终点 24，中间数是 21。' }] } }
  },
  {
    id: 'transfer',
    index: 4,
    name: '迁移应用',
    task: '让两台机器各跑一跑，再写一句：什么时候用顺序查找，什么时候用二分查找。',
    A: { hints: ['次数写在每台机器的「比较次数」里。'] },
    B: { ui: { steps: [{ clue: '点「1～33 找 23」，再看两边的比较次数。' }, { clue: '用一句话写：数字排好、范围大时，谁更快。' }] } },
    C: { ui: { steps: [{ demo: '点基础任务再自动播放。顺序大约 23 次，二分大约 4 次。' }, { demo: '可以写：排好队、范围大时，二分查找更快。' }] } }
  }
]

const board = ref({
  className: '',
  source: '',
  total: 0,
  submitted: 0,
  submitRate: 0,
  avg: 0,
  passRate: 0,
  passLine: 60,
  students: [],
  unsubmitted: [],
  intervene: []
})
const error = ref('')
const current = ref(null)
const stageId = ref('intro')
const hints = ref({})

const stage = computed(() => stages.find((s) => s.id === stageId.value) || stages[0])
const stageContent = computed(() => {
  if (!current.value) return null
  const pack = stage.value[current.value.tier] || stage.value.B
  return { task: stage.value.task, ...pack }
})
const hintTotal = computed(() => Object.values(hints.value).reduce((sum, n) => sum + n, 0))
const studentHints = computed(() => (current.value ? hints.value[current.value.no] || 0 : 0))
const missingNames = computed(() => board.value.unsubmitted.map((p) => `${p.no} ${p.name}`).join('、') || '没有')

const tagClass = (kind) => ({ 低分: 'low', 未交: 'miss', 需关注: 'watch' }[kind] || '')

const pick = (student) => {
  current.value = student
}

const onHint = () => {
  if (!current.value) return
  const no = current.value.no
  hints.value = { ...hints.value, [no]: (hints.value[no] || 0) + 1 }
}

onMounted(async () => {
  try {
    const res = await fetch('/__local/class1-board.json')
    if (!res.ok) throw new Error('数据没读到')
    const data = await res.json()
    board.value = data
    current.value = (data.students || []).find((s) => s.tier === 'A') || data.students?.[0] || null
  } catch {
    error.value = '本机数据没打开。请用项目里的前端开发地址打开这一页。'
  }
})
</script>

<style scoped>
.page {
  min-height: 100vh;
  padding: 28px 24px 40px;
  background: #f2f2f7;
  color: #1d1d1f;
}
.top h1 { margin: 4px 0 8px; font-size: 28px; letter-spacing: -0.03em; }
.kicker { margin: 0; color: #4f46e5; font-weight: 700; font-size: 13px; }
.lead { margin: 0; max-width: 720px; color: #6e6e73; line-height: 1.5; }
.error { margin-top: 24px; padding: 16px; border-radius: 16px; background: #fff; }
.split {
  margin-top: 22px;
  display: grid;
  grid-template-columns: minmax(320px, 1fr) minmax(360px, 1.1fr);
  gap: 18px;
  align-items: start;
}
.student, .board {
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 22px;
  padding: 16px;
  backdrop-filter: blur(16px);
}
.student-bar { display: flex; justify-content: space-between; font-size: 14px; color: #6e6e73; }
.student-bar strong { color: #1d1d1f; font-size: 16px; }
.stages { display: flex; flex-wrap: wrap; gap: 8px; margin: 14px 0; }
.stages button, .picker button {
  border: 0;
  background: #fff;
  border-radius: 999px;
  padding: 8px 12px;
  cursor: pointer;
  color: #1d1d1f;
}
.stages button.on, .picker button.on { background: #4f46e5; color: #fff; }
.same-note { margin: 8px 4px 0; color: #6e6e73; font-size: 13px; line-height: 1.5; }
.board h2, .board h3 { margin: 0 0 10px; }
.board h3 { margin-top: 18px; font-size: 16px; }
.metrics { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
.metrics article {
  background: #fff;
  border-radius: 16px;
  padding: 12px;
}
.metrics p { margin: 0; color: #6e6e73; font-size: 13px; }
.metrics strong { display: block; margin: 4px 0; font-size: 28px; letter-spacing: -0.03em; }
.metrics small { color: #6e6e73; line-height: 1.4; }
.quiz-line, .hint, .source, .hidden-tier { color: #6e6e73; font-size: 13px; line-height: 1.5; }
.quiz-line b, .hidden-tier { color: #1d1d1f; }
.people { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
.people li {
  display: flex;
  gap: 8px;
  align-items: baseline;
  background: #fff;
  border-radius: 12px;
  padding: 8px 10px;
}
.people small { margin-left: auto; color: #6e6e73; }
.tag { flex-shrink: 0; border-radius: 999px; padding: 1px 8px; font-size: 12px; font-weight: 700; }
.tag.low { background: #fff1f0; color: #b42318; }
.tag.miss { background: #f2f2f7; color: #1d1d1f; }
.tag.watch { background: #fff7e8; color: #9a6700; }
.picker { display: flex; flex-wrap: wrap; gap: 6px; }
.picker button { font-size: 13px; padding: 6px 10px; }
@media (max-width: 980px) {
  .split, .metrics { grid-template-columns: 1fr; }
}
</style>
