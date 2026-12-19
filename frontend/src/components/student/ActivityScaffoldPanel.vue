<template>
  <div v-if="content" class="scaffold-panel">
    <p v-if="taskText" class="task-text">{{ taskText }}</p>

    <div v-if="visibleLines.length" class="pushed">
      <p v-for="(line, i) in visibleLines" :key="i" class="hint-open">{{ line }}</p>
    </div>

    <div class="actions">
      <button type="button" class="layer-btn" :disabled="reporting" @click="askHelp">
        遇到困难，求助
      </button>
      <button type="button" class="layer-btn solid" :disabled="reporting" @click="claimNext">
        自己领一条
      </button>
    </div>
    <p v-if="note" class="note">{{ note }}</p>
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

const emit = defineEmits(['hint', 'tier'])

const reporting = ref(false)
const stuckOn = ref(false)
const claimCount = ref(0)
const note = ref('')
const entranceSent = ref(false)

const levelCode = computed(() => {
  const code = String(props.level || 'B').toUpperCase()
  return code === 'A' || code === 'C' ? code : 'B'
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
      clue: String(s?.clue || '').trim(),
      demo: String(s?.demo || '').trim()
    })).filter((s) => s.clue || s.demo)
  }
  return []
})

const delivery = computed(() => {
  if (levelCode.value === 'A') {
    return {
      entrance: '',
      stuck: hintList.value[0] || steps.value[0]?.clue || '',
      claims: hintList.value.slice(1)
    }
  }
  if (levelCode.value === 'C') {
    const demos = steps.value.map((s) => s.demo || s.clue).filter(Boolean)
    const pool = demos.length ? demos : hintList.value
    return { entrance: pool[0] || '', stuck: pool[1] || '', claims: pool.slice(2) }
  }
  const clues = steps.value.map((s) => s.clue).filter(Boolean)
  const pool = clues.length ? clues : hintList.value
  return { entrance: pool[0] || '', stuck: pool[1] || '', claims: pool.slice(2) }
})

const visibleLines = computed(() => {
  const lines = []
  if (delivery.value.entrance) lines.push(delivery.value.entrance)
  if (stuckOn.value && delivery.value.stuck) lines.push(delivery.value.stuck)
  delivery.value.claims.slice(0, claimCount.value).forEach((line) => lines.push(line))
  return lines
})

const report = async (index) => {
  emit('hint', { index, level: levelCode.value })
  if (props.preview) return
  const hintIndex = Math.max(0, Math.min(3, index))
  reporting.value = true
  try {
    const res = await reportHintUsed({
      lessonId: props.lessonId,
      activityIndex: props.activityIndex,
      hintIndex
    })
    const tier = String(res?.data?.liveTier || '').toUpperCase()
    if (tier && tier !== levelCode.value) emit('tier', tier)
  } catch {
    /* 全局拦截器已提示 */
  } finally {
    reporting.value = false
  }
}

watch(() => [props.activityIndex, levelCode.value], () => {
  stuckOn.value = false
  claimCount.value = 0
  note.value = ''
  entranceSent.value = false
  if (delivery.value.entrance) {
    entranceSent.value = true
    report(0)
  }
}, { immediate: true })

const askHelp = async () => {
  note.value = ''
  if (!delivery.value.stuck) {
    note.value = delivery.value.entrance ? '先按上面这一句再试一次。' : '这一环节先自己试，没有额外的求助句。'
    return
  }
  if (stuckOn.value) {
    note.value = '求助的这句已经在上面了。'
    return
  }
  await report(1)
  stuckOn.value = true
}

const claimNext = async () => {
  note.value = ''
  if (claimCount.value >= delivery.value.claims.length) {
    note.value = delivery.value.claims.length ? '可以领的都在上面了。' : '这一环节没有更多可领的提示。'
    return
  }
  await report(Math.min(3, 2 + claimCount.value))
  claimCount.value += 1
}

defineExpose({ askHelp, claimNext })
</script>

<style scoped>
.scaffold-panel {
  margin: 0 12px 8px;
  padding: 14px 16px 12px;
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.78);
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.06);
}
.task-text {
  margin: 0;
  font-size: 16px;
  line-height: 1.55;
  color: #1d1d1f;
  font-weight: 600;
}
.pushed {
  margin-top: 10px;
  padding: 10px 12px;
  border-radius: 14px;
  background: #f2f2f7;
}
.hint-open {
  margin: 0;
  font-size: 16px;
  line-height: 1.55;
  color: #1d1d1f;
}
.hint-open + .hint-open { margin-top: 8px; }
.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 12px;
}
.layer-btn {
  border: 1px solid #d2d2d7;
  background: #fff;
  color: #1d1d1f;
  border-radius: 999px;
  padding: 8px 16px;
  font-size: 15px;
  font-weight: 650;
  line-height: 1.3;
  cursor: pointer;
}
.layer-btn.solid {
  background: #4f46e5;
  border-color: #4f46e5;
  color: #fff;
}
.layer-btn:disabled { opacity: 0.45; cursor: default; }
.note {
  margin: 8px 0 0;
  font-size: 14px;
  color: #6e6e73;
}
</style>
