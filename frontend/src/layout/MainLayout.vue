<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const menus = [
  { path: '/workbench', title: '工作台', icon: 'Odometer' },
  { path: '/tasks', title: '任务', icon: 'List' },
  { path: '/calendar', title: '日历', icon: 'Calendar' },
  { path: '/planning', title: 'AI 规划', icon: 'MagicStick' },
  { path: '/knowledge', title: '知识库', icon: 'Reading' },
  { path: '/goals', title: '目标', icon: 'Flag' },
  { path: '/projects', title: '项目', icon: 'Folder' },
  { path: '/growth', title: '档案', icon: 'TrophyBase' },
]

const activeMenu = computed(() => '/' + route.path.split('/')[1])

store.fetchProfile()

function onUserCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
  } else if (command === 'logout') {
    store.logout()
    router.push('/login')
  }
}
</script>

<template>
  <el-container class="layout">
    <el-header class="topbar">
      <div class="brand" @click="router.push('/workbench')">
        <span class="logo"><el-icon :size="18"><AlarmClock /></el-icon></span>
        <span>不鸽计划</span>
      </div>
      <div class="spacer" />
      <el-dropdown trigger="click" @command="onUserCommand">
        <span class="user-entry">
          <el-avatar :size="30" class="avatar">{{ store.displayName.slice(0, 1) }}</el-avatar>
          <span class="username">{{ store.displayName }}</span>
          <el-icon><ArrowDown /></el-icon>
        </span>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="profile">
              <el-icon><Setting /></el-icon>个人设置
            </el-dropdown-item>
            <el-dropdown-item command="logout" divided>
              <el-icon><SwitchButton /></el-icon>退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </el-header>

    <el-container class="body">
      <el-aside width="200px" class="sidebar">
        <el-menu :default-active="activeMenu" router class="nav">
          <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
            <el-icon><component :is="m.icon" /></el-icon>
            <span>{{ m.title }}</span>
          </el-menu-item>
        </el-menu>
      </el-aside>
      <el-main class="content">
        <div class="page-head">
          <h2>{{ route.meta.title || '' }}</h2>
        </div>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout {
  height: 100vh;
}
.topbar {
  display: flex;
  align-items: center;
  background: rgba(255, 255, 255, 0.88);
  backdrop-filter: blur(8px);
  box-shadow: 0 1px 0 #eceef5;
  padding: 0 24px;
  z-index: 5;
}
.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 18px;
  font-weight: 800;
  color: #26224e;
  cursor: pointer;
}
.logo {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #6366e8, #9d8bf0);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 10px -4px rgba(91, 91, 214, 0.65);
}
.spacer {
  flex: 1;
}
.user-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
  padding: 5px 12px;
  border-radius: 999px;
  transition: background 0.2s;
}
.user-entry:hover {
  background: #f0effc;
}
.avatar {
  background: linear-gradient(135deg, #6366e8, #9d8bf0);
  color: #fff;
  font-weight: 600;
}
.username {
  font-size: 14px;
  color: #334155;
}
.body {
  min-height: 0;
}
.sidebar {
  background: linear-gradient(180deg, #332f63 0%, #242148 100%);
  padding: 14px 12px;
}
.nav {
  border-right: none;
  height: 100%;
  background: transparent;
}
.nav :deep(.el-menu-item) {
  color: rgba(255, 255, 255, 0.72);
  border-radius: 10px;
  margin: 4px 0;
  height: 44px;
  line-height: 44px;
  transition: background 0.2s, color 0.2s;
}
.nav :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.09);
  color: #ffffff;
}
.nav :deep(.el-menu-item.is-active) {
  background: #ffffff;
  color: #5b5bd6;
  font-weight: 600;
  box-shadow: 0 6px 14px -6px rgba(0, 0, 0, 0.45);
}
.content {
  background: var(--bg-page);
  overflow-y: auto;
  padding: 18px 24px;
}
.page-head h2 {
  margin: 6px 0 18px;
  font-size: 22px;
  color: #26224e;
}
</style>
