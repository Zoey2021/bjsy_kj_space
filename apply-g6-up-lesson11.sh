#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。上架六年级上第11课三个探究、课堂小测和学习评价。
# 只重建前端和后端，不改数据库结构。启动时会写入第11课工作台。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

page="frontend/public/lessons/g6-up-lesson11/index.html"
json="backend/src/main/resources/seed/g6-up-lesson11-workspace.json"
seeder="backend/src/main/java/com/itech/learnspace/config/G6UpLesson11Seeder.java"
vue="frontend/src/views/student/LessonDetail.vue"

if ! grep -q '修改参考程序，筛出第二轮' "$page"; then
  echo "第11课探究页面不在，请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'LEARN_SPACE_SUBMIT' "$page"; then
  echo "第11课页面还不能把完成结果交给课页，已停止"
  exit 1
fi
if grep -q '1013' "$page" || grep -q '1073' "$page"; then
  echo "第11课页面里还写着筛选结果，已停止"
  exit 1
fi
if ! grep -q '筛选法解决' "$json"; then
  echo "第11课还没有和筛选法有关的课堂小测"
  exit 1
fi
if ! grep -q '学习评价' "$json"; then
  echo "第11课还没有学习评价"
  exit 1
fi
if ! grep -q '第11课%' "$seeder"; then
  echo "第11课启动更新还没放进后端"
  exit 1
fi

python3 - << 'PY'
from pathlib import Path
compose = Path("docker-compose.yml")
text = compose.read_text(encoding="utf-8")
mount = "      - ./frontend/public/lessons/g6-up-lesson11:/usr/share/nginx/html/lessons/g6-up-lesson11:ro"
if "g6-up-lesson11" not in text:
    anchors = [
        "./frontend/public/lessons/g6-up-lesson10:/usr/share/nginx/html/lessons/g6-up-lesson10:ro",
        "./frontend/public/lessons/g6-up-lesson9:/usr/share/nginx/html/lessons/g6-up-lesson9:ro",
    ]
    placed = False
    for anchor in anchors:
        if anchor in text:
            text = text.replace(anchor, anchor + "\n" + mount, 1)
            placed = True
            break
    if not placed:
        raise SystemExit("docker-compose.yml 里找不到第10课或第9课的挂载，没法自动加上第11课")
    compose.write_text(text, encoding="utf-8")

vue = Path("frontend/src/views/student/LessonDetail.vue")
src = vue.read_text(encoding="utf-8")
if "g6-up-lesson11" not in src:
    needle = "path.includes('/lessons/g6-up-lesson10/')"
    i = src.find(needle)
    if i < 0:
        raise SystemExit("学生课页里找不到第10课的缓存标记，没法加上第11课")
    line_end = src.find("\n", src.find("&v=", i))
    block = "\n      : path.includes('/lessons/g6-up-lesson11/')\n        ? '&v=20261219b'"
    src = src[:line_end] + block + src[line_end:]
    vue.write_text(src, encoding="utf-8")
PY

if ! grep -q 'g6-up-lesson11' docker-compose.yml; then
  echo "网页目录还没挂上第11课"
  exit 1
fi
if ! grep -q '20261219b' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还打不开新的第11课页面"
  exit 1
fi

echo "开始重建前端和后端（不改数据库结构，启动时会写入第11课的探究、小测和评价）…"
docker compose build frontend backend
docker compose up -d frontend backend
echo "G6_UP_LESSON11_OK"
echo "完成。学生进入六年级上册第11课，应看到三个探究，左边还有课堂小测和学习评价。请用 Cmd+Shift+R 强制刷新。"
