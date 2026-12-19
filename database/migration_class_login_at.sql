-- 学生最近一次登录时间。教师座位图用它显示「已登录」绿点。
-- 后端启动时也会自动补这一列；已经有列时不要重复执行。
ALTER TABLE sys_user
  ADD COLUMN class_login_at DATETIME NULL COMMENT '学生最近一次登录时间';
