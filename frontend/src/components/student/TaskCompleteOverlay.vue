<template>
  <Teleport to="body">
    <Transition name="celebrate">
      <div v-if="visible" class="celebrate-mask" role="dialog" aria-modal="true" :aria-label="title" @click.self="close">
        <div class="confetti-layer" aria-hidden="true">
          <i v-for="c in confetti" :key="c.id" class="confetti" :style="confettiStyle(c)"></i>
        </div>

        <div class="celebrate-card">
          <div class="badge-ring" aria-hidden="true">
            <svg viewBox="0 0 64 64" class="badge-svg">
              <circle class="badge-pulse" cx="32" cy="32" r="28" />
              <path class="badge-tick" d="M20 33l8 8 16-18" />
            </svg>
          </div>

          <h2 class="celebrate-title">{{ displayTitle }}</h2>
          <p v-if="displaySubtitle" class="celebrate-sub">{{ displaySubtitle }}</p>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup>
import { nextTick, ref } from 'vue'

const props = defineProps({
  title: { type: String, default: '恭喜你！完成任务！' },
  subtitle: { type: String, default: '' },
  autoClose: { type: Number, default: 3200 }
})

const emit = defineEmits(['close'])

const visible = ref(false)
const confetti = ref([])
const displayTitle = ref(props.title)
const displaySubtitle = ref(props.subtitle)
let autoCloseTimer = null

const COLORS = ['#6366f1', '#f59e0b', '#10b981', '#f472b6', '#38bdf8', '#a78bfa']

const confettiStyle = (c) => ({
  left: c.x + '%',
  width: c.size + 'px',
  height: c.size * (c.round ? 1 : 0.45) + 'px',
  background: c.color,
  borderRadius: c.round ? '50%' : '2px',
  animationDelay: c.delay + 'ms',
  animationDuration: c.duration + 'ms'
})

const spawnConfetti = () => {
  const pieces = []
  for (let i = 0; i < 36; i++) {
    pieces.push({
      id: i,
      x: Math.random() * 100,
      size: 6 + Math.random() * 8,
      color: COLORS[i % COLORS.length],
      round: Math.random() > 0.5,
      delay: Math.random() * 500,
      duration: 2600 + Math.random() * 1600
    })
  }
  confetti.value = pieces
}

const open = async (opts = {}) => {
  displayTitle.value = opts.title != null ? opts.title : props.title
  displaySubtitle.value = opts.subtitle != null ? opts.subtitle : props.subtitle
  spawnConfetti()
  visible.value = false
  await nextTick()
  visible.value = true
  if (autoCloseTimer) clearTimeout(autoCloseTimer)
  if (props.autoClose > 0) {
    autoCloseTimer = setTimeout(close, props.autoClose)
  }
}

const close = () => {
  visible.value = false
  emit('close')
}

defineExpose({ open, close })
</script>

<style scoped>
.celebrate-mask {
  position: fixed;
  inset: 0;
  z-index: 5000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: rgba(15, 23, 42, 0.45);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
}
.celebrate-card {
  position: relative;
  z-index: 1;
  width: min(420px, 100%);
  padding: 40px 28px;
  border-radius: 28px;
  background: rgba(255, 255, 255, 0.96);
  border: 1px solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 28px 80px rgba(15, 23, 42, 0.28);
  text-align: center;
}

.badge-ring {
  width: 88px;
  height: 88px;
  margin: 0 auto 18px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: linear-gradient(135deg, #eef2ff 0%, #e0f2fe 100%);
}
.badge-svg {
  width: 64px;
  height: 64px;
  overflow: visible;
}
.badge-pulse {
  fill: none;
  stroke: #4f46e5;
  stroke-width: 3;
  stroke-linecap: round;
  transform-origin: 32px 32px;
  animation: ring-pop 0.6s cubic-bezier(0.34, 1.56, 0.64, 1) both;
}
.badge-tick {
  fill: none;
  stroke: #10b981;
  stroke-width: 6;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-dasharray: 40;
  stroke-dashoffset: 40;
  animation: tick-draw 0.5s 0.3s ease-out forwards;
}
@keyframes ring-pop {
  0% { transform: scale(0.3); opacity: 0; }
  60% { transform: scale(1.15); opacity: 1; }
  100% { transform: scale(1); opacity: 1; }
}
@keyframes tick-draw {
  to { stroke-dashoffset: 0; }
}

.celebrate-title {
  margin: 0;
  font-size: 26px;
  font-weight: 800;
  line-height: 1.35;
  color: #1d1d1f;
}
.celebrate-sub {
  margin: 8px 0 0;
  font-size: 15px;
  line-height: 1.6;
  color: #6e6e73;
}

.confetti-layer {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
}
.confetti {
  position: absolute;
  top: -20px;
  animation-name: confetti-fall;
  animation-timing-function: linear;
  animation-fill-mode: both;
}
@keyframes confetti-fall {
  0% { transform: translateY(-4vh) rotate(0deg); opacity: 1; }
  100% { transform: translateY(110vh) rotate(720deg); opacity: 0.6; }
}

.celebrate-enter-active { transition: opacity 0.25s ease; }
.celebrate-leave-active { transition: opacity 0.2s ease; }
.celebrate-enter-from, .celebrate-leave-to { opacity: 0; }
.celebrate-enter-active .celebrate-card { transition: transform 0.4s cubic-bezier(0.34, 1.56, 0.64, 1); }
.celebrate-enter-from .celebrate-card { transform: scale(0.8); }

@media (prefers-reduced-motion: reduce) {
  .confetti { display: none; }
  .badge-pulse, .badge-tick, .confetti-fall { animation: none; }
}
</style>
