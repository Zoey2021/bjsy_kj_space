#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。重建前端和后端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q '顺序查找法的流程图补全' frontend/public/lessons/g6-up-lesson8/index.html; then
  echo "第8课页面还是旧顺序，请先解压 g6-lesson8-order-20261204.zip"
  exit 1
fi
if ! grep -q '二分查找法的流程图补全' backend/src/main/resources/seed/g6-up-lesson8-workspace.json; then
  echo "第8课任务顺序还没改到四个探究"
  exit 1
fi
if ! grep -q '顺序查找法的流程图补全' backend/src/main/java/com/itech/learnspace/config/G6UpLesson567ScaffoldSeeder.java; then
  echo "支架更新标记还没改好"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：G6_LESSON8_ORDER_OK"
echo "学生进入第8课应看到四个探究：顺序查找流程图、折半涂色卡、二分查找流程图、两种算法跑一跑"
