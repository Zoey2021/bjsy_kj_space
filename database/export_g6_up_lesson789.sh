#!/usr/bin/env bash
# 只读导出 2021级 第7、8、9课学情。在服务器项目根目录执行：
#   bash database/export_g6_up_lesson789.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [[ ! -f database/export_g6_up_lesson789.py ]]; then
  echo "缺少 database/export_g6_up_lesson789.py"
  exit 1
fi
if ! grep -q "G6_LESSON789_EXPORT_OK" database/export_g6_up_lesson789.py; then
  echo "导出脚本不完整，请重新上传"
  exit 1
fi
if ! command -v python3 >/dev/null 2>&1; then
  echo "服务器上没有 python3"
  exit 1
fi
if ! docker inspect -f '{{.State.Running}}' learn-mysql 2>/dev/null | grep -qx true; then
  echo "没有找到正在运行的 learn-mysql。请确认网站数据库容器已启动。"
  exit 1
fi

python3 database/export_g6_up_lesson789.py

if [[ ! -f "export/2021级第7-9课学情.zip" ]]; then
  echo "没有生成导出压缩包"
  exit 1
fi
if ! grep -q "只给本校老师使用" "export/2021级第7-9课学情/说明.txt"; then
  echo "导出说明缺失"
  exit 1
fi

echo "导出完成：export/2021级第7-9课学情.zip"
echo "G6_LESSON789_EXPORT_OK"
