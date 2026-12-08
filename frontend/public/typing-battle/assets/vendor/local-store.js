// local-store.js — localStorage 封装，自动加 app 前缀避免不同 app 之间串 key。
//
// localStorage 仅用于 UI 状态（侧边栏开合、当前 tab、未提交草稿、性能缓存等）。
// 业务数据请用 AppData。

function resolveArtifactId() {
  const segs = location.pathname.split('/').filter(Boolean);
  const i = segs.indexOf('app');
  if (i >= 0 && segs[i + 1]) return segs[i + 1];
  return 'unknown';
}

const NS = 'app:' + resolveArtifactId() + ':';

export const Local = {
  get(key, fallback = null) {
    const raw = localStorage.getItem(NS + key);
    if (raw == null) return fallback;
    try { return JSON.parse(raw); } catch { return fallback; }
  },
  set(key, value) { localStorage.setItem(NS + key, JSON.stringify(value)); },
  del(key) { localStorage.removeItem(NS + key); },
  clear() {
    for (let i = localStorage.length - 1; i >= 0; i--) {
      const k = localStorage.key(i);
      if (k && k.startsWith(NS)) localStorage.removeItem(k);
    }
  },
};
