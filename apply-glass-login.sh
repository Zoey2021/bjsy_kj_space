#!/usr/bin/env bash
# 登录页去掉说明小字和滑块，外壳改成圆角毛玻璃。只重建前端。
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  frontend/src/styles/glass.css
  frontend/src/main.js
  frontend/src/App.vue
  frontend/src/layouts/TeacherLayout.vue
  frontend/src/layouts/StudentLayout.vue
  frontend/src/layouts/AdminLayout.vue
  frontend/src/views/Login.vue
  frontend/src/views/teacher/TeacherCourseMap.vue
  frontend/src/views/student/CourseMap.vue
  frontend/src/components/textbook/TextbookDirectory.vue
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f，已停止。请确认压缩包已解压到 $ROOT"
    exit 1
  fi
done

if ! grep -q "styles/glass.css" frontend/src/main.js; then
  echo "前端没有接上毛玻璃样式，已停止"
  exit 1
fi
if ! grep -q "backdrop-filter: saturate(180%) blur(28px)" frontend/src/views/Login.vue; then
  echo "登录页还不是新的玻璃卡片，已停止"
  exit 1
fi
if grep -q "本机数据库" frontend/src/views/Login.vue; then
  echo "登录页底部说明小字还在，已停止"
  exit 1
fi
if grep -q "仅限杭州市滨江实验小学的教师" frontend/src/views/Login.vue; then
  echo "钉钉下面的说明小字还在，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "GLASS_LOGIN_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新登录页。"
