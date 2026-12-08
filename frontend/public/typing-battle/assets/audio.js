// 音效：Web Audio API 程序化生成
let audioCtx = null;
function getCtx() {
  if (!audioCtx) {
    try { audioCtx = new (window.AudioContext || window.webkitAudioContext)(); }
    catch (e) { audioCtx = null; }
  }
  if (audioCtx && audioCtx.state === 'suspended') audioCtx.resume();
  return audioCtx;
}

// 解锁音频（在用户交互后调用一次）
export function unlockAudio() {
  const ctx = getCtx();
  if (!ctx) return;
  const osc = ctx.createOscillator();
  const gain = ctx.createGain();
  gain.gain.value = 0;
  osc.connect(gain); gain.connect(ctx.destination);
  osc.start(); osc.stop(ctx.currentTime + 0.01);
}

function tone({ freq = 440, duration = 0.15, type = 'sine', volume = 0.18, attack = 0.005, release = 0.05, freqEnd }) {
  const ctx = getCtx();
  if (!ctx) return;
  const osc = ctx.createOscillator();
  const gain = ctx.createGain();
  osc.type = type;
  osc.frequency.setValueAtTime(freq, ctx.currentTime);
  if (freqEnd != null) {
    osc.frequency.exponentialRampToValueAtTime(Math.max(freqEnd, 1), ctx.currentTime + duration);
  }
  gain.gain.setValueAtTime(0, ctx.currentTime);
  gain.gain.linearRampToValueAtTime(volume, ctx.currentTime + attack);
  gain.gain.linearRampToValueAtTime(0, ctx.currentTime + duration + release);
  osc.connect(gain); gain.connect(ctx.destination);
  osc.start();
  osc.stop(ctx.currentTime + duration + release + 0.02);
}

// 单字符命中（开火声）
export function sfxShoot() {
  tone({ freq: 1400, freqEnd: 600, duration: 0.06, type: 'square', volume: 0.06 });
}
// 单词完成击杀
export function sfxKill() {
  tone({ freq: 880, duration: 0.08, type: 'sine', volume: 0.18 });
  setTimeout(() => tone({ freq: 1320, duration: 0.12, type: 'sine', volume: 0.16 }), 50);
}
// 错字
export function sfxWrong() {
  tone({ freq: 220, freqEnd: 110, duration: 0.18, type: 'square', volume: 0.18 });
}
// 受伤
export function sfxHurt() {
  tone({ freq: 180, freqEnd: 60, duration: 0.35, type: 'sawtooth', volume: 0.22 });
}
// 升级波次
export function sfxWaveUp() {
  const seq = [523, 659, 784, 1047];
  seq.forEach((f, i) => setTimeout(() => tone({ freq: f, duration: 0.1, type: 'sine', volume: 0.16 }), i * 80));
}
// BOSS 警报
export function sfxBoss() {
  tone({ freq: 110, freqEnd: 220, duration: 0.4, type: 'sawtooth', volume: 0.22 });
  setTimeout(() => tone({ freq: 110, freqEnd: 220, duration: 0.4, type: 'sawtooth', volume: 0.22 }), 200);
}
// 游戏结束
export function sfxGameOver() {
  const seq = [523, 440, 349, 262, 196];
  seq.forEach((f, i) => setTimeout(() => tone({ freq: f, duration: 0.18, type: 'triangle', volume: 0.2 }), i * 100));
}
// 锁定切换
export function sfxLock() {
  tone({ freq: 1760, duration: 0.04, type: 'sine', volume: 0.08 });
}
// 连击
export function sfxCombo(level) {
  const base = 880 + Math.min(level, 10) * 60;
  tone({ freq: base, duration: 0.06, type: 'triangle', volume: 0.1 });
}
