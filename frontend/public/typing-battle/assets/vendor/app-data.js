// app-data.js — 应用 KV 存储 SDK。
// 业务数据请优先用 AppData，UI 状态/草稿用 local-store.js。
//
// const v = await AppData.get('foo', defaultValue);
// await AppData.set('foo', { ... });
// await AppData.del('foo');
// const list = await AppData.list('prefix:', 200);

function resolveArtifactId() {
  const segs = location.pathname.split('/').filter(Boolean);
  const i = segs.indexOf('app');
  if (i >= 0 && segs[i + 1]) return segs[i + 1];
  throw new Error('AppData: 页面必须挂在 /app/{aid}/ 下');
}

const ARTIFACT_ID = resolveArtifactId();
const BASE = '/api/v1/app/' + ARTIFACT_ID + '/data';

function utf8ToBase64(str) {
  const bytes = new TextEncoder().encode(str);
  let bin = '';
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin);
}

function base64ToUtf8(b64) {
  const bin = atob(b64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return new TextDecoder().decode(bytes);
}

async function unwrap(resp) {
  if (!resp.ok) throw new Error('AppData HTTP ' + resp.status);
  const j = await resp.json();
  if (j && (j.code === '0' || j.code === 0)) return j.result;
  throw new Error('AppData: ' + (j && j.message ? j.message : 'unknown'));
}

export const AppData = {
  async get(key, fallback = null) {
    const data = await unwrap(await fetch(BASE + '/' + encodeURIComponent(key), { credentials: 'include' }));
    if (!data || data.valueBase64 == null) return fallback;
    try { return JSON.parse(base64ToUtf8(data.valueBase64)); } catch { return fallback; }
  },
  async set(key, value) {
    return unwrap(await fetch(BASE + '/' + encodeURIComponent(key), {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'text/plain;charset=utf-8' },
      body: utf8ToBase64(JSON.stringify(value)),
    }));
  },
  async del(key) {
    return unwrap(await fetch(BASE + '/' + encodeURIComponent(key), { method: 'DELETE', credentials: 'include' }));
  },
  async list(prefix = '', limit = 200) {
    const data = await unwrap(await fetch(BASE + '/list', {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ prefix, limit }),
    }));
    return (data || []).map(item => {
      let value = null;
      if (item.valueBase64) {
        try { value = JSON.parse(base64ToUtf8(item.valueBase64)); } catch { /* ignore */ }
      }
      return { key: item.key, value, byteLength: item.byteLength, updatedAt: item.updatedAt };
    });
  },
};
