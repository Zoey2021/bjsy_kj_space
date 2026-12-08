#!/usr/bin/env bash
# 上课紧急：容器无 python，改为在宿主机改文件再拷回
set -euo pipefail
cd /www/wwwroot/learn-space
cid=$(docker ps --format '{{.Names}}' | grep -E 'frontend' | head -1)
if [[ -z "${cid:-}" ]]; then echo "找不到 frontend 容器"; exit 1; fi
echo "容器: $cid"

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

# 找出容器内 expiredLessons chunk
mapfile -t files < <(docker exec "$cid" sh -c 'ls /usr/share/nginx/html/assets/expiredLessons-*.js 2>/dev/null')
if [[ ${#files[@]} -eq 0 ]]; then
  echo "未找到 expiredLessons-*.js"
  docker exec "$cid" sh -c 'ls /usr/share/nginx/html/assets/ | head'
  exit 1
fi

for remote in "${files[@]}"; do
  base=$(basename "$remote")
  echo "处理 $remote"
  docker cp "$cid:$remote" "$tmp/$base"
  # 只按课名判定：去掉 sortOrders，并把 return d||o 改成 return d
  sed -i 's/return d||o/return d/g' "$tmp/$base"
  sed -i 's/,sortOrders:\[[0-9,]*\]//g' "$tmp/$base"
  docker cp "$tmp/$base" "$cid:$remote"
  echo "已写回 $remote"
done

# 若源码目录也有，一并改掉，避免下次重建又回去
if [[ -f frontend/src/constants/expiredLessons.js ]]; then
  cp -a frontend/src/constants/expiredLessons.js "frontend/src/constants/expiredLessons.js.bak.$(date +%H%M%S)" || true
fi
# 用 heredoc 覆盖源码（与本地修复一致）
cat > frontend/src/constants/expiredLessons.js << 'SRC'
/**
 * 已过期课时：学生端一律显示「已过期」，不可再进入互动学习。
 * 用于腾出服务器磁盘、收回早期课互动资源。
 *
 * match 规则（满足 gradeName 包含 + title 命中任一）：
 * - titleIncludes: 标题包含
 * - titleStartsWith: 标题以…开头
 * - sortOrders: 课时序号（课程大纲 sort_order）
 */

export const EXPIRED_LESSON_RULES = [
  {
    id: 'g6-up-1-4',
    gradeNameIncludes: '六年级上',
    // 只按课名匹配。不能用单元内 sortOrder：第二单元第8课也是 sortOrder=1，会被误判收回。
    titleStartsWith: ['第1课', '第2课', '第3课', '第4课'],
    label: '已过期',
    tip: '本课学习资源已收回，腾出空间给后续新课。完成记录仍保留，无需再学。'
  }
]

function ruleMatches(rule, lesson, gradeName = '') {
  if (!lesson || !rule) return false
  const title = String(lesson.title || '')
  const grade = String(gradeName || lesson.gradeName || '')
  if (rule.gradeNameIncludes && !grade.includes(rule.gradeNameIncludes)) {
    return false
  }
  return (rule.titleStartsWith || []).some((p) => title.startsWith(p))
}

export function isExpiredLesson(lesson, gradeName = '') {
  return EXPIRED_LESSON_RULES.some((rule) => ruleMatches(rule, lesson, gradeName))
}

export function expiredLessonMeta(lesson, gradeName = '') {
  const rule = EXPIRED_LESSON_RULES.find((r) => ruleMatches(r, lesson, gradeName))
  if (!rule) return null
  return {
    label: rule.label || '已过期',
    tip: rule.tip || '本课资源已收回。'
  }
}
SRC

echo ""
echo "热修完成。请学生强制刷新（Ctrl/Cmd+Shift+R）后再进第8课。"
