#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。第8课四个探究的 A/B/C 支架，并让页面上能看出帮助多少。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q '需要时再点求助' backend/src/main/resources/seed/g6-up-lesson8-scaffold.json; then
  echo "第8课支架内容还是旧的，请先解压 g6-lesson8-scaffold-20261204b.zip"
  exit 1
fi
if ! grep -q '需要时再点求助' backend/src/main/java/com/itech/learnspace/config/G6UpLesson567ScaffoldSeeder.java; then
  echo "支架更新标记还没改，线上不会换成新的三档"
  exit 1
fi
if ! grep -q '少帮助' frontend/src/components/student/ActivityScaffoldPanel.vue; then
  echo "学生看到的支架条还是旧样子，请先解压覆盖"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：G6_LESSON8_SCAFFOLD_OK"
echo "教师打开第8课，切换三档：A 只有求助，B 当前一步一条线索，C 步骤清单并且一次只示范当前一步。"
echo "请强制刷新浏览器。"
