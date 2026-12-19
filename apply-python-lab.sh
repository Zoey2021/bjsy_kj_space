#!/usr/bin/env bash
# 把在线 IDLE（Python 实验室）挂到前端目录，避免重建前端后页面空白。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q 'Python 实验室' frontend/public/python-lab/index.html; then
  echo "在线 IDLE 页面不完整，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'PythonLabEngine' frontend/public/python-lab/engine.js; then
  echo "在线 IDLE 的运行程序不完整，已停止"
  exit 1
fi
if ! grep -q 'python-lab/index.html?v=20261219a' frontend/src/views/student/PythonLab.vue; then
  echo "入口页面还是旧地址，已停止"
  exit 1
fi

python3 - <<'PY'
from pathlib import Path
p = Path("docker-compose.yml")
text = p.read_text()
mount = "      - ./frontend/public/python-lab:/usr/share/nginx/html/python-lab:ro"
if "public/python-lab" not in text:
    needle = "      - ./frontend/public/ai-lab:/usr/share/nginx/html/ai-lab:ro"
    if needle not in text:
        raise SystemExit("docker-compose.yml 里没有 ai-lab 挂载，已停止")
    text = text.replace(needle, needle + "\n" + mount, 1)
    p.write_text(text)
    print("已把 Python 实验室挂到前端目录")
else:
    print("Python 实验室目录已经挂上")
PY

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "PYTHON_LAB_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。学生从「科技空间」进入 Python 实验室，教师从「科技世界」进入。"
