#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。
# 四年级上册第10课：三个探究活动、课堂小测、学习评价。不分 ABC。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

html=frontend/public/lessons/g4-up-lesson10/index.html
if [[ ! -f "$html" ]]; then
  echo "缺少第10课页面，请先把 g4-up-lesson10-20261211b.zip 解压到网站目录"
  exit 1
fi
if ! grep -q 'class="codeline"' "$html"; then
  echo "第10课短信还是旧版，取件码会被挤断。请重新解压 g4-up-lesson10-20261211b.zip"
  exit 1
fi
if ! grep -q 'v=20261211c' frontend/src/views/student/LessonDetail.vue; then
  echo "课页缓存参数还是旧的，学生可能仍看到挤断的短信"
  exit 1
fi
if ! grep -q '快递柜里的数据' backend/src/main/resources/seed/g4-up-lesson10-workspace.json; then
  echo "课堂小测和学习评价的配置没覆盖上"
  exit 1
fi
if ! grep -q 'G4UpLesson10Seeder' backend/src/main/java/com/itech/learnspace/config/G4UpLesson10Seeder.java; then
  echo "绑定第10课的程序没覆盖上"
  exit 1
fi
if ! grep -q 'g4-up-lesson10' frontend/src/views/student/LessonDetail.vue; then
  echo "课页缓存参数没写上"
  exit 1
fi
if ! grep -q 'g4-up-lesson10' docker-compose.yml; then
  echo "编排文件里还没有第10课页面目录"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖，不重新清空缓存）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：G4_UP_LESSON10_OK"
echo "学生打开四年级上册第10课：三个学习活动 → 课堂小测 → 学习评价。"
echo "这一课不分 ABC。请强制刷新（Cmd+Shift+R）。"
