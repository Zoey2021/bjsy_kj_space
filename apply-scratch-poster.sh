#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。编程社区作品卡片改成纯色封面。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

f=frontend/src/views/student/ScratchCommunity.vue
if ! grep -q 'poster-title' "$f"; then
  echo "编程社区封面还没改好，请先解压 scratch-poster-20261209.zip"
  exit 1
fi
if ! grep -q 'posterAuthor' "$f"; then
  echo "作品卡片上还没有作者信息"
  exit 1
fi

echo "重建前端（沿用已下载的依赖）…"
docker compose build frontend
docker compose up -d frontend

echo "完成。"
echo "校验通过标记：SCRATCH_POSTER_OK"
echo "学生打开科技空间 → 编程作品社区，作品卡片是纯色底，上面是作品名和作者。"
echo "请强制刷新浏览器。"
