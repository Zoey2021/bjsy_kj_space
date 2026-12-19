<template>
  <Teleport to="body">
    <Transition name="think">
      <div v-if="visible" class="think-mask" role="dialog" aria-modal="true" :aria-label="title" @click.self="close">
        <div class="bubble-layer" aria-hidden="true">
          <span v-for="b in bubbles" :key="b.id" class="bubble" :style="bubbleStyle(b)"></span>
        </div>

        <div class="think-card">
          <div class="mascot" aria-hidden="true">
            <svg viewBox="0 0 64 64" class="mascot-svg">
              <circle class="m-face" cx="32" cy="34" r="20" />
              <circle class="m-eye" cx="26" cy="31" r="2.4" />
              <circle class="m-eye" cx="38" cy="31" r="2.4" />
              <path class="m-mouth" d="M27 41c2 2 8 2 10 0" />
              <path class="m-arm" d="M14 30l-3-3" />
              <path class="m-arm" d="M50 30l3-3" />
              <g class="m-shake">
                <circle class="m-dot" cx="14" cy="22" r="3" />
                <circle class="m-dot" cx="50" cy="22" r="3" />
              </g>
            </svg>
          </div>

          <h2 class="think-title">{{ title }}</h2>
          <p v-if="subtitle" class="think-sub">{{ subtitle }}</p>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup>
import { ref } from 'vue'

const props = defineProps({
  title: { type: String, default: '请耐心一点，认真思考' },
  subtitle: { type: String, default: '' },
  autoClose: { type: Number, default: 0 }
})

const emit = defineEmits(['close'])

const visible = ref(false)
const bubbles = ref([])
let autoCloseTimer = null
let title = props.title
let subtitle = props.subtitle

const BUBBLE_COLORS = ['#c7d2fe', '#fde68a', '#bfdbfe', '#fbcfe8', '#a7f3d0']

const bubbleStyle = (b) => ({
  left: b.x + '%',
  width: b.size + 'px',
  height: b.size + 'px',
  background: b.color,
  animationDelay: b.delay + 'ms',
  animationDuration: b.duration + 'ms'
})

const spawnBubbles = () => {
  const list = []
  for (let i = 0; i < 18; i++) {
    list.push({
      id: i,
      x: 5 + Math.random() * 90,
      size: 8 + Math.random() * 18,
      color: BUBBLE_COLORS[i % BUBBLE_COLORS.length],
      delay: Math.random() * 900,
      duration: 3200 + Math.random() * 1800
    })
  }
  bubbles.value = list
}

const open = (opts = {}) => {
  if (opts.title != null) title = opts.title
  if (opts.subtitle != null) subtitle = opts.subtitle
  spawnBubbles()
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
.think-mask {
  position: fixed;
  inset: 0;
  z-index: 5000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: rgba(30, 41, 59, 0.38);
  backdrop-filter: blur(5px);
  -webkit-backdrop-filter: blur(5px);
}
.think-card {
  position: relative;
  z-index: 1;
  width: min(400px, 100%);
  padding: 40px 28px;
  border-radius: 28px;
  background: rgba(255, 255, 255, 0.97);
  border: 1px solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 28px 80px rgba(15, 23, 42, 0.24);
  text-align: center;
}

.mascot {
  width: 96px;
  height: 96px;
  margin: 0 auto 20px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: linear-gradient(135deg, #fef3c7 0%, #fde68a 100%);
}
.mascot-svg {
  width: 64px;
  height: 64px;
  overflow: visible;
}
.m-face {
  fill: #fff7ed;
  stroke: #f59e0b;
  stroke-width: 2.5;
}
.m-eye { fill: #92400e; }
.m-mouth {
  fill: none;
  stroke: #92400e;
  stroke-width: 2.5;
  stroke-linecap: round;
}
.m-arm {
  fill: none;
  stroke: #f59e0b;
  stroke-width: 2.5;
  stroke-linecap: round;
  animation: arm-wave 1.4s ease-in-out infinite;
}
.m-arm:nth-of-type(2) { animation-delay: 0.2s; }
.m-shake {
  transform-origin: 32px 20px;
  animation: gentle-shake 1.6s ease-in-out infinite;
}
.m-dot { fill: #fbbf24; }
@keyframes arm-wave {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-3px); }
}
@keyframes gentle-shake {
  0%, 100% { transform: rotate(0deg); }
  20% { transform: rotate(-6deg); }
  40% { transform: rotate(5deg); }
  60% { transform: rotate(-3deg); }
  80% { transform: rotate(2deg); }
}

.think-title {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  line-height: 1.4;
  color: #92400e;
}
.think-sub {
  margin: 8px 0 0;
  font-size: 15px;
  line-height: 1.6;
  color: #6e6e73;
}

.bubble-layer {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
}
.bubble {
  position: absolute;
  bottom: -40px;
  border-radius: 50%;
  animation-name: bubble-rise;
  animation-timing-function: ease-in;
  animation-fill-mode: both;
}
@keyframes bubble-rise {
  0% { transform: translateY(0) scale(0.7); opacity: 0; }
  20% { opacity: 0.85; }
  100% { transform: translateY(-115vh) scale(1.1); opacity: 0; }
}

.think-enter-active { transition: opacity 0.25s ease; }
.think-leave-active { transition: opacity 0.2s ease; }
.think-enter-from, .think-leave-to { opacity: 0; }
.think-enter-active .think-card { transition: transform 0.4s cubic-bezier(0.34, 1.56, 0.64, 1); }
.think-enter-from .think-card { transform: scale(0.85) translateY(12px); }

@media (prefers-reduced-motion: reduce) {
  .bubble { display: none; }
  .m-arm, .m-shake, .bubble-rise { animation: none; }
}
</style>
