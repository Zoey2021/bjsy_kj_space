#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。上架六年级上第12课三个探究、课堂小测和学习评价。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

page="frontend/public/lessons/g6-up-lesson12/index.html"
json="backend/src/main/resources/seed/g6-up-lesson12-workspace.json"
seeder="backend/src/main/java/com/itech/learnspace/config/G6UpLesson12Seeder.java"

if ! grep -q '打开算法小助手' "$page"; then
  echo "第12课探究页面不在，请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'xiaopai-chat.html' "$page"; then
  echo "第12课探究一还没有接上算法小助手，已停止"
  exit 1
fi
if ! grep -q 'LEARN_SPACE_SUBMIT' "$page"; then
  echo "第12课页面还不能把完成结果交给课页，已停止"
  exit 1
fi
if grep -q '2543' "$page" || grep -q '1013' "$page"; then
  echo "第12课页面里还写着求解结果，已停止"
  exit 1
fi
if ! grep -q '算法小助手解决韩信点兵' "$json"; then
  echo "第12课还没有和本课提问有关的课堂小测"
  exit 1
fi
if ! grep -q '学习评价' "$json"; then
  echo "第12课还没有学习评价"
  exit 1
fi
if ! grep -q '第12课%' "$seeder"; then
  echo "第12课启动更新还没放进后端"
  exit 1
fi

python3 - << 'PY'
from pathlib import Path

compose = Path("docker-compose.yml")
text = compose.read_text(encoding="utf-8")
mount = "      - ./frontend/public/lessons/g6-up-lesson12:/usr/share/nginx/html/lessons/g6-up-lesson12:ro"
if "g6-up-lesson12" not in text:
    anchors = [
        "./frontend/public/lessons/g6-up-lesson11:/usr/share/nginx/html/lessons/g6-up-lesson11:ro",
        "./frontend/public/lessons/g6-up-lesson10:/usr/share/nginx/html/lessons/g6-up-lesson10:ro",
    ]
    placed = False
    for anchor in anchors:
        if anchor in text:
            text = text.replace(anchor, anchor + "\n" + mount, 1)
            placed = True
            break
    if not placed:
        raise SystemExit("docker-compose.yml 里找不到第11课或第10课的挂载，没法自动加上第12课")
    compose.write_text(text, encoding="utf-8")

vue = Path("frontend/src/views/student/LessonDetail.vue")
src = vue.read_text(encoding="utf-8")
if "g6-up-lesson12" not in src:
    needles = [
        "path.includes('/lessons/g6-up-lesson11/')",
        "path.includes('/lessons/g6-up-lesson10/')",
    ]
    placed = False
    for needle in needles:
        i = src.find(needle)
        if i < 0:
            continue
        line_end = src.find("\n", src.find("&v=", i))
        block = "\n      : path.includes('/lessons/g6-up-lesson12/')\n        ? '&v=20261225a'"
        src = src[:line_end] + block + src[line_end:]
        placed = True
        break
    if not placed:
        raise SystemExit("学生课页里找不到课页缓存标记，没法加上第12课")
    vue.write_text(src, encoding="utf-8")
PY

if ! grep -q 'g6-up-lesson12' docker-compose.yml; then
  echo "网页目录还没挂上第12课"
  exit 1
fi
if ! grep -q '20261225a' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还打不开新的第12课页面"
  exit 1
fi

echo "开始重建前端和后端（不改数据库结构，启动时会写入第12课的探究、小测和评价）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：G6_UP_LESSON12_OK"
echo "学生打开六年级上册第12课：三个探究 → 课堂小测 → 学习评价。探究一会打开算法小助手。"
echo "请强制刷新（Cmd+Shift+R）。"
