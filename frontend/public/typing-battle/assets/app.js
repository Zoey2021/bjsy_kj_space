// 主入口：UI 状态机 + 输入处理 + 排行榜
import { Game, Phase } from './game.js?v=20261203';
import { unlockAudio, sfxGameOver } from './audio.js?v=20261203';

const $ = (id) => document.getElementById(id);

const screens = {
  intro: $('screen-intro'),
  pause: $('screen-pause'),
  wave: $('screen-wave'),
  over: $('screen-over'),
  board: $('screen-board'),
  closed: $('screen-closed'),
};

function showScreen(name) {
  Object.entries(screens).forEach(([k, el]) => el.classList.toggle('hidden', k !== name));
  if (name == null) Object.values(screens).forEach(el => el.classList.add('hidden'));
}
function hideAllScreens() {
  Object.values(screens).forEach(el => el.classList.add('hidden'));
}

function showHud(show) {
  $('hud').classList.toggle('hidden', !show);
  $('typing-bar').classList.toggle('hidden', !show);
}

const canvas = $('game-canvas');

const game = new Game(canvas, {
  onHud: (snap) => {
    $('hud-wave').textContent = snap.wave;
    $('hud-score').textContent = snap.score;
    $('hud-combo').textContent = '×' + Math.max(snap.combo, 1);
    $('hud-hp-fill').style.width = Math.max(0, (snap.hp / snap.maxHp) * 100) + '%';
  },
  onWaveBanner: ({ wave, isBoss, difficulty }) => {
    $('wave-num').textContent = wave;
    const tag = $('wave-tag');
    if (isBoss) {
      tag.textContent = `${difficulty} · BOSS 来袭`;
      tag.classList.add('boss');
    } else {
      tag.textContent = `${difficulty} · 普通波次`;
      tag.classList.remove('boss');
    }
    showScreen('wave');
    setTimeout(() => {
      // 仅在仍处于 banner 状态时移除
      if (game.phase === Phase.PLAYING || game.phase === Phase.WAVE_BANNER) {
        hideAllScreens();
        showHud(true);
        focusInput();
      }
    }, 1800);
  },
  onGameOver: async (info) => {
    sfxGameOver();
    showHud(false);
    $('result-score').textContent = info.score;
    $('result-wave').textContent = info.wave;
    $('result-combo').textContent = info.maxCombo;
    $('result-kills').textContent = info.kills;
    $('result-acc').textContent = info.accuracy + '%';
    // 星级
    const stars = info.accuracy >= 90 ? '★★★' : info.accuracy >= 70 ? '★★☆' : info.accuracy >= 50 ? '★☆☆' : '☆☆☆';
    $('result-stars').textContent = stars;

    // 保存到排行榜
    const isNew = await saveScore(info);
    $('new-record').classList.toggle('hidden', !isNew);
    showScreen('over');
  },
  onFloat: ({ x, y, text, color, size }) => {
    showFloat(x, y, text, color, size);
  },
});

// 飘字
function showFloat(x, y, text, color = '#65f8f4', size = 18) {
  const layer = $('float-layer');
  const el = document.createElement('div');
  el.className = 'float-text';
  el.textContent = text;
  el.style.left = x + 'px';
  el.style.top = y + 'px';
  el.style.color = color;
  el.style.fontSize = size + 'px';
  layer.appendChild(el);
  setTimeout(() => el.remove(), 1100);
}

// ====== 输入逻辑 ======
const inputEl = $('typing-input');
const currentEl = $('typing-current');
const fireBtn = $('btn-fire');

function focusInput() {
  if (game.phase !== Phase.PLAYING) return;
  setTimeout(() => {
    try {
      inputEl.focus();
    } catch (e) {}
  }, 60);
}

function updateCurrentText() {
  const e = game.lockedEnemy;
  if (!e) {
    currentEl.innerHTML = '<span style="color:#6a85a8">输入怪物头顶文字 · 支持拼音选词与回车</span>';
    return;
  }
  const typed = e.word.substring(0, e.typed);
  const rest = e.word.substring(e.typed);
  currentEl.innerHTML = `<span class="matched">${escapeHtml(typed)}</span><span class="pending">${escapeHtml(rest)}</span>`;
}

function escapeHtml(s) {
  return s.replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

// 统一消费输入的文字串（单字或整词）
function submitText(text) {
  if (game.phase !== Phase.PLAYING) return;
  if (!text || typeof text !== 'string') return;
  const clean = text.trim();
  if (!clean) return;

  const result = game.handleText(clean);
  if (!result.ok) {
    inputEl.classList.remove('shake');
    void inputEl.offsetWidth;
    inputEl.classList.add('shake');
  }
  updateCurrentText();
}

let isComposing = false;

// 监听组合输入开始
inputEl.addEventListener('compositionstart', () => {
  isComposing = true;
});

// 监听组合输入更新
inputEl.addEventListener('compositionupdate', () => {
  isComposing = true;
});

// 监听组合输入结束（中文拼音选词上屏的核心时机）
inputEl.addEventListener('compositionend', (e) => {
  isComposing = false;
  // 多数现代浏览器选词结果在 e.data 中，部分在 inputEl.value
  const candidate = (e.data && typeof e.data === 'string' && e.data.trim())
    ? e.data
    : inputEl.value;
  inputEl.value = '';
  if (candidate) {
    submitText(candidate);
  }
});

// 普通输入监听（兼容直接按键上屏、粘贴，或非合成输入）
inputEl.addEventListener('input', () => {
  if (isComposing) return;
  const v = inputEl.value;
  if (!v) return;
  inputEl.value = '';
  submitText(v);
});

// 键盘按键（回车直接攻击、ESC 暂停）
inputEl.addEventListener('keydown', (e) => {
  if (e.key === 'Escape') {
    e.preventDefault();
    if (game.phase === Phase.PLAYING) {
      game.pause();
      showHud(false);
      showScreen('pause');
    }
    return;
  }
  if (e.key === 'Enter') {
    e.preventDefault();
    if (!isComposing) {
      const v = inputEl.value;
      inputEl.value = '';
      if (v) submitText(v);
    }
  }
});

// 攻击按钮点击
if (fireBtn) {
  fireBtn.addEventListener('click', (e) => {
    e.preventDefault();
    const v = inputEl.value;
    inputEl.value = '';
    if (v) submitText(v);
    focusInput();
  });
}

// 桌面端无输入框焦点时的兜底：任意非功能键自动激活输入框
window.addEventListener('keydown', (e) => {
  const t = e.target;
  const isEditable = t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.isContentEditable);
  if (isEditable) return;
  if (game.phase !== Phase.PLAYING) {
    if (e.key === 'Escape') return;
    return;
  }
  if (e.key === 'Escape') {
    game.pause();
    showHud(false);
    showScreen('pause');
    return;
  }
  focusInput();
});

// ====== 按钮事件 ======
async function canPlayNow() {
  try {
    const res = await fetch('/api/learn/typing-battle/settings', { headers: authHeaders() });
    const body = await res.json();
    if (body && body.data && body.data.canPlay === false) return false;
  } catch (e) {
    // 读不到开关时按开放处理，避免上课时误关
  }
  return true;
}

function showClosed() {
  showHud(false);
  showScreen('closed');
}

async function startIfOpen() {
  if (!(await canPlayNow())) {
    showClosed();
    return;
  }
  unlockAudio();
  hideAllScreens();
  showHud(true);
  game.startGame();
  game.hooks.onHud(game.snapshot());
  focusInput();
}

$('btn-start').addEventListener('click', () => {
  startIfOpen();
});

$('btn-show-board').addEventListener('click', async () => {
  if (!(await canPlayNow())) {
    showClosed();
    return;
  }
  await renderBoard();
  showScreen('board');
});
$('btn-show-board2').addEventListener('click', async () => {
  if (!(await canPlayNow())) {
    showClosed();
    return;
  }
  await renderBoard();
  showScreen('board');
});
$('btn-board-back').addEventListener('click', () => {
  if (game.phase === Phase.GAME_OVER) {
    showScreen('over');
  } else {
    showScreen('intro');
  }
});
const clearBtn = $('btn-board-clear');
if (clearBtn) clearBtn.classList.add('hidden');

$('btn-pause').addEventListener('click', () => {
  if (game.phase === Phase.PLAYING) {
    game.pause();
    showHud(false);
    showScreen('pause');
  }
});

$('btn-resume').addEventListener('click', () => {
  hideAllScreens();
  showHud(true);
  game.resume();
  focusInput();
});
$('btn-restart-from-pause').addEventListener('click', () => {
  startIfOpen();
});
$('btn-quit').addEventListener('click', () => {
  game.quit();
  showHud(false);
  showScreen('intro');
});
$('btn-retry').addEventListener('click', () => {
  startIfOpen();
});
$('btn-back-home').addEventListener('click', () => {
  game.quit();
  showHud(false);
  showScreen('intro');
});

// 当 lockedEnemy 变化时刷新底部展示
setInterval(updateCurrentText, 100);

// ====== 排行榜（记在学习空间，按班级保存每人最高分）======
function authHeaders() {
  const token = localStorage.getItem('token') || '';
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = 'Bearer ' + token;
  return headers;
}

async function loadBoard() {
  const res = await fetch('/api/learn/typing-battle/board', { headers: authHeaders() });
  const body = await res.json();
  if (!res.ok || !body || body.code !== 200) {
    throw new Error((body && body.message) || '排行榜读取失败');
  }
  return body.data || { title: '排行榜', list: [] };
}

async function saveScore(info) {
  const res = await fetch('/api/learn/typing-battle/score', {
    method: 'POST',
    headers: authHeaders(),
    body: JSON.stringify({
      score: info.score,
      wave: info.wave,
      combo: info.maxCombo,
      accuracy: info.accuracy,
      kills: info.kills,
    }),
  });
  const body = await res.json().catch(() => null);
  if (!res.ok || !body || body.code !== 200) return false;
  return !!(body.data && body.data.personalBest);
}

async function renderBoard() {
  const ol = $('board-list');
  ol.innerHTML = '';
  let data = { title: '排行榜', list: [] };
  try {
    data = await loadBoard();
  } catch (e) {
    $('board-empty').textContent = '排行榜暂时读不到，请重新登录后再看。';
    $('board-empty').classList.remove('hidden');
    return;
  }
  const title = document.querySelector('#screen-board .title-glow');
  if (title) title.textContent = data.title || '排行榜';
  const list = Array.isArray(data.list) ? data.list : [];
  $('board-empty').textContent = '还没有记录，去打一局吧！';
  $('board-empty').classList.toggle('hidden', list.length > 0);
  list.forEach((it, idx) => {
    const li = document.createElement('li');
    const cls = idx === 0 ? 'gold' : idx === 1 ? 'silver' : idx === 2 ? 'bronze' : '';
    li.className = 'board-row ' + cls;
    const date = it.at ? new Date(it.at) : null;
    const dateStr = date && !isNaN(date.getTime()) ? `${date.getMonth() + 1}/${date.getDate()}` : '';
    const who = escapeHtml(it.name || '同学');
    const clazz = it.className ? escapeHtml(it.className) + ' · ' : '';
    li.innerHTML = `
      <div class="board-rank">${idx + 1}</div>
      <div>
        <div class="board-score">${who} · ${it.score} 分</div>
        <div class="board-meta">${clazz}第 ${it.wave} 波 · 连击 ${it.combo} · 命中 ${it.accuracy}%</div>
      </div>
      <div></div>
      <div class="board-meta">${dateStr}</div>
    `;
    ol.appendChild(li);
  });
}

// ====== 初始化 ======
showScreen('intro');
showHud(false);
canPlayNow().then((ok) => {
  if (!ok) showClosed();
});

// 防止 iOS 双击缩放
document.addEventListener('gesturestart', (e) => e.preventDefault());

// 触屏：点击画布也能触发输入框聚焦
canvas.addEventListener('click', () => {
  if (game.phase === Phase.PLAYING) focusInput();
});
