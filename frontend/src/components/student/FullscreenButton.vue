<template>
  <button type="button" class="fs-btn" :class="{ compact }" @click="$emit('click')">
    <span class="btn-icon" aria-hidden="true">
      <svg viewBox="0 0 24 24">
        <path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5" />
      </svg>
    </span>
    <span v-if="showText" class="btn-text">
      <b>{{ label }}</b>
      <small v-if="hint">{{ hint }}</small>
    </span>
  </button>
</template>

<script setup>
defineProps({
  label: { type: String, default: '全屏显示' },
  hint: { type: String, default: '铺满整个屏幕' },
  compact: { type: Boolean, default: false },
  showText: { type: Boolean, default: true }
})

defineEmits(['click'])
</script>

<style scoped>
.fs-btn {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1.5px solid #c7d2fe;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: transform 0.15s ease, border-color 0.15s ease, box-shadow 0.15s ease;
}
.fs-btn:hover {
  border-color: #818cf8;
  box-shadow: 0 8px 20px rgba(99, 102, 241, 0.16);
}
.fs-btn:active { transform: scale(0.97); }
.fs-btn:focus-visible {
  outline: 3px solid rgba(99, 102, 241, 0.4);
  outline-offset: 2px;
}
.fs-btn.compact { padding: 10px 12px; gap: 8px; }
.btn-icon {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: #e0e7ff;
  color: #6366f1;
}
.fs-btn.compact .btn-icon { width: 32px; height: 32px; }
.btn-icon svg {
  width: 24px;
  height: 24px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.fs-btn.compact .btn-icon svg { width: 20px; height: 20px; }
.btn-text { display: flex; flex-direction: column; gap: 2px; }
.btn-text b { font-size: 15px; font-weight: 700; color: #1d1d1f; }
.btn-text small { font-size: 12px; color: #94a3b8; }
</style>
