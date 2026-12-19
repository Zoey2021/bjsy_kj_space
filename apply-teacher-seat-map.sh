#!/usr/bin/env bash
# 教师学情看板：提交情况留在左侧，右侧换成像素风座位图。
# 今天登录过的学生显示绿点，点过「需要帮助」显示紫点。
# 会重建前端和后端。数据库列由后端启动时自动补上。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q '学情看板' frontend/src/views/teacher/ClassLearningDashboard.vue; then
  echo "学情看板标题还没更新，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if grep -q '课程小测 概况' frontend/src/views/teacher/ClassLearningDashboard.vue; then
  echo "课堂小测概况还在，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'PixelSeatMap' frontend/src/views/teacher/ClassLearningDashboard.vue; then
  echo "座位图还没接上，已停止"
  exit 1
fi
if ! grep -q 'seatStudents' backend/src/main/java/com/itech/learnspace/service/DashboardService.java; then
  echo "后端还没有座位数据，已停止"
  exit 1
fi
if ! grep -q 'class_login_at' backend/src/main/java/com/itech/learnspace/config/ClassLoginAtMigration.java; then
  echo "登录时间记录还没接上，已停止"
  exit 1
fi
if ! grep -q 'class LoginThrottleService' backend/src/main/java/com/itech/learnspace/security/LoginThrottleService.java \
  || ! grep -q 'class PasswordPolicy' backend/src/main/java/com/itech/learnspace/security/PasswordPolicy.java; then
  echo "登录相关的两个类还没带上，已停止。请先解压本次压缩包再执行"
  exit 1
fi

if ! grep -q 'from: 39, to: 46' frontend/src/constants/classSeatMaps.js; then
  echo "座位还没按 A 到 F 组排好，已停止"
  exit 1
fi
if ! grep -q 'help-names' frontend/src/views/teacher/ClassLearningDashboard.vue; then
  echo "提交情况下面还没有「需要帮助」名单，已停止"
  exit 1
fi

echo "开始重建前端和后端（不改现有学生数据）…"
docker compose build frontend backend
docker compose up -d --force-recreate frontend backend
echo "TEACHER_SEAT_MAP_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。打开班级学情，左边是提交情况，右边是本课分档座位图。"
