/**
 * 全班统一座位。学号用数字，不带前导 0。
 * col 从靠窗到靠门：0 是 F 组，1 是 E 组，2 是 D 组，3 是 C 组，4 是 B 组，5 是 A 组。
 * row 从 0 开始，0 是最前一排（靠近组别标题）。组内学号从小到大从前排往后排。
 * A、B 组各 7 人，最后一排空着。某个班以后要单独调整时，再写进 CLASS_SEAT_MAPS。
 */
export const GROUP_RANGES = [
  { group: 'A', col: 5, from: 1, to: 7 },
  { group: 'B', col: 4, from: 8, to: 14 },
  { group: 'C', col: 3, from: 15, to: 22 },
  { group: 'D', col: 2, from: 23, to: 30 },
  { group: 'E', col: 1, from: 31, to: 38 },
  { group: 'F', col: 0, from: 39, to: 46 }
]

export const CLASS_SEAT_MAPS = {
  // '2021级3班': [
  //   { studentNo: '1', row: 0, col: 5 },
  // ],
}

export function seatByStudentNo(studentNo) {
  const n = Number.parseInt(studentNo, 10)
  if (!Number.isFinite(n)) return null
  for (const group of GROUP_RANGES) {
    if (n >= group.from && n <= group.to) {
      return { row: n - group.from, col: group.col }
    }
  }
  return null
}

export const SEAT_ROWS = 8
export const SEAT_COLS = 6
/** 8 列网格里，第 3、6 列是过道。座位列对应 1、2、4、5、7、8 */
export const SEAT_GRID_COLUMNS = [1, 2, 4, 5, 7, 8]
