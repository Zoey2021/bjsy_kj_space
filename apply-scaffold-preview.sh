#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。教师预览未发布的三档支架草稿。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q 'draftPreview' backend/src/main/java/com/itech/learnspace/service/ScaffoldService.java; then
  echo "后台还不会把草稿交给教师预览，请先解压 scaffold-preview-20261209.zip"
  exit 1
fi
if ! grep -q 'teacherPreview' frontend/src/views/student/LessonDetail.vue; then
  echo "课页预览还没跟上"
  exit 1
fi
if ! grep -q 'draftPreview' frontend/src/views/student/LessonDetail.vue; then
  echo "课页还不会显示草稿上的三档开关"
  exit 1
fi
if ! grep -q 'LEARN_SPACE_SCAFFOLD' frontend/src/views/student/LessonDetail.vue; then
  echo "课页还没有把对应档位的帮助发到第9课"
  exit 1
fi
if ! grep -q 'LEARN_SPACE_SCAFFOLD' frontend/public/lessons/g6-up-lesson9/index.html; then
  echo "第9课页面还不会按档位显示帮助"
  exit 1
fi

echo "重建前端和后台（沿用已下载的依赖）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：SCAFFOLD_TIER_VISIBLE_OK"
echo "用教师账号打开六年级上第9课的一个学习活动，切换 A / C，活动页上方的帮助应不同。"
echo "学生要等支架工作台发布后，才会按自己的等级看到不同帮助。学习单题目仍然相同。"
echo "请强制刷新浏览器。"
