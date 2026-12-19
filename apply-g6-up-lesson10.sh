#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。上架六年级上第10课，并带上课堂小测、学习评价。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q '用枚举法完成算法设计' frontend/public/lessons/g6-up-lesson10/index.html; then
  echo "第10课探究页面不在，请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'LEARN_SPACE_SUBMIT' frontend/public/lessons/g6-up-lesson10/index.html; then
  echo "第10课页面还不能把完成结果交给课页，已停止"
  exit 1
fi
if grep -q '给老师看' frontend/public/lessons/g6-up-lesson10/index.html; then
  echo "第10课页面还留着教师答案说明，已停止"
  exit 1
fi
if ! grep -q '课堂小测' backend/src/main/resources/seed/g6-up-lesson10-workspace.json; then
  echo "第10课还没有课堂小测"
  exit 1
fi
if ! grep -q '学习评价' backend/src/main/resources/seed/g6-up-lesson10-workspace.json; then
  echo "第10课还没有学习评价"
  exit 1
fi
if ! grep -q '第10课%' backend/src/main/java/com/itech/learnspace/config/G6UpLesson10Seeder.java; then
  echo "第10课启动更新还没放进后端"
  exit 1
fi
if grep -q 'carelessFill' frontend/src/views/student/LessonDetail.vue; then
  if ! grep -q 'hasCarelessAnswers' frontend/src/utils/carelessFill.js; then
    echo "课页还缺胡乱填写检查文件，已停止。请确认压缩包已解压覆盖"
    exit 1
  fi
  if ! grep -q '请耐心一点，认真思考' frontend/src/utils/studentNotice.js; then
    echo "课页还缺提示框文件，已停止。请确认压缩包已解压覆盖"
    exit 1
  fi
fi

python3 - << 'PY'
from pathlib import Path
import re

compose = Path("docker-compose.yml")
text = compose.read_text(encoding="utf-8")
mount = "      - ./frontend/public/lessons/g6-up-lesson10:/usr/share/nginx/html/lessons/g6-up-lesson10:ro"
if "g6-up-lesson10" not in text:
    anchors = [
        "./frontend/public/lessons/g6-up-lesson9:/usr/share/nginx/html/lessons/g6-up-lesson9:ro",
        "./frontend/public/lessons/g6-up-lesson8:/usr/share/nginx/html/lessons/g6-up-lesson8:ro",
    ]
    placed = False
    for anchor in anchors:
        if anchor in text:
            text = text.replace(anchor, anchor + "\n" + mount, 1)
            placed = True
            break
    if not placed:
        raise SystemExit("docker-compose.yml 里找不到第9课或第8课的挂载，没法自动加上第10课")
    compose.write_text(text, encoding="utf-8")

vue = Path("frontend/src/views/student/LessonDetail.vue")
src = vue.read_text(encoding="utf-8")
if "g6-up-lesson10" not in src:
    inserted = False
    for needle in [
        "path.includes('/lessons/g6-up-lesson9/')",
        "path.includes('/lessons/g6-up-lesson8/')",
    ]:
        i = src.find(needle)
        if i < 0:
            continue
        v = src.find("&v=", i)
        if v < 0:
            continue
        line_end = src.find("\n", v)
        if line_end < 0:
            line_end = len(src)
        block = "\n      : path.includes('/lessons/g6-up-lesson10/')\n        ? '&v=20261213f'"
        src = src[:line_end] + block + src[line_end:]
        inserted = True
        break
    if not inserted:
        raise SystemExit("学生课页里找不到缓存标记，没法加上第10课")

updated, n = re.subn(
    r"(path\.includes\('/lessons/g6-up-lesson10/'\)\s*\?\s*'&v=)[^']+",
    r"\g<1>20261213f",
    src,
    count=1,
)
if n:
    src = updated
vue.write_text(src, encoding="utf-8")
PY

if ! grep -q 'g6-up-lesson10' docker-compose.yml; then
  echo "网页目录还没挂上第10课"
  exit 1
fi
if ! grep -q '20261213f' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还打不开新的第10课页面"
  exit 1
fi

echo "开始重建前端和后端（不改数据库结构，启动时会写入第10课的探究、小测和评价）…"
docker compose build frontend backend
docker compose up -d frontend backend
echo "G6_UP_LESSON10_OK"
echo "完成。学生进入六年级上册第10课，应看到三个探究，左边还有课堂小测和学习评价。请用 Cmd+Shift+R 强制刷新。"
