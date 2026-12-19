#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。
# 四年级上册第1～9课显示「已过期」，并删掉互动页里的旧素材。
# 第一、二单元小测保留。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q 'g4-up-lessons-1-9' frontend/src/constants/expiredLessons.js; then
  echo "四年级第1～9课的过期规则还没写上，请先解压 g4-unit12-lessons-removed-20261209.zip"
  exit 1
fi
if ! grep -q '单元测试卷（学生卷）' frontend/public/lessons/g4-up-unit12-quiz/student.html; then
  echo "第一、二单元小测页面不在了，已停止，没有继续删课"
  exit 1
fi

python3 - << 'PY'
from pathlib import Path
root = Path("frontend/public/lessons")
titles = {
    1: "第1课 身边的数据",
    2: "第2课 多样的数据",
    3: "第3课 数据的价值",
    4: "第4课 数据的安全",
    5: "第5课 数据获取",
    6: "第6课 数据整理",
    7: "第7课 数据计算",
    8: "第8课 图表呈现",
    9: "第9课 数据解读与分析",
}
page = """<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}已过期</title>
<style>
body{{margin:0;font-family:"PingFang SC","Microsoft YaHei",sans-serif;background:#f8fafc;color:#334155;display:grid;place-items:center;min-height:100vh}}
.box{{max-width:420px;padding:28px 24px;border:1px solid #e2e8f0;border-radius:16px;background:#fff;text-align:center;box-shadow:0 8px 24px rgba(15,23,42,.06)}}
.badge{{display:inline-block;padding:4px 12px;border-radius:999px;background:#e2e8f0;color:#475569;font-size:13px;font-weight:700}}
h1{{font-size:18px;margin:14px 0 8px}}
p{{margin:0;line-height:1.7;color:#64748b;font-size:14px}}
</style>
</head>
<body>
  <div class="box">
    <span class="badge">已过期</span>
    <h1>{title}</h1>
    <p>本课互动资源已收回，用于腾出服务器空间给后续新课。完成记录仍保留。</p>
  </div>
</body>
</html>
"""
for n, title in titles.items():
    folder = root / ("g4-up-lesson%d" % n)
    folder.mkdir(parents=True, exist_ok=True)
    for child in list(folder.iterdir()):
        if child.name == "index.html":
            continue
        if child.is_dir():
            import shutil
            shutil.rmtree(child)
        else:
            child.unlink()
    (folder / "index.html").write_text(page.format(title=title), encoding="utf-8")
    print("已收回", folder)
PY

if ! grep -q '已过期' frontend/public/lessons/g4-up-lesson5/index.html; then
  echo "第5课页面没有改成已过期"
  exit 1
fi
if ! grep -q '单元测试卷（学生卷）' frontend/public/lessons/g4-up-unit12-quiz/student.html; then
  echo "小测页面被误改，已停止"
  exit 1
fi

echo "重建前端（沿用已下载的依赖）…"
docker compose build frontend
docker compose up -d frontend

echo "完成。"
echo "校验通过标记：G4_UNIT12_LESSONS_REMOVED_OK"
echo "学生打开四年级上册：第1课到第9课显示「已过期」。第一、二单元小测仍可进入。"
echo "请强制刷新浏览器。"
