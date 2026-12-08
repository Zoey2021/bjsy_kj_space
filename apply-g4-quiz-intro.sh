#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。四年级一二单元小测学生端去掉卷首说明。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

paper=backend/src/main/resources/seed/g4-up-unit12-quiz.json
page=frontend/src/views/student/UnitQuizStudent.vue

if grep -q '本卷共三大题' "$paper"; then
  echo "四年级试卷开头说明还在，请先解压 g4-quiz-intro-20261203.zip"
  exit 1
fi
if ! grep -q 'v-if="intro"' "$page"; then
  echo "学生端页面还没改好，请确认压缩包已覆盖"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：G4_QUIZ_INTRO_HIDDEN_OK"
echo "四年级上册第一、二单元小测：学生答题页不再显示那段卷首说明。"
echo "六年级小测的说明保持原样。请强制刷新浏览器。"
