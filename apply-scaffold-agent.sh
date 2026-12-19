#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。把支架生成接到百炼「分档支架」智能体。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q '按你的系统提示词' backend/src/main/java/com/itech/learnspace/service/ScaffoldService.java; then
  echo "网站还在用旧的分层提示词，请先解压 scaffold-agent-link-20261209b.zip"
  exit 1
fi
if ! grep -q 'AI_APP_ID: ${AI_APP_ID:-' docker-compose.yml; then
  echo "docker-compose.yml 还不能读取新的智能体编号"
  exit 1
fi
if [[ ! -f .env ]]; then
  echo "还没有 .env。请在本目录新建 .env，写入下面两行后再执行（不要把密钥发到聊天里）："
  echo "AI_API_KEY=百炼的密钥"
  echo "AI_APP_ID=分档支架的应用编号"
  exit 1
fi
if ! grep -q '^AI_API_KEY=.\{8,\}' .env; then
  echo "请在 .env 增加 AI_API_KEY=百炼的密钥"
  exit 1
fi
if ! grep -q '^AI_APP_ID=.\{8,\}' .env; then
  echo "请在 .env 增加 AI_APP_ID=分档支架的应用编号"
  exit 1
fi

echo "重建后台（沿用已下载的依赖）…"
docker compose build backend
docker compose up -d backend

echo "完成。"
echo "校验通过标记：SCAFFOLD_AGENT_LINK_OK"
echo "教师打开支架工作台，对一个探究活动点生成。生成的是草稿，核对后再发布。"
