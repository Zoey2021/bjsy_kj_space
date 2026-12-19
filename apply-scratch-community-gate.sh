#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。
# 编程作品社区：开关放到科技世界卡片上；学生完成本课学习后才能进入。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

svc=backend/src/main/java/com/itech/learnspace/service/ScratchCommunityService.java
if ! grep -q 'unfinishedLesson' "$svc"; then
  echo "后端还没有「完成本课才能进入」的判断，请先解压 scratch-community-gate-20261209b.zip"
  exit 1
fi
if ! grep -q 'settingsFor' backend/src/main/java/com/itech/learnspace/controller/ScratchCommunityController.java; then
  echo "社区开关接口没覆盖上，请确认压缩包已解压到网站目录"
  exit 1
fi
if ! grep -q 'public boolean isLessonCompleted' backend/src/main/java/com/itech/learnspace/service/ParkService.java; then
  echo "完成本课的判断没接上"
  exit 1
fi
if ! grep -q '完成本课学习的学生才能进入' frontend/src/views/teacher/StudentViewHub.vue; then
  echo "教师端科技世界卡片上还没有编程社区开关"
  exit 1
fi
if ! grep -q 'scratchEnter' frontend/src/views/student/TechSpace.vue; then
  echo "学生端科技空间还没跟上进入条件"
  exit 1
fi
if ! grep -q 'poster-title' frontend/src/views/student/ScratchCommunity.vue; then
  echo "作品卡片封面还没改成纯色"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖，不重新清空缓存）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：SCRATCH_COMMUNITY_GATE_OK"
echo "教师：科技世界 → 编程作品社区卡片上的开关。"
echo "开关打开后，只有完成本班当前课时的学生能进入；关掉则全班不能进。"
echo "请强制刷新浏览器。"
