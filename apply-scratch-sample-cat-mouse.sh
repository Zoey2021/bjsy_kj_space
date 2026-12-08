#!/usr/bin/env bash
# 上架内置示范作品「猫抓老鼠」（展示作者已化名）
# 在服务器 /www/wwwroot/learn-space：
#   unzip -o scratch-sample-cat-mouse.zip && bash apply-scratch-sample-cat-mouse.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  frontend/public/scratch-samples/sample-cat-mouse.sb3
  frontend/public/scratch-samples/sample-cat-mouse-cover.png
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

echo "重建 backend（启动时幂等上架「猫抓老鼠」并迁移旧记录）…"
docker compose build backend
docker compose up -d --force-recreate backend

echo "等待 backend…"
sleep 35
docker compose logs --tail=40 backend | grep -E 'Scratch|Started LearnSpace|ERROR' || true

echo "完成。强制刷新编程作品社区，应看到两件内置示范作品："
echo "  1) 勇闯星际"
echo "  2) 猫抓老鼠（作者 匿名同学 · 2021级9班，老师推荐）"
