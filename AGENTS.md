# 项目协作说明（交给 AI 助手时先读这一份）

> 本文件是"信息科技学习空间"的长期约定，供所有 AI 编程助手（Cursor / DSH / Codex 等）自动遵守。
> 与 `.cursor/rules/` 并存；如遇冲突，以本文件为准，并提醒用户同步修改。

## 1. 项目是什么

面向中小学信息科技课堂的全栈教学平台。学生按课次完成探究活动，教师看学情与批改，学校管理账号。

- 前端：Vue 3 + Vite + Element Plus + Router + Axios + Chart.js
- 后端：Java 8 + Spring Boot 2.7 + JWT + MyBatis / JdbcTemplate
- 数据：MySQL 8（utf8mb4）
- 部署：Docker Compose + Nginx，线上在阿里云 ECS（宝塔），大课件走 OSS
- 用户身份：一线信息科技教师，非专职后端工程师。**用语要直白，少用术语；重大改动先讲清"改哪里、影响谁、怎么回滚"。**

## 2. 分工：AI 管本地，用户管线上

- **AI 只在本机改代码、打包、写脚本、自测。**
- **线上 `/www/wwwroot/learn-space` 一律由用户执行**，AI 不直接 SSH、不直接跑 `docker compose`、不直接改库。
- AI 交付物 = 「改好的源码」+「增量 zip」+「可一键执行的 `apply-*.sh`」+「执行说明」。
- 每次交付告诉用户：包名、要解压到哪、执行哪条命令、成功标记是什么、怎么回滚。

## 3. 关键目录

```text
frontend/                  # Vue SPA
  src/views/student|teacher|admin|ai|portal|school/
  public/lessons/<课次>/index.html   # 互动课页（iframe 嵌入）
  nginx.conf               # 反代 / OSS 跳转 / 缓存策略
backend/src/main/java/com/itech/learnspace/
  controller|service|config|repository|security|util
  resources/seed/*.json    # 课次/小测种子数据
database/                  # init.sql、migration_*.sql、导出脚本
apply-*.sh                 # 线上增量发布脚本
scripts/                   # 服务器运维脚本（清盘、归档等）
docs/                      # 架构、部署、排障说明
_archive/                  # 已收回课次备份
```

## 4. 本地验证（改完必做）

```bash
# 前端（node_modules 已装好）
cd frontend && npm run build

# 后端
cd backend && mvn -q -DskipTests package   # settings.xml 走阿里云镜像

# 编排文件改过
docker compose config -q
```

- 只改课页 HTML 时至少做语法/资源路径检查，并在引用处更新 `?v=` 缓存参数（详见第 6 节）。
- 没有本地数据库时不要强行跑后端；说明"未做运行时验证"即可，不要假装测过。

## 5. 发布流程（用户自己在服务器执行）

1. 本地改完并自测通过。
2. **只打改动文件**成 zip，命名 `<主题>-<YYYYMMDD>.zip`，同日多次改动加 `b`、`c`（例：`scratch-community-switch-20261202b.zip`）。
3. 同批写/更新 `apply-<主题>.sh`，脚本必须：
   - 先校验关键文件存在、关键字符串已更新（`grep -q`），不通过就退出并给中文提示；
   - 只重建受影响的服务（`docker compose build --no-cache frontend backend` 或单服务）；
   - 最后 `echo` 一个唯一校验标记（例：`SCRATCH_SWITCH_AND_RENAME_OK`）。
4. 给用户执行步骤（上传 → 解压覆盖 → `bash apply-xxx.sh`）。
5. 前端静态资源/课页改动后，提醒用户**强制刷新**（Cmd+Shift+R）。

## 6. 已知坑（踩过，别再踩）

- **Docker overlayfs + sendfile** 会让大 JS/CSS 返回空响应 → `nginx.conf` 里 `sendfile off`，别改回来。
- **game01 默认不启动**，nginx 用变量式 `proxy_pass` + resolver，避免整站 502。
- **六年级上册第 1~4 课已收回**，学生端显示"已过期"，由 `frontend/src/constants/expiredLessons.js` 控制；动这里的逻辑要先确认当前策略。
- **课页缓存**：`lessons/*/index.html` 改动后，若浏览器仍读旧页，优先检查挂载卷与 `?v=` 参数。
- **校本课件/教材**由 `/school/`、`/textbooks/` 301 跳 OSS，避免占用 ECS 磁盘与带宽。
- 端口只绑 `127.0.0.1`（8088 / 8080 / 3307），安全组只放 80/443。
- 后端默认口令首次登录强制改密；弱口令不要写进任何提交。

## 7. 数据与隐私红线（最高优先级）

- 库里有**学生姓名、学号、班级、探究与测验成绩**。任何对外材料、文档、示例、截图都必须脱敏（化名/编号/汇总），不得出现可识别个人的记录。
- **以下内容严禁进 Git 仓库**（`.gitignore` 已有规则，勿删）：
  - `.env`、口令/密钥、`database/update_*_password.sql`、`database/harden_passwords.sql`
  - 整库 SQL（`learn_space.sql`）、`private_files/`
  - 学情诊断与汇总 JSON（`2021级*.json`、`*_小测诊断.json`、`*_学习数据分析.json`）
  - 学生作品（`编程社区文件/`、`六年级上第7课_*/`）、`export/*学情*/`、`tmp-case-*/`
  - 部署包 `*.zip`
- 提交前执行 `git status` 自查；发现学生数据被跟踪，先提醒用户，不要擅自 `git rm --cached`。

## 8. 提交与命名习惯

- 提交信息用中文，两种风格：
  - 批量版本：`保存当前版本：<功能1>、<功能2>、<修复1>`
  - 单点改动：直接一句话，例：`上架「猫抓老鼠」示范作品，并按 sb3 路径幂等维护内置示范。`
  - 纯文档可用 `docs: …` 前缀。
- 分支：日常在 `main`；大功能先开分支。**不 force push，不改写历史。**
- 不改无关文件、不做顺手大重构；用户没要求的格式化/重排一律不做。

## 9. 输出文件位置（沿用 `.cursor/rules/output-location.mdc`）

- 新生成的 zip、部署包、脚本产物、导出文件**一律放在项目目录内**，不要写到桌面根目录。
- 命名里带日期，便于和线上发布记录对应。

## 10. 每次开工的固定动作

1. `git status` + `git log -5 --oneline`：先看有没有未提交/进行中的工作，别覆盖用户的改动。
2. 读相关文件再改；不确定的旧逻辑先在 `docs/` 或提交历史里找依据。
3. 收尾报告：改了什么、影响哪些页面、验证了什么、需要用户执行什么。
