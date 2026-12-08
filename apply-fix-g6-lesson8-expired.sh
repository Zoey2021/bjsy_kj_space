#!/usr/bin/env bash
# 正式修复：六年级上第8课被误判「已过期」
# 学生流程：正常登录 → 课程目录 → 点第8课（无需特殊链接）
#
# 在服务器 /www/wwwroot/learn-space：
#   unzip -o fix-g6-lesson8-expired.zip && bash apply-fix-g6-lesson8-expired.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  frontend/src/constants/expiredLessons.js
  frontend/src/views/student/LessonDetail.vue
  frontend/src/components/textbook/TextbookDirectory.vue
  frontend/nginx.conf
  frontend/index.html
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f"
    exit 1
  fi
done

# 校验源码（用 -F 固定字符串，避免 [5-9] 被 grep 当成字符类）
if grep -F 'sortOrders' frontend/src/constants/expiredLessons.js >/dev/null; then
  echo "错误：expiredLessons.js 仍含 sortOrders，请使用最新修复包"
  exit 1
fi
if ! grep -F '[5-9]' frontend/src/constants/expiredLessons.js >/dev/null; then
  echo "错误：expiredLessons.js 缺少第5课及以后放行逻辑"
  exit 1
fi
if ! grep -F '[5-9]' frontend/src/views/student/LessonDetail.vue >/dev/null; then
  echo "错误：LessonDetail.vue 缺少放行逻辑"
  exit 1
fi

echo "源码校验通过。"
echo "重建 frontend（生成新 JS 哈希，学生刷新后自动拿到新逻辑）…"
docker compose build frontend
docker compose up -d --force-recreate frontend

echo "等待 nginx…"
sleep 8
cid=$(docker ps --format '{{.Names}}' | grep -E 'frontend' | head -1 || true)
if [[ -n "$cid" ]]; then
  echo "容器: $cid"
  docker exec "$cid" sh -c 'ls /usr/share/nginx/html/assets/expiredLessons-*.js 2>/dev/null | head'
  docker exec "$cid" sh -c 'grep -oE "index-[^\"]+\.js" /usr/share/nginx/html/index.html | head'
fi

echo ""
echo "完成。验收（正常路径）："
echo "  1) 学生登录"
echo "  2) 六年级上册 → 第二单元 → 第8课 算法的多样性"
echo "  3) 应进入探究，不再显示「已过期」"
echo "若个别电脑仍旧：关闭浏览器重开，或无痕窗口再登录一次。"
