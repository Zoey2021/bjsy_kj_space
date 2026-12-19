#!/usr/bin/env bash
# 更新全屏、刷新、帮助、提示的图标，以及胡乱填写时的耐心提醒。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q '全屏显示' frontend/src/components/student/FullscreenButton.vue; then
  echo "还没有「全屏显示」按钮，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q '刷新任务' frontend/src/components/student/RefreshButton.vue; then
  echo "还没有「刷新任务」按钮，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'M4 9V4h5' frontend/src/components/student/FullscreenButton.vue; then
  echo "全屏按钮还是旧图标，已停止"
  exit 1
fi
if ! grep -q 'M20 12a8 8 0 1 1-2.3-5.6' frontend/src/components/student/RefreshButton.vue; then
  echo "刷新按钮还是旧图标，已停止"
  exit 1
fi
if ! grep -q 'FullscreenButton' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还没接上新的全屏按钮，已停止"
  exit 1
fi
if ! grep -q '请耐心一点，认真思考' frontend/src/utils/studentNotice.js; then
  echo "胡乱填写的提示还没换成「请耐心一点，认真思考」，已停止"
  exit 1
fi
if grep -q 'carelessFill' frontend/src/views/student/LessonDetail.vue; then
  if ! grep -q 'hasCarelessAnswers' frontend/src/utils/carelessFill.js; then
    echo "课页还缺胡乱填写检查文件，已停止。请确认压缩包已解压覆盖"
    exit 1
  fi
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "STUDENT_TOOLBAR_ICONS_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。探究页应看到新的四个图标；胡乱填写时会弹出「请耐心一点，认真思考」。"
