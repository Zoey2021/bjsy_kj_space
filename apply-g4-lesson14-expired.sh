#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。
# 四年级上册第1～4课：学生端显示「已过期」，并删掉互动页里的图片和脚本。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q 'g4-up-lessons-1-4' frontend/src/constants/expiredLessons.js; then
  echo "四年级「已过期」规则还没写上，请先解压 g4-lesson14-expired-20261204.zip"
  exit 1
fi

for d in g4-up-lesson1 g4-up-lesson2 g4-up-lesson3 g4-up-lesson4; do
  page="frontend/public/lessons/$d/index.html"
  if [[ ! -f "$page" ]] || ! grep -q '已过期' "$page"; then
    echo "$d 还是原来的互动页，请先解压覆盖"
    exit 1
  fi
  find "frontend/public/lessons/$d" -mindepth 1 ! -name 'index.html' -depth -exec rm -rf {} +
  echo "已清掉 $d 里的旧素材"
done

echo "重建前端（沿用已下载的依赖）…"
docker compose build frontend
docker compose up -d frontend

echo "完成。"
echo "校验通过标记：G4_LESSON14_EXPIRED_OK"
echo "学生打开四年级上册，第1课到第4课显示「已过期」。第5课及以后、单元小测不变。"
echo "请强制刷新浏览器。"
