<template>
  <div class="sheet">
    <div class="sheet-head">
      <h3>本课分档</h3>
      <div class="tier-pills">
        <span class="tier-a">A {{ counts.A }}</span>
        <span class="tier-b">B {{ counts.B }}</span>
        <span class="tier-c">C {{ counts.C }}</span>
      </div>
    </div>
    <div class="legend">
      <span><i class="status-dot login" />已登录</span>
      <span><i class="status-dot help" />需要帮助</span>
    </div>

    <div class="top-row">
      <span>靠窗</span>
      <span class="mid">组别</span>
      <span>靠门</span>
    </div>
    <div class="group-row">
      <div class="group-label" style="grid-column: 1">F组</div>
      <div class="group-label" style="grid-column: 2">E组</div>
      <div class="group-label" style="grid-column: 4">D组</div>
      <div class="group-label" style="grid-column: 5">C组</div>
      <div class="group-label" style="grid-column: 7">B组</div>
      <div class="group-label" style="grid-column: 8">A组</div>
    </div>

    <div class="seat-grid">
      <div
        v-for="cell in cells"
        :key="cell.row + '-' + cell.col"
        class="seat"
        :class="{ empty: !cell.student }"
        :style="{ gridColumn: cell.gridColumn, gridRow: cell.row + 1 }"
      >
        <template v-if="cell.student">
          <span class="no">
            <span v-if="cell.student.studentNo">{{ cell.student.studentNo }}</span>
            <b :class="'tier-' + tierOf(cell.student)">{{ tierOf(cell.student) }}</b>
          </span>
          <span class="name">{{ cell.student.realName }}</span>
          <i v-if="cell.student.loggedIn" class="status-dot login" title="已登录" />
          <i v-if="cell.student.helpNeeded" class="status-dot help" title="需要帮助" />
        </template>
      </div>
    </div>

    <p v-if="unseated.length" class="hint">还有 {{ unseated.length }} 人的学号不在 1～46，没有排进座位。</p>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { CLASS_SEAT_MAPS, SEAT_COLS, SEAT_GRID_COLUMNS, SEAT_ROWS, seatByStudentNo } from '../../constants/classSeatMaps'

const props = defineProps({
  className: { type: String, default: '' },
  students: { type: Array, default: () => [] }
})

const tierOf = (student) => (student?.tier === 'A' || student?.tier === 'C' ? student.tier : 'B')

const counts = computed(() => {
  const tally = { A: 0, B: 0, C: 0 }
  for (const student of props.students || []) {
    tally[tierOf(student)] += 1
  }
  return tally
})

const layout = computed(() => {
  const cells = []
  for (let row = 0; row < SEAT_ROWS; row += 1) {
    for (let col = 0; col < SEAT_COLS; col += 1) {
      cells.push({
        row,
        col,
        gridColumn: SEAT_GRID_COLUMNS[col],
        student: null
      })
    }
  }
  const byNo = new Map()
  for (const student of props.students || []) {
    const no = String(student.studentNo || '').trim()
    if (no) byNo.set(no, student)
  }
  const used = new Set()
  const custom = CLASS_SEAT_MAPS[props.className]
  const hasCustom = Array.isArray(custom) && custom.length > 0
  if (hasCustom) {
    for (const item of custom) {
      const student = byNo.get(String(item.studentNo))
      const index = Number(item.row) * SEAT_COLS + Number(item.col)
      if (student && cells[index]) {
        cells[index].student = student
        used.add(student.studentId)
      }
    }
  } else {
    for (const student of props.students || []) {
      const seat = seatByStudentNo(student.studentNo)
      if (!seat) continue
      const index = seat.row * SEAT_COLS + seat.col
      if (!cells[index] || cells[index].student) continue
      cells[index].student = student
      used.add(student.studentId)
    }
  }
  const unseated = (props.students || []).filter((student) => !used.has(student.studentId))
  return { cells, unseated, customMap: hasCustom }
})

const cells = computed(() => layout.value.cells)
const unseated = computed(() => layout.value.unseated)
</script>

<style scoped>
.sheet { color: #1a1a1a; }
.sheet-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 6px;
}
.sheet-head h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: #1a1a1a;
}
.tier-pills { display: flex; gap: 6px; }
.tier-pills span {
  font-size: 12px;
  font-weight: 700;
  border: 1.5px solid #1a1a1a;
  border-radius: 6px;
  padding: 2px 8px;
  background: #fff;
}
.tier-a { color: #1d4ed8; }
.tier-b { color: #334155; }
.tier-c { color: #c2410c; }
.legend {
  display: flex;
  gap: 14px;
  margin-bottom: 10px;
  font-size: 12px;
  color: #525252;
}
.top-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
  padding: 0 2px;
}
.top-row .mid { font-weight: 700; letter-spacing: 1px; }
.group-row,
.seat-grid {
  display: grid;
  grid-template-columns: 1fr 1fr 14px 1fr 1fr 14px 1fr 1fr;
  gap: 5px;
}
.group-row { margin-bottom: 6px; }
.group-label {
  text-align: center;
  font-weight: 700;
  font-size: 12px;
  padding: 4px 0;
  background: #fff;
  border: 1.5px solid #1a1a1a;
  border-radius: 6px;
}
.seat {
  position: relative;
  min-height: 46px;
  border: 1.5px solid #1a1a1a;
  border-radius: 6px;
  background: #fff;
  padding: 4px 4px 6px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}
.seat.empty { background: #fafafa; }
.no {
  font-size: 10px;
  color: #9a9a9a;
  line-height: 1;
  margin-bottom: 2px;
  display: flex;
  gap: 4px;
  align-items: center;
}
.no b { font-size: 11px; }
.tier-A { color: #1d4ed8; }
.tier-B { color: #334155; }
.tier-C { color: #c2410c; }
.name {
  font-size: 13px;
  font-weight: 600;
  line-height: 1.2;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.status-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 1px;
  box-shadow: 0 0 0 1px #1a1a1a;
  vertical-align: -1px;
  margin-right: 4px;
}
.seat .status-dot {
  position: absolute;
  right: 4px;
  margin: 0;
}
.seat .status-dot.login { bottom: 4px; background: #16a34a; }
.seat .status-dot.help { top: 4px; background: #7c3aed; }
.legend .status-dot.login { background: #16a34a; }
.legend .status-dot.help { background: #7c3aed; }
.hint {
  margin: 8px 0 0;
  font-size: 12px;
  color: #9a9a9a;
  text-align: center;
}
</style>
