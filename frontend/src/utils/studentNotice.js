/** 学生胡乱填写时，弹出「请耐心一点，认真思考」，播完或点空白处后消失。 */

const STYLE_ID = 'think-carefully-style'
const MASK_ID = 'think-carefully-mask'
const AUTO_MS = 3600
const BUBBLES = ['#c7d2fe', '#fde68a', '#bfdbfe', '#fbcfe8', '#a7f3d0']

function ensureStyle() {
  if (document.getElementById(STYLE_ID)) return
  const style = document.createElement('style')
  style.id = STYLE_ID
  style.textContent = `
.think-mask{position:fixed;inset:0;z-index:5200;display:flex;align-items:center;justify-content:center;padding:20px;background:rgba(15,23,42,.45);backdrop-filter:blur(6px);-webkit-backdrop-filter:blur(6px)}
.think-card{position:relative;z-index:1;width:min(420px,100%);padding:40px 28px;border-radius:28px;background:rgba(255,255,255,.96);border:1px solid rgba(255,255,255,.9);box-shadow:0 28px 80px rgba(15,23,42,.28);text-align:center}
.think-mascot{width:96px;height:96px;margin:0 auto 20px;display:grid;place-items:center;border-radius:50%;background:linear-gradient(135deg,#fef3c7,#fde68a)}
.think-mascot svg{width:64px;height:64px;overflow:visible}
.think-mask .m-face{fill:#fff7ed;stroke:#f59e0b;stroke-width:2.5}
.think-mask .m-eye{fill:#92400e}
.think-mask .m-mouth{fill:none;stroke:#92400e;stroke-width:2.5;stroke-linecap:round}
.think-mask .m-arm{fill:none;stroke:#f59e0b;stroke-width:2.5;stroke-linecap:round;animation:think-arm 1.4s ease-in-out infinite}
.think-mask .m-arm.late{animation-delay:.2s}
.think-mask .m-shake{transform-origin:32px 20px;animation:think-shake 1.6s ease-in-out infinite}
.think-mask .m-dot{fill:#fbbf24}
.think-title{margin:0;font-size:24px;font-weight:800;line-height:1.4;color:#92400e}
.think-sub{margin:8px 0 0;font-size:15px;line-height:1.6;color:#6e6e73}
.think-bubbles{position:absolute;inset:0;overflow:hidden;pointer-events:none}
.think-bubble{position:absolute;bottom:-40px;border-radius:50%;animation:think-rise ease-in both}
@keyframes think-arm{0%,100%{transform:translateY(0)}50%{transform:translateY(-3px)}}
@keyframes think-shake{0%,100%{transform:rotate(0)}20%{transform:rotate(-6deg)}40%{transform:rotate(5deg)}60%{transform:rotate(-3deg)}80%{transform:rotate(2deg)}}
@keyframes think-rise{0%{transform:translateY(0) scale(.7);opacity:0}20%{opacity:.85}100%{transform:translateY(-115vh) scale(1.1);opacity:0}}
`
  document.head.appendChild(style)
}

function spawnBubbles(layer) {
  layer.innerHTML = ''
  for (let i = 0; i < 18; i++) {
    const b = document.createElement('span')
    b.className = 'think-bubble'
    const size = 8 + Math.random() * 18
    b.style.cssText = [
      'left:' + (5 + Math.random() * 90) + '%',
      'width:' + size + 'px',
      'height:' + size + 'px',
      'background:' + BUBBLES[i % BUBBLES.length],
      'animation-delay:' + (Math.random() * 900) + 'ms',
      'animation-duration:' + (3200 + Math.random() * 1800) + 'ms'
    ].join(';')
    layer.appendChild(b)
  }
}

export function showThinkCarefully() {
  if (typeof document === 'undefined') return Promise.resolve()
  ensureStyle()
  const old = document.getElementById(MASK_ID)
  if (old) old.remove()

  const mask = document.createElement('div')
  mask.id = MASK_ID
  mask.className = 'think-mask'
  mask.setAttribute('role', 'dialog')
  mask.setAttribute('aria-modal', 'true')
  mask.setAttribute('aria-label', '请耐心一点，认真思考')
  mask.innerHTML = `
    <div class="think-bubbles"></div>
    <div class="think-card">
      <div class="think-mascot" aria-hidden="true">
        <svg viewBox="0 0 64 64">
          <circle class="m-face" cx="32" cy="34" r="20"></circle>
          <circle class="m-eye" cx="26" cy="31" r="2.4"></circle>
          <circle class="m-eye" cx="38" cy="31" r="2.4"></circle>
          <path class="m-mouth" d="M27 41c2 2 8 2 10 0"></path>
          <path class="m-arm" d="M14 30l-3-3"></path>
          <path class="m-arm late" d="M50 30l3-3"></path>
          <g class="m-shake">
            <circle class="m-dot" cx="14" cy="22" r="3"></circle>
            <circle class="m-dot" cx="50" cy="22" r="3"></circle>
          </g>
        </svg>
      </div>
      <h2 class="think-title">请耐心一点，认真思考</h2>
      <p class="think-sub">再仔细看看题目，慢慢来</p>
    </div>`
  spawnBubbles(mask.querySelector('.think-bubbles'))

  return new Promise((resolve) => {
    let settled = false
    const finish = () => {
      if (settled) return
      settled = true
      mask.remove()
      resolve()
    }
    mask.addEventListener('click', (event) => {
      if (event.target === mask) finish()
    })
    document.body.appendChild(mask)
    setTimeout(finish, AUTO_MS)
  })
}
