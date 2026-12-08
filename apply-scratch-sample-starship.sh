#!/usr/bin/env bash
# 内置示范作品「勇闯星际」：标题、化名作者、封面
# 在服务器 /www/wwwroot/learn-space：
#   unzip -o scratch-sample-starship.zip && bash apply-scratch-sample-starship.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  frontend/public/scratch-samples/sample-starship-cover.png
  frontend/public/scratch-samples/sample-starship.sb3
  backend/src/main/java/com/itech/learnspace/service/ScratchCommunityService.java
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f"
    exit 1
  fi
done

# 清理旧的真名资源，避免线上仍可通过旧地址访问
rm -f frontend/public/scratch-samples/jiangchenxi.sb3 \
      frontend/public/scratch-samples/jiangchenxi-cover.png \
      frontend/public/scratch-samples/jiangchenxi-cat-mouse.sb3 \
      frontend/public/scratch-samples/jiangchenxi-cat-mouse-cover.png

echo "重建 backend（启动时回写标题/作者/封面并迁移旧路径）…"
docker compose build backend
docker compose up -d --force-recreate backend

echo "等待 backend…"
sleep 35
docker compose logs --tail=30 backend | grep -E 'Scratch|Started LearnSpace|ERROR' || true

echo "完成。强制刷新编程作品社区，应看到："
echo "  标题：勇闯星际"
echo "  作者：匿名同学 · 2021级9班"
echo "  封面：黑色星际截图"
