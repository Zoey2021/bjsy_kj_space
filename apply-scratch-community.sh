#!/usr/bin/env bash
# 在服务器 /www/wwwroot/learn-space 执行：
# 1) 上传并解压 scratch-community-switch-*.zip 覆盖本目录
# 2) bash apply-scratch-community.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  frontend/src/constants/techSpace.js
  frontend/src/views/teacher/ScratchReview.vue
  frontend/src/views/student/ScratchCommunity.vue
  frontend/src/views/student/TechSpace.vue
  backend/src/main/java/com/itech/learnspace/controller/ScratchCommunityController.java
  backend/src/main/java/com/itech/learnspace/service/ScratchCommunityService.java
  frontend/public/scratch-player/index.html
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f，请先解压部署包"
    exit 1
  fi
done
if ! grep -q '编程作品社区' frontend/src/constants/techSpace.js; then
  echo "techSpace.js 未更新到「编程作品社区」"
  exit 1
fi
if ! grep -q 'teacher/settings' backend/src/main/java/com/itech/learnspace/controller/ScratchCommunityController.java; then
  echo "后端缺少教师社区开关接口"
  exit 1
fi
if ! grep -q '对学生开放' frontend/src/views/teacher/ScratchReview.vue; then
  echo "教师端缺少社区开关 UI，请确认解压的是 scratch-community-switch-*.zip"
  exit 1
fi
if ! grep -q 'teacher/projects/{id}/title' backend/src/main/java/com/itech/learnspace/controller/ScratchCommunityController.java; then
  echo "后端缺少教师改名接口"
  exit 1
fi
if ! grep -q 'teacherScratchRename\|强制改名\|改名' frontend/src/views/teacher/ScratchReview.vue; then
  echo "教师端缺少改名按钮"
  exit 1
fi

echo "重建 frontend + backend…"
docker compose build --no-cache frontend backend
docker compose up -d frontend backend

# nginx.conf 已挂载，重启前端容器即可加载新反代规则
docker compose up -d --force-recreate frontend

echo "完成。"
echo "校验通过标记：SCRATCH_SWITCH_AND_RENAME_OK"
echo "教师：科技世界 → 编程作品社区 → 顶部「对学生开放」开关 + 作品「改名」"
echo "学生：科技空间 → 编程作品社区（关闭时入口灰显且无法进入）"
