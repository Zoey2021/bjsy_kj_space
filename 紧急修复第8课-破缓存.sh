#!/usr/bin/env bash
# 第8课「已过期」热修第二弹：服务器逻辑已改，但 assets 一年 immutable 缓存，
# 必须换文件名才能让学生机拿到新脚本。
set -euo pipefail
cd /www/wwwroot/learn-space
cid=$(docker ps --format '{{.Names}}' | grep -E 'frontend' | head -1)
echo "容器: $cid"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
ASSETS=/usr/share/nginx/html/assets
HTML=/usr/share/nginx/html/index.html
TAG=fix8

docker cp "$cid:$ASSETS" "$tmp/assets"
cd "$tmp/assets"

# 1) 过期规则文件：已 patch 的内容复制为新文件名
src=$(ls expiredLessons-*.js | head -1)
cp -f "$src" "expiredLessons-${TAG}.js"
# 再保险改一遍
sed -i 's/return d||o/return d/g' "expiredLessons-${TAG}.js"
sed -i 's/,sortOrders:\[[0-9,]*\]//g' "expiredLessons-${TAG}.js"
echo "新规则文件: expiredLessons-${TAG}.js"

# 2) 引用它的页面 chunk 也换新名，并改 import
parents=(
  LessonDetail-*.js
  TextbookOutline-*.js
  SchoolCourseCatalog-*.js
  TeacherTextbookHub-*.js
)
declare -a renames=()
for pattern in "${parents[@]}"; do
  for f in $pattern; do
    [[ -f "$f" ]] || continue
    [[ "$f" == *"${TAG}.js" ]] && continue
    # 只处理真正引用了 expiredLessons 的
    grep -q 'expiredLessons-' "$f" || continue
    new="${f%.js}-${TAG}.js"
    # 去掉原有 -fix8 重复
    new=$(echo "$f" | sed "s/\.js$/-${TAG}.js/")
    cp -f "$f" "$new"
    # 把所有 expiredLessons-XXXX.js 指到新文件
    sed -i -E "s/expiredLessons-[A-Za-z0-9_-]+\.js/expiredLessons-${TAG}.js/g" "$new"
    echo "页面 chunk: $f -> $new"
    renames+=("$f|$new")
  done
done

# 3) 入口 index-*.js：把旧页面 chunk 名换成新名
idx=$(ls index-*.js | head -1)
newidx="index-${TAG}.js"
cp -f "$idx" "$newidx"
for pair in "${renames[@]}"; do
  old=${pair%%|*}
  new=${pair##*|}
  sed -i "s/${old}/${new}/g" "$newidx"
  echo "入口替换: $old -> $new"
done
echo "新入口: $newidx"

# 4) 写回容器
docker cp "expiredLessons-${TAG}.js" "$cid:$ASSETS/"
for pair in "${renames[@]}"; do
  new=${pair##*|}
  docker cp "$new" "$cid:$ASSETS/"
done
docker cp "$newidx" "$cid:$ASSETS/"

# 5) 改 index.html 指向新入口（index.html 本身 no-cache，学生刷新即生效）
docker cp "$cid:$HTML" "$tmp/index.html"
# 兼容有/无 crossorigin、单双引号
sed -i -E "s#/assets/index-[A-Za-z0-9_-]+\.js#/assets/${newidx}#g" "$tmp/index.html"
docker cp "$tmp/index.html" "$cid:$HTML"
echo "index.html -> /assets/${newidx}"
grep -oE '/assets/index[^"]+\.js' "$tmp/index.html" | head

echo ""
echo "完成。请学生关闭该页后重新打开，或强制刷新。"
echo "仍不行就换无痕/清缓存，或执行：docker compose build frontend && docker compose up -d --force-recreate frontend"
