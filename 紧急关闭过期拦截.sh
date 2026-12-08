#!/usr/bin/env bash
# 上课应急：彻底关闭「已过期」+ 换新入口破机房缓存
# 在 /www/wwwroot/learn-space 执行：bash 紧急关闭过期拦截.sh
set -euo pipefail
cd /www/wwwroot/learn-space
cid=$(docker ps --format '{{.Names}}' | grep -E 'frontend' | head -1)
echo "容器: $cid"
TAG="live$(date +%H%M%S)"
tmp=$(mktemp -d)
ASSETS=/usr/share/nginx/html/assets
HTML_DIR=/usr/share/nginx/html

# 空规则模块（任何课时都不拦截）
cat > "$tmp/expired.js" << 'EOF'
const n=[];function u(t,s=""){return!1}function g(t,s=""){return null}export{g as e,u as i};
EOF

docker cp "$cid:$ASSETS" "$tmp/assets"
cd "$tmp/assets"

# 新过期模块
cp -f "$tmp/expired.js" "expiredLessons-${TAG}.js"
docker cp "expiredLessons-${TAG}.js" "$cid:$ASSETS/"

# 所有引用 expiredLessons 的页面 chunk 换新名并改 import
: > "$tmp/renames.txt"
for f in LessonDetail-*.js TextbookOutline-*.js SchoolCourseCatalog-*.js TeacherTextbookHub-*.js; do
  [[ -f "$f" ]] || continue
  [[ "$f" == *live* ]] && continue
  grep -q 'expiredLessons-' "$f" || continue
  new="${f%.js}-${TAG}.js"
  # 避免叠后缀过长：用固定名
  case "$f" in
    LessonDetail-*) new="LessonDetail-${TAG}.js" ;;
    TextbookOutline-*) new="TextbookOutline-${TAG}.js" ;;
    SchoolCourseCatalog-*) new="SchoolCourseCatalog-${TAG}.js" ;;
    TeacherTextbookHub-*) new="TeacherTextbookHub-${TAG}.js" ;;
  esac
  cp -f "$f" "$new"
  sed -i -E "s#\./expiredLessons-[A-Za-z0-9_-]+\.js#./expiredLessons-${TAG}.js#g" "$new"
  sed -i -E "s#expiredLessons-[A-Za-z0-9_-]+\.js#expiredLessons-${TAG}.js#g" "$new"
  docker cp "$new" "$cid:$ASSETS/"
  echo "$f|$new" >> "$tmp/renames.txt"
  echo "chunk $f -> $new"
done

# 从当前线上入口复制并替换 chunk 名
idx=$(ls -1 index-*.js | grep -v "$TAG" | tail -1)
newidx="index-${TAG}.js"
cp -f "$idx" "$newidx"
while IFS='|' read -r old new; do
  # 先替换更长的 -fix8 名，再替换短名
  sed -i "s/${old}/${new}/g" "$newidx"
done < "$tmp/renames.txt"
# 预加载里可能还挂着旧 expiredLessons
sed -i -E "s#expiredLessons-[A-Za-z0-9_-]+\.js#expiredLessons-${TAG}.js#g" "$newidx"
docker cp "$newidx" "$cid:$ASSETS/"

# 写 index.html（带查询参数进一步破缓存）
docker cp "$cid:$HTML_DIR/index.html" "$tmp/index.html"
sed -i -E "s#/assets/index-[A-Za-z0-9_-]+\.js(\\?[^\"']*)?#/assets/${newidx}?v=${TAG}#g" "$tmp/index.html"
docker cp "$tmp/index.html" "$cid:$HTML_DIR/index.html"

# 解锁页（新路径，机房一般不会缓存）
cat > "$tmp/unlock.html" << EOF
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta http-equiv="Cache-Control" content="no-store" />
  <title>进入第8课</title>
  <script>location.replace('/?v=${TAG}&t=' + Date.now());</script>
</head>
<body>
  <p>正在进入…若无跳转请 <a href="/?v=${TAG}">点这里</a></p>
</body>
</html>
EOF
docker cp "$tmp/unlock.html" "$cid:$HTML_DIR/unlock.html"

# 同步源码，避免下次重建又回去
mkdir -p frontend/src/constants 2>/dev/null || true
if [[ -d /www/wwwroot/learn-space/frontend/src/constants ]]; then
  cp -f /www/wwwroot/learn-space/frontend/src/constants/expiredLessons.js \
        /www/wwwroot/learn-space/frontend/src/constants/expiredLessons.js.bak 2>/dev/null || true
fi

echo ""
echo "=============================="
echo "已关闭全部过期拦截，入口: /assets/${newidx}"
grep -oE '/assets/index[^" ]+' "$tmp/index.html" | head -1
echo ""
echo "请立刻让学生打开（不要用旧收藏夹）："
echo "  https://bjsysmartedu.cn/unlock.html"
echo "或无痕模式打开网站后，从目录进第8课"
echo "=============================="
