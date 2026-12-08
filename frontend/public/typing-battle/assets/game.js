// 游戏核心引擎：Canvas 渲染 + 敌人系统 + 输入匹配
import { pickWord, pickBossWord, isBossWave, getDifficultyLabel } from './words.js?v=20261203';
import {
  sfxShoot, sfxKill, sfxWrong, sfxHurt, sfxWaveUp,
  sfxBoss, sfxLock, sfxCombo,
} from './audio.js?v=20261203';

// 资源（角色与怪物）
const ASSETS = {
  hero: '/typing-battle/assets/img/hero.jpg',
  slime: '/typing-battle/assets/img/slime.jpg',
  ghost: '/typing-battle/assets/img/ghost.jpg',
  goblin: '/typing-battle/assets/img/goblin.jpg',
  boss: '/typing-battle/assets/img/boss.jpg',
};

const ENEMY_TYPES = ['slime', 'ghost', 'goblin'];

const Phase = {
  INTRO: 'intro',
  WAVE_BANNER: 'wave_banner',
  PLAYING: 'playing',
  PAUSED: 'paused',
  GAME_OVER: 'game_over',
};

export class Game {
  constructor(canvas, hooks) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.hooks = hooks; // { onHud, onGameOver, onWaveBanner, onFloat }
    this.phase = Phase.INTRO;
    this.images = {};
    this.imagesLoaded = false;

    // 状态
    this.reset();

    // resize
    this.resize();
    window.addEventListener('resize', () => this.resize());

    // 加载图片
    this.loadImages();

    // 主循环
    this.lastTime = 0;
    requestAnimationFrame(this.tick.bind(this));
  }

  loadImages() {
    const keys = Object.keys(ASSETS);
    let loaded = 0;
    keys.forEach(k => {
      const img = new Image();
      img.crossOrigin = 'anonymous';
      img.onload = () => {
        loaded++;
        if (loaded === keys.length) this.imagesLoaded = true;
      };
      img.onerror = () => {
        loaded++;
        if (loaded === keys.length) this.imagesLoaded = true;
      };
      img.src = ASSETS[k];
      this.images[k] = img;
    });
  }

  resize() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const w = window.innerWidth;
    const h = window.innerHeight;
    this.canvas.width = w * dpr;
    this.canvas.height = h * dpr;
    this.canvas.style.width = w + 'px';
    this.canvas.style.height = h + 'px';
    this.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    this.viewW = w;
    this.viewH = h;
    this.cx = w / 2;
    this.cy = h / 2;
  }

  reset() {
    this.wave = 0;
    this.score = 0;
    this.combo = 0;
    this.maxCombo = 0;
    this.hp = 100;
    this.maxHp = 100;
    this.kills = 0;
    this.totalChars = 0;     // 总击键数（用于命中率）
    this.correctChars = 0;
    this.enemies = [];
    this.bullets = [];
    this.particles = [];
    this.lockedEnemy = null;
    this.toSpawn = 0;
    this.spawnTimer = 0;
    this.spawnInterval = 1500;
    this.waveKillsTotal = 0;
    this.bossActive = false;
    this.invincibleUntil = 0;
    this.shakeUntil = 0;
    this.shakeMag = 0;
  }

  startGame() {
    this.reset();
    this.startWave(1);
  }

  startWave(wave) {
    this.wave = wave;
    this.enemies = [];
    this.bullets = [];
    this.lockedEnemy = null;
    const isBoss = isBossWave(wave);
    this.bossActive = isBoss;
    if (isBoss) {
      this.toSpawn = 1;
      this.waveKillsTotal = 1;
      this.spawnInterval = 800;
    } else {
      // 关卡递增：N = 5 + wave*2，最多 24
      this.toSpawn = Math.min(5 + wave * 2, 24);
      this.waveKillsTotal = this.toSpawn;
      this.spawnInterval = Math.max(2200 - wave * 90, 700);
    }
    this.spawnTimer = 0;
    this.kills_in_wave = 0;
    this.phase = Phase.WAVE_BANNER;
    this.hooks.onWaveBanner({ wave, isBoss, difficulty: getDifficultyLabel(wave) });
    if (isBoss) sfxBoss(); else sfxWaveUp();
    setTimeout(() => {
      if (this.phase === Phase.WAVE_BANNER) this.phase = Phase.PLAYING;
    }, 1800);
  }

  spawnEnemy(forceBoss = false) {
    const isBoss = forceBoss;
    const word = isBoss ? pickBossWord(this.wave) : pickWord(this.wave);
    // 同一时刻避免有相同首字的两个敌人（解决锁定歧义），尝试 5 次
    let tries = 0;
    let chosen = word;
    while (tries < 5 && this.enemies.some(e => e.word[0] === chosen.w[0])) {
      chosen = isBoss ? pickBossWord(this.wave) : pickWord(this.wave);
      tries++;
    }
    // 边缘随机位置（屏幕外）
    const angle = Math.random() * Math.PI * 2;
    const radius = Math.max(this.viewW, this.viewH) * 0.6 + 80;
    const x = this.cx + Math.cos(angle) * radius;
    const y = this.cy + Math.sin(angle) * radius;
    const speedBase = isBoss ? 14 : 22 + this.wave * 1.6;
    const speed = (speedBase + (Math.random() - 0.5) * 8) / 1000; // 像素/ms
    const type = isBoss ? 'boss' : ENEMY_TYPES[Math.floor(Math.random() * ENEMY_TYPES.length)];
    const size = isBoss ? 120 : 56 + Math.random() * 12;
    const enemy = {
      id: Math.random().toString(36).slice(2),
      x, y, speed, size, type,
      word: chosen.w,
      meaning: chosen.m,
      typed: 0,
      hp: isBoss ? chosen.w.length : chosen.w.length, // 字母数即生命
      isBoss,
      wobble: Math.random() * Math.PI * 2,
    };
    this.enemies.push(enemy);
  }

  // 输入文字处理（外部调用，支持单字或词组多字）
  handleText(text) {
    if (this.phase !== Phase.PLAYING) return { ok: false };
    if (!text || typeof text !== 'string') return { ok: false };
    const clean = text.trim();
    if (!clean) return { ok: false };

    // 1. 优先尝试“整词完全匹配”场上存活怪物（极大优化中文词组/成语/诗句打字体验）
    let fullMatched = null;
    let bestDist = Infinity;
    for (const e of this.enemies) {
      const rest = e.word.substring(e.typed);
      if (e.word === clean || rest === clean) {
        const d = (e.x - this.cx) ** 2 + (e.y - this.cy) ** 2;
        if (d < bestDist) {
          bestDist = d;
          fullMatched = e;
        }
      }
    }

    if (fullMatched) {
      this.lockedEnemy = fullMatched;
      sfxLock();
      const needed = fullMatched.word.length - fullMatched.typed;
      for (let i = 0; i < needed; i++) {
        this.totalChars++;
      }
      for (let i = 0; i < needed; i++) {
        fullMatched.typed++;
        this.correctChars++;
        this.fireBullet(fullMatched);
      }
      sfxShoot();
      this.killEnemy(fullMatched);
      this.lockedEnemy = null;
      return { ok: true, killed: true, enemy: fullMatched };
    }

    // 2. 逐字符流水匹配，支持智能重新锁定目标
    const chars = Array.from(clean);
    let anySuccess = false;
    let lastEnemy = null;

    for (const ch of chars) {
      this.totalChars++;

      // 如果当前没有锁定，或者当前锁定的怪不匹配这个字，在全场寻找能匹配这个字的最佳怪物
      let target = this.lockedEnemy;
      const expected = target ? target.word[target.typed] : null;

      if (!target || expected !== ch) {
        // 在场上存活怪物里找当前待打字匹配 ch 的怪物（优先首字匹配，且距离最近）
        let candidate = null;
        let candDist = Infinity;
        for (const e of this.enemies) {
          if (e.word[e.typed] === ch) {
            const d = (e.x - this.cx) ** 2 + (e.y - this.cy) ** 2;
            if (d < candDist) {
              candDist = d;
              candidate = e;
            }
          }
        }

        if (candidate) {
          this.lockedEnemy = candidate;
          target = candidate;
          sfxLock();
        }
      }

      // 如果找到了可攻击的目标并且字符匹配
      if (target && target.word[target.typed] === ch) {
        anySuccess = true;
        lastEnemy = target;
        const res = this.advanceTyped(target, ch);
        if (res.killed) {
          this.lockedEnemy = null;
        }
      } else {
        // 场上没有任何怪物的当前待打字符匹配这个字 → 判定未命中
        this.onWrongChar();
        break;
      }
    }

    return { ok: anySuccess, enemy: lastEnemy };
  }

  // 兼容单字符调用
  handleKey(ch) {
    return this.handleText(ch);
  }

  advanceTyped(enemy, ch) {
    enemy.typed++;
    this.correctChars++;
    // 发射子弹
    this.fireBullet(enemy);
    sfxShoot();
    // 是否完成
    if (enemy.typed >= enemy.word.length) {
      this.killEnemy(enemy);
      this.lockedEnemy = null;
      return { ok: true, killed: true, enemy };
    }
    return { ok: true, killed: false, enemy };
  }

  onWrongChar() {
    this.combo = 0;
    sfxWrong();
    this.hooks.onFloat({ x: this.cx, y: this.cy + 70, text: '× 错字！', color: '#ff4d6a', size: 22 });
    this.shake(180, 6);
  }

  fireBullet(enemy) {
    const angle = Math.atan2(enemy.y - this.cy, enemy.x - this.cx);
    this.bullets.push({
      x: this.cx + Math.cos(angle) * 28,
      y: this.cy + Math.sin(angle) * 28,
      vx: Math.cos(angle) * 1.2,
      vy: Math.sin(angle) * 1.2,
      target: enemy,
      life: 600,
    });
  }

  killEnemy(enemy) {
    this.combo++;
    if (this.combo > this.maxCombo) this.maxCombo = this.combo;
    if (this.combo >= 3) sfxCombo(this.combo);
    sfxKill();

    // 计分：基础分 + 字母数 + 连击加成
    const base = enemy.isBoss ? 500 : 30;
    const letterBonus = enemy.word.replace(/\s/g, '').length * 5;
    const comboMul = this.combo >= 5 ? 1.5 : (this.combo >= 3 ? 1.2 : 1);
    const gain = Math.round((base + letterBonus) * comboMul);
    this.score += gain;
    this.kills++;
    this.kills_in_wave++;

    this.hooks.onFloat({
      x: enemy.x, y: enemy.y - 20,
      text: `+${gain}${this.combo >= 3 ? ` 连击×${this.combo}` : ''}`,
      color: this.combo >= 5 ? '#ffd84d' : '#65f8f4',
      size: 18,
    });

    // 粒子爆炸
    for (let i = 0; i < (enemy.isBoss ? 60 : 20); i++) {
      const a = Math.random() * Math.PI * 2;
      const v = Math.random() * 0.6 + 0.2;
      this.particles.push({
        x: enemy.x, y: enemy.y,
        vx: Math.cos(a) * v, vy: Math.sin(a) * v,
        life: 600 + Math.random() * 300,
        age: 0,
        color: enemy.isBoss ? '#ffd84d' : '#65f8f4',
        size: 2 + Math.random() * 3,
      });
    }

    // 移除
    this.enemies = this.enemies.filter(e => e !== enemy);

    // 关卡是否结束
    if (this.kills_in_wave >= this.waveKillsTotal && this.toSpawn <= 0) {
      // 进入下一关
      setTimeout(() => {
        if (this.phase === Phase.PLAYING) this.startWave(this.wave + 1);
      }, 600);
    }

    this.hooks.onHud(this.snapshot());
  }

  shake(durationMs, mag) {
    this.shakeUntil = performance.now() + durationMs;
    this.shakeMag = mag;
  }

  hitPlayer(enemy) {
    if (performance.now() < this.invincibleUntil) return;
    const dmg = enemy.isBoss ? 35 : 18;
    this.hp = Math.max(0, this.hp - dmg);
    sfxHurt();
    this.shake(280, 12);
    this.invincibleUntil = performance.now() + 600;
    this.combo = 0;
    this.hooks.onFloat({ x: this.cx, y: this.cy + 60, text: `-${dmg} HP`, color: '#ff4d6a', size: 24 });
    // 推开敌人 / 移除小怪
    if (enemy.isBoss) {
      // BOSS 反弹
      const ang = Math.atan2(enemy.y - this.cy, enemy.x - this.cx);
      enemy.x += Math.cos(ang) * 80;
      enemy.y += Math.sin(ang) * 80;
    } else {
      this.enemies = this.enemies.filter(e => e !== enemy);
      if (this.lockedEnemy === enemy) this.lockedEnemy = null;
      // 不计入击杀
    }
    this.hooks.onHud(this.snapshot());

    if (this.hp <= 0) {
      this.gameOver();
    }
  }

  gameOver() {
    this.phase = Phase.GAME_OVER;
    const acc = this.totalChars > 0 ? Math.round(this.correctChars / this.totalChars * 100) : 0;
    this.hooks.onGameOver({
      score: this.score,
      wave: this.wave,
      maxCombo: this.maxCombo,
      kills: this.kills,
      accuracy: acc,
    });
  }

  pause() {
    if (this.phase === Phase.PLAYING) this.phase = Phase.PAUSED;
  }
  resume() {
    if (this.phase === Phase.PAUSED) this.phase = Phase.PLAYING;
  }
  quit() {
    this.phase = Phase.INTRO;
    this.reset();
  }

  snapshot() {
    return {
      wave: this.wave,
      score: this.score,
      combo: this.combo,
      hp: this.hp,
      maxHp: this.maxHp,
      kills: this.kills,
    };
  }

  // 主循环
  tick(now) {
    const dt = Math.min(now - (this.lastTime || now), 50);
    this.lastTime = now;

    if (this.phase === Phase.PLAYING) {
      this.update(dt);
    }
    this.render(now);

    requestAnimationFrame(this.tick.bind(this));
  }

  update(dt) {
    // 生成
    if (this.toSpawn > 0) {
      this.spawnTimer += dt;
      if (this.spawnTimer >= this.spawnInterval) {
        this.spawnTimer = 0;
        this.spawnEnemy(this.bossActive);
        this.toSpawn--;
      }
    }
    // 敌人移动
    const playerR = 36;
    for (const e of this.enemies) {
      const dx = this.cx - e.x;
      const dy = this.cy - e.y;
      const d = Math.hypot(dx, dy) || 1;
      e.wobble += dt * 0.005;
      const wob = Math.sin(e.wobble) * 0.3;
      e.x += (dx / d) * e.speed * dt + Math.cos(e.wobble) * wob * 0.5;
      e.y += (dy / d) * e.speed * dt + Math.sin(e.wobble) * wob * 0.5;
      // 接触玩家
      const enemyR = e.size * 0.4;
      if (d < playerR + enemyR) {
        this.hitPlayer(e);
      }
    }
    // 子弹
    for (const b of this.bullets) {
      b.x += b.vx * dt;
      b.y += b.vy * dt;
      b.life -= dt;
    }
    this.bullets = this.bullets.filter(b => {
      if (b.life <= 0) return false;
      // 命中目标？接近就消除
      if (!b.target) return false;
      const dx = b.x - b.target.x;
      const dy = b.y - b.target.y;
      if (dx * dx + dy * dy < (b.target.size * 0.4) ** 2) return false;
      return true;
    });
    // 粒子
    for (const p of this.particles) {
      p.age += dt;
      p.x += p.vx * dt;
      p.y += p.vy * dt;
    }
    this.particles = this.particles.filter(p => p.age < p.life);
  }

  render(now) {
    const ctx = this.ctx;
    const w = this.viewW, h = this.viewH;

    // 抖动
    let sx = 0, sy = 0;
    if (now < this.shakeUntil) {
      sx = (Math.random() - 0.5) * this.shakeMag;
      sy = (Math.random() - 0.5) * this.shakeMag;
    }
    ctx.save();
    ctx.translate(sx, sy);

    // 背景：径向渐变 + 网格
    ctx.clearRect(-20, -20, w + 40, h + 40);
    const grd = ctx.createRadialGradient(this.cx, this.cy, 50, this.cx, this.cy, Math.max(w, h) * 0.7);
    grd.addColorStop(0, '#0a1233');
    grd.addColorStop(0.6, '#04060f');
    grd.addColorStop(1, '#000000');
    ctx.fillStyle = grd;
    ctx.fillRect(0, 0, w, h);

    // 网格
    ctx.strokeStyle = 'rgba(101, 248, 244, 0.06)';
    ctx.lineWidth = 1;
    const gs = 60;
    const offX = ((now * 0.02) % gs);
    const offY = ((now * 0.02) % gs);
    ctx.beginPath();
    for (let x = -offX; x < w; x += gs) { ctx.moveTo(x, 0); ctx.lineTo(x, h); }
    for (let y = -offY; y < h; y += gs) { ctx.moveTo(0, y); ctx.lineTo(w, y); }
    ctx.stroke();

    // 玩家光环（根据 HP 颜色变化）
    const hpRatio = this.hp / this.maxHp;
    const ringColor = hpRatio > 0.5 ? 'rgba(101, 248, 244, '
                    : hpRatio > 0.25 ? 'rgba(255, 216, 77, '
                    : 'rgba(255, 77, 106, ';
    const pulse = 0.6 + Math.sin(now * 0.005) * 0.2;
    ctx.beginPath();
    ctx.arc(this.cx, this.cy, 60, 0, Math.PI * 2);
    ctx.strokeStyle = ringColor + (pulse * 0.6) + ')';
    ctx.lineWidth = 2;
    ctx.stroke();
    ctx.beginPath();
    ctx.arc(this.cx, this.cy, 90, 0, Math.PI * 2);
    ctx.strokeStyle = ringColor + (pulse * 0.25) + ')';
    ctx.lineWidth = 1;
    ctx.stroke();

    // 玩家
    if (this.images.hero && this.images.hero.complete && this.images.hero.naturalWidth) {
      const size = 80;
      const inv = now < this.invincibleUntil;
      ctx.save();
      if (inv) ctx.globalAlpha = (Math.sin(now * 0.04) + 1) * 0.5 * 0.7 + 0.3;
      ctx.drawImage(this.images.hero, this.cx - size / 2, this.cy - size / 2, size, size);
      ctx.restore();
    } else {
      // 占位圆
      ctx.fillStyle = '#65f8f4';
      ctx.beginPath();
      ctx.arc(this.cx, this.cy, 24, 0, Math.PI * 2);
      ctx.fill();
    }

    // 敌人
    for (const e of this.enemies) {
      this.drawEnemy(e, now);
    }

    // 锁定指示器（绘制玩家与锁定敌人之间的瞄准线）
    if (this.lockedEnemy) {
      const e = this.lockedEnemy;
      ctx.strokeStyle = 'rgba(247, 1, 247, 0.5)';
      ctx.lineWidth = 1.5;
      ctx.setLineDash([6, 6]);
      ctx.lineDashOffset = -now * 0.05;
      ctx.beginPath();
      ctx.moveTo(this.cx, this.cy);
      ctx.lineTo(e.x, e.y);
      ctx.stroke();
      ctx.setLineDash([]);
    }

    // 子弹
    for (const b of this.bullets) {
      ctx.save();
      ctx.fillStyle = '#65f8f4';
      ctx.shadowColor = '#65f8f4';
      ctx.shadowBlur = 12;
      ctx.beginPath();
      ctx.arc(b.x, b.y, 4, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }

    // 粒子
    for (const p of this.particles) {
      const alpha = 1 - p.age / p.life;
      ctx.save();
      ctx.globalAlpha = Math.max(alpha, 0);
      ctx.fillStyle = p.color;
      ctx.shadowColor = p.color;
      ctx.shadowBlur = 6;
      ctx.beginPath();
      ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }

    ctx.restore();
  }

  drawEnemy(e, now) {
    const ctx = this.ctx;
    const img = this.images[e.type];
    const isLocked = this.lockedEnemy === e;
    // 阴影
    ctx.save();
    ctx.fillStyle = 'rgba(0, 0, 0, 0.4)';
    ctx.beginPath();
    ctx.ellipse(e.x, e.y + e.size * 0.35, e.size * 0.32, e.size * 0.1, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    if (img && img.complete && img.naturalWidth) {
      ctx.drawImage(img, e.x - e.size / 2, e.y - e.size / 2, e.size, e.size);
    } else {
      // 占位
      ctx.fillStyle = e.isBoss ? '#ff4d6a' : '#52d97a';
      ctx.beginPath();
      ctx.arc(e.x, e.y, e.size * 0.4, 0, Math.PI * 2);
      ctx.fill();
    }

    // 文字标签
    const label = e.word;
    const typed = label.substring(0, e.typed);
    const rest = label.substring(e.typed);
    const fontSize = e.isBoss ? 22 : 16;
    ctx.font = `700 ${fontSize}px system-ui, "Microsoft YaHei", "PingFang SC", sans-serif`;
    const totalW = ctx.measureText(label).width;
    const padX = 10, padY = 6;
    const lx = e.x - totalW / 2 - padX;
    const ly = e.y - e.size / 2 - 28 - fontSize;
    const lw = totalW + padX * 2;
    const lh = fontSize + padY * 2;

    // 标签背景
    ctx.save();
    ctx.fillStyle = isLocked ? 'rgba(247, 1, 247, 0.85)' : 'rgba(8, 12, 28, 0.85)';
    ctx.strokeStyle = isLocked ? '#ffd84d' : (e.isBoss ? '#ff4d6a' : '#65f8f4');
    ctx.lineWidth = isLocked ? 2.5 : 1.5;
    if (isLocked) {
      ctx.shadowColor = '#f701f7';
      ctx.shadowBlur = 14;
    }
    this.roundRect(ctx, lx, ly, lw, lh, 6);
    ctx.fill();
    ctx.stroke();
    ctx.restore();

    // 文本：已输入文字高亮，未输入文字保持白色
    ctx.save();
    ctx.font = `700 ${fontSize}px system-ui, "Microsoft YaHei", "PingFang SC", sans-serif`;
    ctx.textBaseline = 'middle';
    const textY = ly + lh / 2;
    let textX = lx + padX;
    if (typed.length > 0) {
      ctx.fillStyle = '#65f8f4';
      ctx.shadowColor = '#65f8f4';
      ctx.shadowBlur = 8;
      ctx.fillText(typed, textX, textY);
      textX += ctx.measureText(typed).width;
    }
    ctx.fillStyle = isLocked ? '#fff' : '#cfd8e6';
    ctx.shadowBlur = 0;
    ctx.fillText(rest, textX, textY);
    ctx.restore();

    // 中文释义（小字，标签下方）
    if (e.meaning) {
      ctx.save();
      ctx.font = `500 ${e.isBoss ? 14 : 12}px system-ui, "Microsoft YaHei", sans-serif`;
      ctx.fillStyle = 'rgba(176, 196, 255, 0.85)';
      ctx.textAlign = 'center';
      ctx.fillText(e.meaning, e.x, ly + lh + 14);
      ctx.restore();
    }

    // BOSS HP 条（按已输入字母比例）
    if (e.isBoss) {
      const hpW = 240, hpH = 8;
      const hpx = e.x - hpW / 2;
      const hpy = ly - 18;
      ctx.save();
      ctx.fillStyle = 'rgba(255,255,255,0.1)';
      this.roundRect(ctx, hpx, hpy, hpW, hpH, 4);
      ctx.fill();
      const ratio = Math.min(e.typed / Math.max(e.word.length, 1), 1);
      ctx.fillStyle = '#ff4d6a';
      this.roundRect(ctx, hpx, hpy, hpW * ratio, hpH, 4);
      ctx.fill();
      ctx.strokeStyle = 'rgba(255, 77, 106, 0.6)';
      ctx.lineWidth = 1;
      this.roundRect(ctx, hpx, hpy, hpW, hpH, 4);
      ctx.stroke();
      ctx.restore();
    }
  }

  roundRect(ctx, x, y, w, h, r) {
    if (w < 2 * r) r = w / 2;
    if (h < 2 * r) r = h / 2;
    ctx.beginPath();
    ctx.moveTo(x + r, y);
    ctx.arcTo(x + w, y, x + w, y + h, r);
    ctx.arcTo(x + w, y + h, x, y + h, r);
    ctx.arcTo(x, y + h, x, y, r);
    ctx.arcTo(x, y, x + w, y, r);
    ctx.closePath();
  }
}

export { Phase };
