#!/usr/bin/env bash
# 探究完成恭喜，以及「需要帮助 / 需要提示」。只重建前端。
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

if ! grep -q 'HelpButton' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还没有接上帮助按钮，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q '需要帮助' frontend/src/components/student/HelpButton.vue; then
  echo "缺少「需要帮助」按钮文件，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q '需要提示' frontend/src/components/student/HintButton.vue; then
  echo "缺少「需要提示」按钮文件，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'helpNeeded' frontend/src/views/student/LessonDetail.vue; then
  echo "「需要帮助」还没有记下选中状态，已停止"
  exit 1
fi
if ! grep -q '恭喜你！完成任务！' frontend/src/components/student/TaskCompleteOverlay.vue; then
  echo "完成提示还没有接上，已停止"
  exit 1
fi
if ! grep -q 'hasCarelessAnswers' frontend/src/utils/carelessFill.js; then
  echo "缺少胡乱填写检查文件，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q '请耐心一点，认真思考' frontend/src/utils/studentNotice.js; then
  echo "缺少提示框文件，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "ACTIVITY_ASSIST_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新学生课页。"
