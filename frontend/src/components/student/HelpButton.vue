<template>
  <button
    type="button"
    class="help-btn"
    :class="{ compact, disabled, on: active }"
    :disabled="disabled"
    :aria-pressed="active ? 'true' : 'false'"
    @click="$emit('click')"
  >
    <span class="btn-icon" aria-hidden="true">
      <svg viewBox="0 0 24 24">
        <path d="M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18Zm-1 7.2c0-.4.4-.8.9-.8h.3c.5 0 .9.3.9.8 0 .4-.2.6-.6.9l-.9.6c-.4.3-.7.7-.7 1.3v.3h2v-.3c0-.4.2-.6.6-.9l.9-.6c.4-.3.7-.7.7-1.3 0-1.4-1.2-2.6-2.8-2.6h-.3c-1.6 0-2.9 1.2-2.9 2.6h2ZM12 17.2a1.1 1.1 0 1 1 0-2.2 1.1 1.1 0 0 1 0 2.2Z" />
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
  label: { type: String, default: '需要帮助' },
  hint: { type: String, default: '' },
  compact: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
  showText: { type: Boolean, default: true },
  active: { type: Boolean, default: false }
})

defineEmits(['click'])
</script>

<style scoped>
.help-btn {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1.5px solid #e2e8f0;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: transform 0.15s ease, border-color 0.15s ease, box-shadow 0.15s ease;
}
.help-btn:hover {
  border-color: #6366f1;
  box-shadow: 0 8px 20px rgba(79, 70, 229, 0.14);
}
.help-btn:active { transform: scale(0.97); }
.help-btn.on {
  border-color: #4f46e5;
  background: #eef2ff;
  box-shadow: 0 8px 20px rgba(79, 70, 229, 0.18);
}
.help-btn.on .btn-icon { background: #4f46e5; color: #fff; }
.help-btn:focus-visible {
  outline: 3px solid rgba(79, 70, 229, 0.4);
  outline-offset: 2px;
}
.help-btn.compact { padding: 10px 12px; gap: 8px; }
.help-btn.disabled {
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
  background: #eef2ff;
  color: #4f46e5;
}
.help-btn.compact .btn-icon { width: 32px; height: 32px; }
.btn-icon svg {
  width: 24px;
  height: 24px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.help-btn.compact .btn-icon svg { width: 20px; height: 20px; }

.btn-text { display: flex; flex-direction: column; gap: 2px; }
.btn-text b { font-size: 15px; font-weight: 700; color: #1d1d1f; }
.btn-text small { font-size: 12px; color: #94a3b8; }
</style>
