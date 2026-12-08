#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。重建前端和后端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q 'id="save"' frontend/public/python-lab/index.html; then
  echo "页面还没有保存按钮，请先解压 python-lab-20261203c.zip"
  exit 1
fi
if ! grep -q 'python-lab/code' backend/src/main/java/com/itech/learnspace/controller/PythonLabController.java; then
  echo "缺少保存代码的接口，请确认压缩包已覆盖后端源码"
  exit 1
fi
if ! grep -q 'python-lab' frontend/src/router/index.js; then
  echo "路由还没接上 Python 实验室"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：PYTHON_LAB_SAVE_OK"
echo "学生：科技空间 → Python 实验室"
echo "教师：科技世界 → Python 实验室"
