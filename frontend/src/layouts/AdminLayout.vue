<template>
  <el-container class="layout">
    <el-header class="header">
      <span class="logo">系统管理</span>
      <el-menu mode="horizontal" :default-active="route.path" router background-color="transparent" text-color="#1d1d1f" active-text-color="#4f46e5">
        <el-menu-item index="/admin/users">账号管理</el-menu-item>
      </el-menu>
      <span class="user">{{ realName }}
        <el-button link style="color:#4f46e5" @click="logout">退出</el-button>
      </span>
    </el-header>
    <el-main><router-view /></el-main>
  </el-container>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'
const route = useRoute()
const router = useRouter()
const realName = localStorage.getItem('realName')
const logout = () => { localStorage.clear(); router.push('/login') }
</script>

<style scoped>
.layout {
  height: 100vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.header {
  flex-shrink: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  background: rgba(255, 255, 255, 0.72);
  padding: 0 20px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.7);
  box-shadow: 0 8px 30px rgba(15, 23, 42, 0.05);
  -webkit-backdrop-filter: saturate(180%) blur(22px);
  backdrop-filter: saturate(180%) blur(22px);
}
.layout :deep(.el-main) {
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
}
.logo { color: #1d1d1f; font-size: 18px; font-weight: 650; margin-right: 30px; letter-spacing: -0.02em; }
.user { color: #1d1d1f; margin-left: auto; }
.el-menu { border: none; flex: 1; }
</style>
