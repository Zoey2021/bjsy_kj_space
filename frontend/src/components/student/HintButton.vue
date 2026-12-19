<template>
  <button
    type="button"
    class="hint-btn"
    :class="{ compact, disabled, on: active }"
    :disabled="disabled"
    :aria-pressed="active ? 'true' : 'false'"
    @click="$emit('click')"
  >
    <span class="btn-icon" aria-hidden="true">
      <svg viewBox="0 0 24 24">
        <path d="M9 18h6m-5 3h4M12 3a6 6 0 0 0-3.6 10.8c.5.4.8.9.9 1.5l.1.7h5.2l.1-.7c.1-.6.4-1.1.9-1.5A6 6 0 0 0 12 3Z" />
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
  label: { type: String, default: '需要提示' },
  hint: { type: String, default: '' },
  compact: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
  showText: { type: Boolean, default: true },
  active: { type: Boolean, default: false }
})

defineEmits(['click'])
</script>

<style scoped>
.hint-btn {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1.5px solid #fcd34d;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: transform 0.15s ease, border-color 0.15s ease, box-shadow 0.15s ease;
}
.hint-btn:hover {
  border-color: #f59e0b;
  box-shadow: 0 8px 20px rgba(245, 158, 11, 0.16);
}
.hint-btn:active { transform: scale(0.97); }
.hint-btn.on {
  border-color: #f59e0b;
  background: #fffbeb;
  box-shadow: 0 8px 20px rgba(245, 158, 11, 0.2);
}
.hint-btn.on .btn-icon { background: #f59e0b; color: #fff; }
.hint-btn:focus-visible {
  outline: 3px solid rgba(245, 158, 11, 0.4);
  outline-offset: 2px;
}
.hint-btn.compact { padding: 10px 12px; gap: 8px; }
.hint-btn.disabled {
  opacity: 0.45;
  cursor: default;
  pointer-events: none;
}

.btn-icon {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: #fef3c7;
  color: #d97706;
}
.hint-btn.compact .btn-icon { width: 32px; height: 32px; }
.btn-icon svg {
  width: 24px;
  height: 24px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.hint-btn.compact .btn-icon svg { width: 20px; height: 20px; }

.btn-text { display: flex; flex-direction: column; gap: 2px; }
.btn-text b { font-size: 15px; font-weight: 700; color: #1d1d1f; }
.btn-text small { font-size: 12px; color: #94a3b8; }
</style>
