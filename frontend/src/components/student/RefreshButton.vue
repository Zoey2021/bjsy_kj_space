<template>
  <button type="button" class="refresh-btn" :class="{ compact }" @click="$emit('click')">
    <span class="btn-icon" aria-hidden="true">
      <svg viewBox="0 0 24 24">
        <path d="M20 12a8 8 0 1 1-2.3-5.6M20 4v4h-4" />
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
  label: { type: String, default: '刷新任务' },
  hint: { type: String, default: '重新开始' },
  compact: { type: Boolean, default: false },
  showText: { type: Boolean, default: true }
})

defineEmits(['click'])
</script>

<style scoped>
.refresh-btn {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1.5px solid #a7f3d0;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: transform 0.15s ease, border-color 0.15s ease, box-shadow 0.15s ease;
}
.refresh-btn:hover {
  border-color: #34d399;
  box-shadow: 0 8px 20px rgba(16, 185, 129, 0.16);
}
.refresh-btn:active { transform: scale(0.97); }
.refresh-btn:focus-visible {
  outline: 3px solid rgba(16, 185, 129, 0.4);
  outline-offset: 2px;
}
.refresh-btn.compact { padding: 10px 12px; gap: 8px; }
.btn-icon {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: #d1fae5;
  color: #059669;
}
.refresh-btn.compact .btn-icon { width: 32px; height: 32px; }
.btn-icon svg {
  width: 24px;
  height: 24px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.refresh-btn.compact .btn-icon svg { width: 20px; height: 20px; }
.btn-text { display: flex; flex-direction: column; gap: 2px; }
.btn-text b { font-size: 15px; font-weight: 700; color: #1d1d1f; }
.btn-text small { font-size: 12px; color: #94a3b8; }
</style>
