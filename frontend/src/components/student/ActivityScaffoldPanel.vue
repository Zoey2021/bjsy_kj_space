<template>
  <div v-if="content" class="scaffold-panel" :class="'tier-' + levelCode">
    <div class="tier-line">
      <span class="tier-name">{{ tierName }}</span>
      <p v-if="taskText" class="task-text">{{ taskText }}</p>
    </div>

    <template v-if="levelCode === 'A'">
      <button v-if="!asked" type="button" class="layer-btn" :disabled="reporting" @click="askHelp">
        求助
      </button>
      <p v-else-if="helpText" class="hint-open">{{ helpText }}</p>
    </template>

    <template v-else-if="levelCode === 'B'">
      <p v-if="currentTitle" class="step-now">当前：{{ currentTitle }}</p>
      <p v-if="currentClue" class="hint-open">{{ currentClue }}</p>
      <button v-if="hasNext" type="button" class="layer-btn" :disabled="reporting" @click="nextStep">
        下一步
      </button>
    </template>

    <template v-else>
      <ol v-if="steps.length" class="step-list">
        <li
          v-for="(s, i) in steps"
          :key="i"
          :class="{ on: i === stepIndex, done: i < stepIndex }"
        >
          {{ s.title || ('第' + (i + 1) + '步') }}
        </li>
      </ol>
      <p v-if="currentDemo" class="hint-open">这一步：{{ currentDemo }}</p>
      <button v-if="hasNext" type="button" class="layer-btn solid" :disabled="reporting" @click="nextStep">
        下一步
      </button>
    </template>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { reportHintUsed } from '../../api'

const props = defineProps({
  lessonId: { type: Number, required: true },
  activityIndex: { type: Number, required: true },
  level: { type: String, default: 'B' },
  content: { type: Object, default: null },
  preview: { type: Boolean, default: false }
})

const asked = ref(false)
const stepIndex = ref(0)
const reporting = ref(false)

const levelCode = computed(() => {
  const code = String(props.level || 'B').toUpperCase()
  return code === 'A' || code === 'C' ? code : 'B'
})
const tierName = computed(() => {
  const name = { A: '少帮助', B: '标准帮助', C: '多帮助' }[levelCode.value]
  return props.preview ? `${levelCode.value} · ${name}` : name
})
const taskText = computed(() => String(props.content?.task || '').trim())
const hintList = computed(() => {
  const list = Array.isArray(props.content?.hints) ? props.content.hints : []
  return list.map((h) => String(h || '').trim()).filter(Boolean)
})
const steps = computed(() => {
  const raw = props.content?.ui?.steps
  if (Array.isArray(raw) && raw.length) {
    return raw.map((s) => ({
      title: String(s?.title || '').trim(),
      clue: String(s?.clue || '').trim(),
      demo: String(s?.demo || '').trim()
    })).filter((s) => s.title || s.clue || s.demo)
  }
  if (levelCode.value === 'C' && hintList.value.length) {
    return hintList.value.map((h, i) => ({ title: `第${i + 1}步`, clue: '', demo: h }))
  }
  return []
})
const helpText = computed(() => hintList.value[0] || steps.value[0]?.clue || String(props.content?.extraText || '').trim())
const current = computed(() => steps.value[stepIndex.value] || { title: '', clue: '', demo: '' })
const currentTitle = computed(() => current.value.title)
const currentClue = computed(() => current.value.clue || (!steps.value.length ? helpText.value : ''))
const currentDemo = computed(() => current.value.demo)
const hasNext = computed(() => stepIndex.value < steps.value.length - 1)

const resetView = () => {
  asked.value = false
  stepIndex.value = 0
}

watch(() => [props.activityIndex, props.level, props.content], resetView)

const report = async (index) => {
  if (props.preview) return
  const hintIndex = Math.max(0, Math.min(3, index))
  reporting.value = true
  try {
    await reportHintUsed({
      lessonId: props.lessonId,
      activityIndex: props.activityIndex,
      hintIndex
    })
  } catch {
    /* 全局拦截器已提示 */
  } finally {
    reporting.value = false
  }
}

const askHelp = async () => {
  if (asked.value) return
  await report(0)
  asked.value = true
}

const nextStep = async () => {
  if (!hasNext.value) return
  await report(stepIndex.value + 1)
  stepIndex.value += 1
}
</script>

<style scoped>
.scaffold-panel {
  margin: 0 12px 8px;
  padding: 10px 12px;
  border: 1px solid #e2e8f0;
  border-left-width: 4px;
  border-radius: 10px;
  background: #fff;
}
.tier-A { border-left-color: #2563eb; background: #f8fbff; }
.tier-B { border-left-color: #d97706; background: #fffbeb; }
.tier-C { border-left-color: #059669; background: #f0fdf4; }
.tier-line { display: flex; gap: 8px; align-items: flex-start; }
.tier-name {
  flex-shrink: 0;
  margin-top: 1px;
  padding: 1px 8px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid currentColor;
  font-size: 12px;
  font-weight: 700;
  line-height: 20px;
}
.tier-A .tier-name { color: #1d4ed8; }
.tier-B .tier-name { color: #b45309; }
.tier-C .tier-name { color: #047857; }
.task-text {
  margin: 0;
  font-size: 14px;
  line-height: 1.55;
  color: #1e293b;
}
.step-now {
  margin: 8px 0 0;
  font-size: 12px;
  font-weight: 700;
  color: #92400e;
}
.hint-open {
  margin: 8px 0 0;
  font-size: 14px;
  line-height: 1.55;
  color: #1e293b;
}
.step-list {
  margin: 8px 0 0;
  padding-left: 18px;
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
}
.step-list .on { color: #047857; font-weight: 700; }
.step-list .done { color: #94a3b8; }
.layer-btn {
  margin-top: 8px;
  border: 1px solid #cbd5e1;
  background: #fff;
  color: #334155;
  border-radius: 999px;
  padding: 2px 12px;
  font-size: 12px;
  line-height: 22px;
  cursor: pointer;
}
.layer-btn:disabled { opacity: 0.45; cursor: default; }
.layer-btn.solid {
  background: #0f766e;
  border-color: #0f766e;
  color: #fff;
}
</style>
