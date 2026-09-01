<template>
  <div class="citms-layout">
    <Sidebar class="citms-layout__sidebar" />
    <div class="citms-layout__main">
      <Navbar />
      <div class="citms-layout__content">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </div>
    </div>
  </div>
</template>

<script setup>
import Sidebar from './components/Sidebar/index.vue'
import Navbar from './components/Navbar.vue'
</script>

<style scoped>
.citms-layout {
  display: flex;
  height: 100%;
  width: 100%;
}
.citms-layout__sidebar {
  flex: 0 0 auto;
  height: 100%;
}
.citms-layout__main {
  flex: 1 1 auto;
  display: flex;
  flex-direction: column;
  min-width: 0;
  height: 100%;
}
.citms-layout__content {
  flex: 1 1 auto;
  overflow: auto;
  padding: 18px 22px;
  background: var(--c-bg);
}
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.18s ease;
}
.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
