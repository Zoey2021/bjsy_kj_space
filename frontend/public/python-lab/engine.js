/**
 * 课堂用的一小套 Python：print / input / 变量 / if / while / for range / 简单函数 / 海龟。
 * 每调用一次 step() 执行一行，并记下这一行执行后的变量。
 */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory()
  else root.PythonLabEngine = factory()
})(typeof self !== 'undefined' ? self : this, function () {
  function PythonError(message, line) {
    this.message = message
    this.line = line || 0
  }
  PythonError.prototype = Object.create(Error.prototype)

  function stripComment(line) {
    let out = ''
    let quote = ''
    for (let i = 0; i < line.length; i++) {
      const ch = line[i]
      if (quote) {
        out += ch
        if (ch === '\\') { out += line[++i] || ''; continue }
        if (ch === quote) quote = ''
        continue
      }
      if (ch === '"' || ch === "'") { quote = ch; out += ch; continue }
      if (ch === '#') break
      out += ch
    }
    return out.replace(/\s+$/, '')
  }

  function indentOf(raw) {
    let n = 0
    for (let i = 0; i < raw.length; i++) {
      if (raw[i] === ' ') n++
      else if (raw[i] === '\t') n += 4
      else break
    }
    return n
  }

  function parseProgram(source) {
    const physical = String(source || '').replace(/\r\n/g, '\n').split('\n')
    const rows = []
    physical.forEach((raw, idx) => {
      const text = stripComment(raw).trim()
      if (!text) return
      rows.push({ line: idx + 1, indent: indentOf(raw), text })
    })
    let i = 0
    function parseBlock(parentIndent) {
      if (i >= rows.length || rows[i].indent <= parentIndent) return []
      const blockIndent = rows[i].indent
      const stmts = []
      while (i < rows.length) {
        if (rows[i].indent < blockIndent) break
        if (rows[i].indent > blockIndent) {
          throw new PythonError('这一行缩进不对', rows[i].line)
        }
        const row = rows[i++]
        const head = parseHead(row)
        if (head.kind === 'if' || head.kind === 'while' || head.kind === 'for' || head.kind === 'def') {
          head.body = parseBlock(blockIndent)
          if (head.kind === 'if') {
            head.branches = [{ cond: head.cond, body: head.body, line: head.line }]
            delete head.cond
            delete head.body
            while (i < rows.length && rows[i].indent === row.indent) {
              const t = rows[i].text
              if (t.startsWith('elif ') && t.endsWith(':')) {
                const er = rows[i++]
                head.branches.push({
                  cond: parseExprText(t.slice(5, -1).trim(), er.line),
                  body: parseBlock(er.indent + 1),
                  line: er.line
                })
              } else if (t === 'else:') {
                const er = rows[i++]
                head.branches.push({ cond: null, body: parseBlock(er.indent + 1), line: er.line })
              } else break
            }
          }
        }
        stmts.push(head)
      }
      return stmts
    }
    const body = parseBlock(-1)
    if (i < rows.length) throw new PythonError('这一行缩进不对', rows[i].line)
    return body
  }

  function parseHead(row) {
    const text = row.text
    const line = row.line
    if (!text.endsWith(':') && /^(if|elif|else|while|for|def)\b/.test(text)) {
      throw new PythonError('这一行末尾要有冒号 :', line)
    }
    if (text.startsWith('if ') && text.endsWith(':')) {
      return { kind: 'if', line, cond: parseExprText(text.slice(3, -1).trim(), line) }
    }
    if (text.startsWith('while ') && text.endsWith(':')) {
      return { kind: 'while', line, cond: parseExprText(text.slice(6, -1).trim(), line) }
    }
    if (text.startsWith('for ') && text.endsWith(':')) {
      const m = text.slice(4, -1).trim().match(/^([A-Za-z_\u4e00-\u9fa5][\w\u4e00-\u9fa5]*)\s+in\s+(.+)$/)
      if (!m) throw new PythonError('for 目前只支持 for 变量 in range(...)', line)
      return { kind: 'for', line, name: m[1], iter: parseExprText(m[2].trim(), line) }
    }
    if (text.startsWith('def ') && text.endsWith(':')) {
      const m = text.slice(4, -1).trim().match(/^([A-Za-z_\u4e00-\u9fa5][\w\u4e00-\u9fa5]*)\s*\((.*)\)\s*$/)
      if (!m) throw new PythonError('函数要写成 def 名字(参数):', line)
      const params = m[2].trim() ? m[2].split(',').map(s => s.trim()).filter(Boolean) : []
      return { kind: 'def', line, name: m[1], params }
    }
    if (text === 'pass') return { kind: 'pass', line }
    if (text === 'break') return { kind: 'break', line }
    if (text === 'continue') return { kind: 'continue', line }
    if (text.startsWith('return')) {
      const rest = text.slice(6).trim()
      return { kind: 'return', line, expr: rest ? parseExprText(rest, line) : null }
    }
    if (text.startsWith('from ') || text.startsWith('import ')) return { kind: 'import', line }
    const eq = findAssign(text)
    if (eq >= 0) {
      return { kind: 'assign', line, name: text.slice(0, eq).trim(), expr: parseExprText(text.slice(eq + 1).trim(), line) }
    }
    return { kind: 'expr', line, expr: parseExprText(text, line) }
  }

  function findAssign(text) {
    let quote = ''
    let depth = 0
    for (let i = 0; i < text.length; i++) {
      const ch = text[i]
      if (quote) {
        if (ch === '\\') { i++; continue }
        if (ch === quote) quote = ''
        continue
      }
      if (ch === '"' || ch === "'") { quote = ch; continue }
      if (ch === '(' || ch === '[') depth++
      else if (ch === ')' || ch === ']') depth--
      else if (ch === '=' && depth === 0 && text[i + 1] !== '=' && text[i - 1] !== '!' && text[i - 1] !== '<' && text[i - 1] !== '>') {
        return i
      }
    }
    return -1
  }

  function parseExprText(text, line) {
    const p = new Parser(text, line)
    const expr = p.parseOr()
    if (p.i < p.s.length) throw new PythonError('这行表达式没看懂：' + text, line)
    return expr
  }

  function Parser(text, line) {
    this.s = text
    this.i = 0
    this.line = line
  }
  Parser.prototype.peek = function () { return this.s[this.i] }
  Parser.prototype.skip = function () { while (this.peek() === ' ') this.i++ }
  Parser.prototype.starts = function (w) {
    this.skip()
    if (this.s.slice(this.i, this.i + w.length) !== w) return false
    const after = this.s[this.i + w.length]
    if (after && /[\w\u4e00-\u9fa5]/.test(after)) return false
    return true
  }
  Parser.prototype.eat = function (w) { this.i += w.length }
  Parser.prototype.parseOr = function () {
    let left = this.parseAnd()
    while (this.starts('or')) { this.eat('or'); const right = this.parseAnd(); left = { type: 'or', left, right } }
    return left
  }
  Parser.prototype.parseAnd = function () {
    let left = this.parseNot()
    while (this.starts('and')) { this.eat('and'); const right = this.parseNot(); left = { type: 'and', left, right } }
    return left
  }
  Parser.prototype.parseNot = function () {
    if (this.starts('not')) { this.eat('not'); return { type: 'not', expr: this.parseNot() } }
    return this.parseCmp()
  }
  Parser.prototype.parseCmp = function () {
    let left = this.parseAdd()
    const ops = ['==', '!=', '<=', '>=', '<', '>']
    this.skip()
    for (let k = 0; k < ops.length; k++) {
      if (this.s.slice(this.i, this.i + ops[k].length) === ops[k]) {
        this.i += ops[k].length
        return { type: 'cmp', op: ops[k], left, right: this.parseAdd() }
      }
    }
    return left
  }
  Parser.prototype.parseAdd = function () {
    let left = this.parseMul()
    for (;;) {
      this.skip()
      if (this.peek() === '+' || this.peek() === '-') {
        const op = this.peek(); this.i++
        left = { type: 'bin', op, left, right: this.parseMul() }
      } else break
    }
    return left
  }
  Parser.prototype.parseMul = function () {
    let left = this.parseUnary()
    for (;;) {
      this.skip()
      if (this.s.startsWith('//', this.i)) { this.i += 2; left = { type: 'bin', op: '//', left, right: this.parseUnary() } }
      else if (this.peek() === '*' || this.peek() === '/' || this.peek() === '%') {
        const op = this.peek(); this.i++
        left = { type: 'bin', op, left, right: this.parseUnary() }
      } else break
    }
    return left
  }
  Parser.prototype.parseUnary = function () {
    this.skip()
    if (this.peek() === '-') { this.i++; return { type: 'neg', expr: this.parseUnary() } }
    if (this.peek() === '+') { this.i++; return this.parseUnary() }
    return this.parsePrimary()
  }
  Parser.prototype.parsePrimary = function () {
    this.skip()
    const ch = this.peek()
    if (ch === '"' || ch === "'") return { type: 'str', value: this.readString() }
    if (ch >= '0' && ch <= '9') return { type: 'num', value: this.readNumber() }
    if (ch === '(') {
      this.i++
      const inner = this.parseOr()
      this.skip()
      if (this.peek() !== ')') throw new PythonError('少了右括号', this.line)
      this.i++
      return inner
    }
    if (!ch || !/[\w\u4e00-\u9fa5]/.test(ch)) throw new PythonError('这里少了内容', this.line)
    const name = this.readName()
    this.skip()
    if (this.peek() === '(') {
      this.i++
      const args = []
      this.skip()
      if (this.peek() !== ')') {
        for (;;) {
          args.push(this.parseOr())
          this.skip()
          if (this.peek() === ',') { this.i++; continue }
          break
        }
      }
      this.skip()
      if (this.peek() !== ')') throw new PythonError('函数少了右括号', this.line)
      this.i++
      return { type: 'call', name, args }
    }
    return { type: 'name', name }
  }
  Parser.prototype.readString = function () {
    const q = this.peek(); this.i++
    let out = ''
    while (this.i < this.s.length && this.peek() !== q) {
      if (this.peek() === '\\') {
        this.i++
        const n = this.peek()
        out += n === 'n' ? '\n' : (n || '')
        this.i++
        continue
      }
      out += this.peek(); this.i++
    }
    if (this.peek() !== q) throw new PythonError('字符串没有结束', this.line)
    this.i++
    return out
  }
  Parser.prototype.readNumber = function () {
    let s = ''
    while (/[0-9.]/.test(this.peek() || '')) { s += this.peek(); this.i++ }
    const n = Number(s)
    if (Number.isNaN(n)) throw new PythonError('数字没看懂', this.line)
    return n
  }
  Parser.prototype.readName = function () {
    let s = ''
    while (/[\w\u4e00-\u9fa5]/.test(this.peek() || '')) { s += this.peek(); this.i++ }
    return s
  }

  function truthy(v) {
    if (v === false || v === null || v === undefined) return false
    if (typeof v === 'number') return v !== 0
    if (typeof v === 'string') return v.length > 0
    return true
  }
  function num(v, line) {
    if (typeof v === 'boolean') return v ? 1 : 0
    if (typeof v === 'number') return v
    const n = Number(v)
    if (v === '' || Number.isNaN(n)) throw new PythonError('这里需要数字', line)
    return n
  }
  function show(v) {
    if (v === true) return 'True'
    if (v === false) return 'False'
    if (typeof v === 'number') return String(v)
    if (typeof v === 'string') return v
    if (v && v.__fn) return '<函数 ' + v.name + '>'
    return String(v)
  }

  function createSession(source) {
    let body
    try { body = parseProgram(source) } catch (e) {
      return {
        failed: true,
        error: e.message || String(e),
        line: e.line || 0,
        step() { return this.status() },
        run() { return this.status() },
        provideInput() { return this.status() },
        status() { return { done: true, error: this.error, line: this.line, vars: {}, output: '', turtle: [] } }
      }
    }
    const globalEnv = Object.create(null)
    const frames = [{ kind: 'block', stmts: body, pc: 0, env: globalEnv, phase: 'run' }]
    let output = ''
    let line = 0
    let error = ''
    let done = false
    let steps = 0
    let inputWait = null
    const turtle = { x: 0, y: 0, heading: 0, down: true, color: '#0f172a', size: 2, ops: [] }

    function turtleLine(x2, y2) {
      turtle.ops.push({ type: 'line', x1: turtle.x, y1: turtle.y, x2, y2, color: turtle.color, size: turtle.size, down: turtle.down })
      turtle.x = x2
      turtle.y = y2
    }
    function move(dist) {
      const rad = turtle.heading * Math.PI / 180
      turtleLine(turtle.x + Math.cos(rad) * dist, turtle.y + Math.sin(rad) * dist)
    }

    function lookup(name, env, lineNo) {
      if (Object.prototype.hasOwnProperty.call(env, name)) return env[name]
      if (env !== globalEnv && Object.prototype.hasOwnProperty.call(globalEnv, name)) return globalEnv[name]
      throw new PythonError('还没有这个名字：' + name, lineNo)
    }
    function evalExpr(expr, env) {
      if (!expr) return null
      switch (expr.type) {
        case 'num': return expr.value
        case 'str': return expr.value
        case 'name':
          if (expr.name === 'True') return true
          if (expr.name === 'False') return false
          return lookup(expr.name, env, 0)
        case 'neg': return -num(evalExpr(expr.expr, env), 0)
        case 'not': return !truthy(evalExpr(expr.expr, env))
        case 'or': { const left = evalExpr(expr.left, env); return truthy(left) ? left : evalExpr(expr.right, env) }
        case 'and': { const left = evalExpr(expr.left, env); return !truthy(left) ? left : evalExpr(expr.right, env) }
        case 'cmp': {
          const a = evalExpr(expr.left, env)
          const b = evalExpr(expr.right, env)
          if (expr.op === '==') return a === b
          if (expr.op === '!=') return a !== b
          const na = num(a, 0); const nb = num(b, 0)
          if (expr.op === '<') return na < nb
          if (expr.op === '>') return na > nb
          if (expr.op === '<=') return na <= nb
          if (expr.op === '>=') return na >= nb
          break
        }
        case 'bin': {
          const a = evalExpr(expr.left, env)
          const b = evalExpr(expr.right, env)
          if (expr.op === '+' && (typeof a === 'string' || typeof b === 'string')) return String(a) + String(b)
          const na = num(a, 0); const nb = num(b, 0)
          if (expr.op === '+') return na + nb
          if (expr.op === '-') return na - nb
          if (expr.op === '*') return na * nb
          if (expr.op === '/') return na / nb
          if (expr.op === '//') return Math.floor(na / nb)
          if (expr.op === '%') return na % nb
          break
        }
        case 'call': return callFunction(expr, env)
        default: break
      }
      throw new PythonError('这句还不会算', 0)
    }

    function callFunction(expr, env) {
      const name = expr.name
      const args = expr.args.map(a => evalExpr(a, env))
      if (name === 'print') {
        output += args.map(show).join(' ') + '\n'
        return null
      }
      if (name === 'input') {
        inputWait = { prompt: args.length ? show(args[0]) : '', env, target: null }
        return { __input: true }
      }
      if (name === 'int') return parseInt(args[0], 10)
      if (name === 'float') return parseFloat(args[0])
      if (name === 'str') return show(args[0])
      if (name === 'range') return { __range: args }
      if (name === 'forward' || name === 'fd') { move(num(args[0] || 0, 0)); return null }
      if (name === 'backward' || name === 'bk') { move(-num(args[0] || 0, 0)); return null }
      if (name === 'left' || name === 'lt') { turtle.heading += num(args[0] || 0, 0); return null }
      if (name === 'right' || name === 'rt') { turtle.heading -= num(args[0] || 0, 0); return null }
      if (name === 'goto' || name === 'setpos') { turtleLine(num(args[0] || 0, 0), num(args[1] || 0, 0)); return null }
      if (name === 'penup' || name === 'pu') { turtle.down = false; return null }
      if (name === 'pendown' || name === 'pd') { turtle.down = true; return null }
      if (name === 'pencolor' || name === 'color') { turtle.color = show(args[0] || '#0f172a'); return null }
      if (name === 'pensize') { turtle.size = num(args[0] || 2, 0); return null }
      if (name === 'home') { turtleLine(0, 0); turtle.heading = 0; return null }
      if (name === 'clear') { turtle.ops.push({ type: 'clear' }); return null }
      if (name === 'circle') {
        const r = num(args[0] || 0, 0)
        const steps = 36
        for (let k = 0; k < steps; k++) { move(2 * Math.PI * r / steps); turtle.heading += 360 / steps }
        return null
      }
      const fn = lookup(name, env, 0)
      if (!fn || !fn.__fn) throw new PythonError('还不会用这个函数：' + name, 0)
      if (args.length !== fn.params.length) throw new PythonError(name + ' 的参数个数不对', 0)
      const local = Object.create(null)
      fn.params.forEach((p, idx) => { local[p] = args[idx] })
      const result = runBody(fn.body, local)
      return result && Object.prototype.hasOwnProperty.call(result, 'ret') ? result.ret : null
    }

    function runBody(stmts, env) {
      for (let i = 0; i < stmts.length; i++) {
        const st = stmts[i]
        if (st.kind === 'assign') env[st.name] = evalExpr(st.expr, env)
        else if (st.kind === 'expr') evalExpr(st.expr, env)
        else if (st.kind === 'return') return { ret: st.expr ? evalExpr(st.expr, env) : null }
        else if (st.kind === 'def') env[st.name] = { __fn: true, name: st.name, params: st.params, body: st.body }
        else if (st.kind === 'if') {
          for (let b = 0; b < st.branches.length; b++) {
            const br = st.branches[b]
            if (br.cond == null || truthy(evalExpr(br.cond, env))) {
              const r = runBody(br.body, env)
              if (r && Object.prototype.hasOwnProperty.call(r, 'ret')) return r
              break
            }
          }
        } else if (st.kind === 'while') {
          let guard = 0
          while (truthy(evalExpr(st.cond, env))) {
            if (++guard > 5000) throw new PythonError('步数太多了，可能是死循环', st.line)
            const r = runBody(st.body, env)
            if (r && Object.prototype.hasOwnProperty.call(r, 'ret')) return r
            if (r && r.brk) break
          }
        } else if (st.kind === 'for') {
          const range = evalExpr(st.iter, env)
          if (!range || !range.__range) throw new PythonError('for 右边目前只支持 range', st.line)
          const a = range.__range
          let start = 0; let end = 0; let stepN = 1
          if (a.length === 1) end = num(a[0], st.line)
          else if (a.length === 2) { start = num(a[0], st.line); end = num(a[1], st.line) }
          else { start = num(a[0], st.line); end = num(a[1], st.line); stepN = num(a[2], st.line) || 1 }
          for (let cur = start; stepN > 0 ? cur < end : cur > end; cur += stepN) {
            env[st.name] = cur
            const r = runBody(st.body, env)
            if (r && Object.prototype.hasOwnProperty.call(r, 'ret')) return r
            if (r && r.brk) break
          }
        } else if (st.kind === 'break') return { brk: true }
        else if (st.kind === 'pass' || st.kind === 'import' || st.kind === 'continue') continue
      }
      return null
    }

    function varsSnapshot() {
      const out = {}
      Object.keys(globalEnv).forEach(k => {
        if (globalEnv[k] && globalEnv[k].__fn) return
        out[k] = show(globalEnv[k])
      })
      const top = frames[frames.length - 1]
      if (top && top.env !== globalEnv) {
        Object.keys(top.env).forEach(k => { out[k] = show(top.env[k]) })
      }
      return out
    }

    function status() {
      return {
        done, error, line, vars: varsSnapshot(), output,
        turtle: turtle.ops.slice(),
        needInput: inputWait ? inputWait.prompt : null
      }
    }

    function fail(e) {
      error = e.message || String(e)
      line = e.line || line
      done = true
    }

    function step() {
      if (done) return status()
      if (inputWait) return status()
      if (++steps > 8000) { fail(new PythonError('步数太多了，可能是死循环', line)); return status() }
      try {
        return runOne()
      } catch (e) {
        fail(e)
        return status()
      }
    }

    function runOne() {
      while (frames.length) {
        const fr = frames[frames.length - 1]
        if (fr.pc >= fr.stmts.length) {
          if (fr.kind === 'func') {
            frames.pop()
            const caller = frames[frames.length - 1]
            if (caller) caller.pc++
            return pause(line)
          }
          frames.pop()
          const parent = frames[frames.length - 1]
          if (parent && (parent.pending === 'while' || parent.pending === 'for')) parent.phase = 'check'
          continue
        }
        const st = fr.stmts[fr.pc]
        line = st.line
        if (st.kind === 'while') {
          if (fr.phase !== 'body') {
            if (!truthy(evalExpr(st.cond, fr.env))) { fr.pc++; fr.phase = 'run'; return pause(line) }
            fr.phase = 'body'
            fr.pending = 'while'
            frames.push({ kind: 'block', stmts: st.body, pc: 0, env: fr.env, phase: 'run', loop: fr })
            return pause(line)
          }
          fr.phase = 'check'
          continue
        }
        if (st.kind === 'for') {
          if (!fr.iterState) {
            const range = evalExpr(st.iter, fr.env)
            if (!range || !range.__range) throw new PythonError('for 右边目前只支持 range', st.line)
            const a = range.__range
            let start = 0; let end = 0; let stepN = 1
            if (a.length === 1) end = num(a[0], st.line)
            else if (a.length === 2) { start = num(a[0], st.line); end = num(a[1], st.line) }
            else { start = num(a[0], st.line); end = num(a[1], st.line); stepN = num(a[2], st.line) || 1 }
            fr.iterState = { name: st.name, cur: start, end, step: stepN, body: st.body }
          }
          const it = fr.iterState
          const more = it.step > 0 ? it.cur < it.end : it.cur > it.end
          if (!more) { fr.pc++; fr.iterState = null; fr.phase = 'run'; return pause(line) }
          fr.env[it.name] = it.cur
          it.cur += it.step
          fr.phase = 'body'
          fr.pending = 'for'
          frames.push({ kind: 'block', stmts: it.body, pc: 0, env: fr.env, phase: 'run', loop: fr })
          return pause(line)
        }
        if (st.kind === 'if') {
          let chosen = null
          let hitLine = st.line
          for (let b = 0; b < st.branches.length; b++) {
            const br = st.branches[b]
            hitLine = br.line
            if (br.cond == null || truthy(evalExpr(br.cond, fr.env))) { chosen = br; break }
          }
          fr.pc++
          if (chosen) frames.push({ kind: 'block', stmts: chosen.body, pc: 0, env: fr.env, phase: 'run' })
          return pause(hitLine)
        }
        if (st.kind === 'def') {
          fr.env[st.name] = { __fn: true, name: st.name, params: st.params, body: st.body }
          fr.pc++
          return pause(line)
        }
        if (st.kind === 'assign') {
          const asked = inputShape(st.expr, fr.env)
          if (asked) {
            inputWait = { prompt: asked.prompt, name: st.name, env: fr.env, coerce: asked.coerce }
            fr.pc++
            return pause(line)
          }
          const value = evalExpr(st.expr, fr.env)
          if (value && value.__input) {
            inputWait = { prompt: inputWait.prompt, name: st.name, env: fr.env, coerce: null }
            fr.pc++
            return pause(line)
          }
          if (value && value.__call) return pause(line)
          fr.env[st.name] = value
          fr.pc++
          return pause(line)
        }
        if (st.kind === 'expr') {
          const value = evalExpr(st.expr, fr.env)
          if (value && value.__input) { fr.pc++; return pause(line) }
          if (value && value.__call) return pause(line)
          fr.pc++
          return pause(line)
        }
        if (st.kind === 'return') {
          const value = st.expr ? evalExpr(st.expr, fr.env) : null
          while (frames.length && frames[frames.length - 1].kind !== 'func') frames.pop()
          const func = frames.pop()
          if (func && func.callerEnv) {
            const caller = frames[frames.length - 1]
            const cur = caller.stmts[caller.pc]
            if (cur && cur.kind === 'assign') caller.env[cur.name] = value
            if (caller) caller.pc++
          }
          return pause(line)
        }
        if (st.kind === 'break' || st.kind === 'continue') {
          while (frames.length && !frames[frames.length - 1].loop) frames.pop()
          const body = frames.pop()
          const loop = body && body.loop
          if (!loop) throw new PythonError(st.kind + ' 要写在循环里面', st.line)
          if (st.kind === 'break') { loop.pc++; loop.iterState = null; loop.phase = 'run'; loop.pending = null }
          else loop.phase = 'check'
          return pause(line)
        }
        fr.pc++
        return pause(line)
      }
      done = true
      return status()
    }

    function pause(n) {
      line = n
      return status()
    }

    function inputShape(expr, env) {
      if (!expr || expr.type !== 'call') return null
      if (expr.name === 'input') {
        const promptExpr = expr.args[0]
        return { prompt: promptExpr ? show(evalExpr(promptExpr, env)) : '', coerce: null }
      }
      const inner = expr.args[0]
      if ((expr.name === 'int' || expr.name === 'float') && inner && inner.type === 'call' && inner.name === 'input') {
        const promptExpr = inner.args[0]
        return { prompt: promptExpr ? show(evalExpr(promptExpr, env)) : '', coerce: expr.name }
      }
      return null
    }

    function provideInput(text) {
      if (!inputWait) return status()
      const env = inputWait.env
      const name = inputWait.name
      const coerce = inputWait.coerce
      inputWait = null
      let value = String(text)
      if (coerce === 'int') value = parseInt(value, 10)
      if (coerce === 'float') value = parseFloat(value)
      if (name) env[name] = value
      output += String(text) + '\n'
      return status()
    }

    function run(limit) {
      const n = limit || 8000
      for (let k = 0; k < n; k++) {
        const s = step()
        if (s.done || s.needInput) return s
      }
      return status()
    }

    return { step, run, provideInput, status, failed: false }
  }

  return { createSession, parseProgram }
})
