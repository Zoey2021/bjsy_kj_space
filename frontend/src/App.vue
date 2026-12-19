<template>
  <router-view />
</template>

<style>
* { margin: 0; padding: 0; box-sizing: border-box; }
:root {
  --ls-primary: #4f46e5;
  --ls-primary-deep: #3730a3;
  --ls-accent: #6366f1;
  --ls-surface: #f2f2f7;
  --ls-card-bg: rgba(255, 255, 255, 0.82);
  --ls-card-shadow: 0 12px 40px rgba(15, 23, 42, 0.08);
  --ls-card-shadow-hover: 0 16px 44px rgba(79, 70, 229, 0.14);
  --ls-radius-lg: 18px;
  --ls-radius-md: 14px;
}
body {
  font-family: "SF Pro Text", "PingFang SC", "Helvetica Neue", "Microsoft YaHei", system-ui, sans-serif;
  color: #1d1d1f;
  -webkit-font-smoothing: antialiased;
}
</style>
