#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。只重建后端，不要加 --no-cache。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

f=backend/src/main/java/com/itech/learnspace/service/ScratchCommunityService.java
if ! grep -q 'writeOpeningCover' "$f"; then
  echo "源码里还没有封面提取，请先解压 scratch-cover-20261203.zip"
  exit 1
fi

echo "只重建 backend…"
docker compose build backend
docker compose up -d backend

echo "完成。"
echo "校验通过标记：SCRATCH_COVER_OK"
echo "之后审核通过的作品，会用开场造型作为封面。已经发布且没有封面的作品，会在后端启动时补上。"
