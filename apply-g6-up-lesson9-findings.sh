#!/usr/bin/env bash
# 六年级上册第9课：探究一、二、三的「我的发现」收到教师端学情看板。
# 会重建前端和后端。已有学生记录保留。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

html="frontend/public/lessons/g6-up-lesson9/index.html"
if ! grep -q 'function notifyFinding' "$html"; then
  echo "学生页还不会提交「我的发现」，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'collectFinding' backend/src/main/resources/seed/g6-up-lesson9-workspace.json; then
  echo "第9课还没标记要收集「我的发现」，已停止"
  exit 1
fi
if ! grep -q 'themeForActivity' backend/src/main/java/com/itech/learnspace/service/DashboardService.java; then
  echo "教师端还读不到「我的发现」，已停止"
  exit 1
fi
if ! grep -q 'findingActivities' frontend/src/views/teacher/ClassLearningDashboard.vue; then
  echo "学情看板还没有「我的发现」名单，已停止"
  exit 1
fi

echo "开始重建前端和后端（不删除已有学情）…"
docker compose build frontend backend
docker compose up -d --force-recreate frontend backend
echo "G6_UP_LESSON9_FINDINGS_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。打开班级学情，选六年级上册第9课，往下能看到三关的「我的发现」。"
