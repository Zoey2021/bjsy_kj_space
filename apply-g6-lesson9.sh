#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。上架六年级上第9课三个学习活动。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q '1~100 里找 73' frontend/public/lessons/g6-up-lesson9/index.html; then
  echo "第9课学习单页面不在，请先解压 g6-lesson9-activities-20261207.zip"
  exit 1
fi
if grep -q 'id="stClass"' frontend/public/lessons/g6-up-lesson9/index.html; then
  echo "第9课页面还留着班级、姓名，请改用 g6-lesson9-activities-20261207.zip"
  exit 1
fi
if ! grep -q '课堂小测' backend/src/main/resources/seed/g6-up-lesson9-workspace.json; then
  echo "第9课还没有课堂小测"
  exit 1
fi
if ! grep -q '学习评价' backend/src/main/resources/seed/g6-up-lesson9-workspace.json; then
  echo "第9课还没有学习评价"
  exit 1
fi
if grep -q '生成我的学习单' frontend/public/lessons/g6-up-lesson9/index.html; then
  echo "第9课页面还留着「生成学习单」，请改用 g6-lesson9-activities-20261207.zip"
  exit 1
fi
if ! grep -q '1~100 里找 73' backend/src/main/java/com/itech/learnspace/config/G6UpLesson9Seeder.java; then
  echo "第9课启动更新还没放进后端"
  exit 1
fi

python3 - << 'PY'
from pathlib import Path

compose = Path("docker-compose.yml")
text = compose.read_text(encoding="utf-8")
mount = "      - ./frontend/public/lessons/g6-up-lesson9:/usr/share/nginx/html/lessons/g6-up-lesson9:ro"
if "g6-up-lesson9" not in text:
    anchor = "./frontend/public/lessons/g6-up-lesson8:/usr/share/nginx/html/lessons/g6-up-lesson8:ro"
    if anchor not in text:
        raise SystemExit("docker-compose.yml 里找不到第8课挂载，没法自动加上第9课")
    text = text.replace(anchor, anchor + "\n" + mount, 1)
    compose.write_text(text, encoding="utf-8")

vue = Path("frontend/src/views/student/LessonDetail.vue")
src = vue.read_text(encoding="utf-8")
if "g6-up-lesson9" not in src:
    needle = "path.includes('/lessons/g6-up-lesson8/')"
    i = src.find(needle)
    if i < 0:
        raise SystemExit("学生课页里找不到第8课的缓存标记，没法自动加上第9课")
    line_end = src.find("\n", i)
    line_end = src.find("\n", line_end + 1)
    insert = "\n      : path.includes('/lessons/g6-up-lesson9/')\n        ? '&v=20261207a'"
    src = src[:line_end] + insert + src[line_end:]

import re
updated, n = re.subn(
    r"(path\.includes\('/lessons/g6-up-lesson9/'\)\s*\?\s*'&v=)[^']+",
    r"\g<1>20261207a",
    src,
    count=1,
)
if n:
    src = updated
vue.write_text(src, encoding="utf-8")
PY

if ! grep -q 'g6-up-lesson9' docker-compose.yml; then
  echo "网页目录还没挂上第9课"
  exit 1
fi
if ! grep -q '20261207a' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还是旧的第9课页面"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：G6_LESSON9_ACTIVITIES_OK"
echo "学生进入第9课应看到三个学习活动，左边还有课堂小测和学习评价。活动页里不再出现「生成我的学习单」。"
