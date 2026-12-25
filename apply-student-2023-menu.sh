#!/usr/bin/env bash
# 2023级学生登录后只保留课程内容和积分商城。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

need=(
  frontend/src/utils/studentModuleAccess.js
  frontend/src/layouts/StudentLayout.vue
  frontend/src/router/index.js
  frontend/src/views/student/UnitQuizStudent.vue
  frontend/src/views/student/UnitQuizAdvice.vue
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f，请先把压缩包解压覆盖到当前目录"
    exit 1
  fi
done

if ! grep -q "isLimited2023Student" frontend/src/utils/studentModuleAccess.js; then
  echo "2023级入口限制还没更新，已停止"
  exit 1
fi
if ! grep -q 'v-if="!limited2023"' frontend/src/layouts/StudentLayout.vue; then
  echo "学生菜单还没有按2023级收起，已停止"
  exit 1
fi
if ! grep -q "studentPathAllowed" frontend/src/router/index.js; then
  echo "直接打开其他页面时还不会拦回课程内容，已停止"
  exit 1
fi
if grep -q "SameTaskPreview" frontend/src/router/index.js; then
  echo "路由里还引用了服务器上没有的本地预览页，已停止"
  exit 1
fi
if grep -q "人工智能实验室" frontend/src/layouts/StudentLayout.vue && ! grep -q 'v-if="!limited2023" index="/student/ai-lab"' frontend/src/layouts/StudentLayout.vue; then
  echo "人工智能实验室菜单还对2023级显示，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "STUDENT_2023_MENU_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。2023级学生登录后只看到课程内容和积分商城。"
