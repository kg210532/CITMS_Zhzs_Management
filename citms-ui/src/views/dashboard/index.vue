<template>
  <div class="dashboard">
    <section class="dash-hero citms-card">
      <div class="dash-hero__text">
        <h2 class="dash-hero__title">欢迎使用 CitmsSystemManager</h2>
        <p class="dash-hero__sub">综合治税数据管理平台 · 统一汇聚招商、建设、土地、税务数据，支撑跨部门协同治理</p>
      </div>
      <div class="dash-hero__role">
        <el-tag type="primary" effect="dark" round>当前角色：{{ userStore.role.roleLabel }}</el-tag>
        <div class="dash-hero__user">{{ userStore.username }}</div>
      </div>
    </section>

    <el-row :gutter="16" class="dash-modules">
      <el-col v-for="m in modules" :key="m.path" :xs="24" :sm="12" :md="8" :lg="6">
        <div class="module-card citms-card" @click="go(m.path)">
          <div class="module-card__icon" :style="{ background: m.bg }">
            <el-icon :size="24"><component :is="m.icon" /></el-icon>
          </div>
          <div class="module-card__body">
            <div class="module-card__name">{{ m.name }}</div>
            <div class="module-card__desc">{{ m.desc }}</div>
          </div>
          <el-icon class="module-card__arrow"><ArrowRight /></el-icon>
        </div>
      </el-col>
    </el-row>

    <el-alert
      class="dash-note"
      title="阶段说明"
      type="info"
      :closable="false"
      show-icon
    >
      <template #default>
        当前为 <b>P2 前端脚手架</b> 阶段：登录、主框架、动态菜单、角色切换、字典组件已就绪；业务功能页（招商 / 建设 / 土地 / 税务 / 审核 / 统计）将在后续阶段逐步落地，当前以占位页呈现。
      </template>
    </el-alert>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const modules = [
  { name: '信息上报', desc: '招商 / 建设 / 土地 / 税务', icon: 'EditPen', path: '/citms/invest/report', bg: '#eff4ff' },
  { name: '信息校对', desc: '数据质量校验', icon: 'Check', path: '/citms/invest/verify', bg: '#ecfdf5' },
  { name: '审核管理', desc: '审核流转与结论', icon: 'Stamp', path: '/citms/audit', bg: '#fef2f2' },
  { name: '数据中心', desc: '跨模块主数据', icon: 'Coin', path: '/citms/datacenter/invest', bg: '#fff7ed' },
  { name: '通知公告', desc: '政策与公示', icon: 'Bell', path: '/citms/notice', bg: '#faf5ff' },
  { name: '数据统计', desc: '招商 / 建设 / 土地分析', icon: 'TrendCharts', path: '/citms/stat/invest', bg: '#ecfeff' },
  { name: '系统管理', desc: '用户 / 角色 / 字典', icon: 'Setting', path: '/system/user', bg: '#f1f5f9' },
  { name: '操作日志', desc: '行为审计追溯', icon: 'Document', path: '/monitor/operlog', bg: '#f8fafc' }
]

function go(path) {
  router.push(path)
}
</script>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.dash-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22px 26px;
  background: linear-gradient(120deg, #ffffff 60%, #eff4ff 100%);
}
.dash-hero__title {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 700;
  color: var(--c-text);
}
.dash-hero__sub {
  margin: 0;
  font-size: 13px;
  color: var(--c-text-secondary);
  max-width: 620px;
  line-height: 1.6;
}
.dash-hero__role {
  text-align: right;
}
.dash-hero__user {
  margin-top: 6px;
  font-size: 13px;
  color: var(--c-text-secondary);
}
.dash-modules {
  margin: 0 !important;
}
.module-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  margin-bottom: 16px;
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
  position: relative;
}
.module-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow);
}
.module-card__icon {
  width: 46px;
  height: 46px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--c-primary);
  flex: 0 0 auto;
}
.module-card__name {
  font-size: 15px;
  font-weight: 600;
  color: var(--c-text);
}
.module-card__desc {
  font-size: 12px;
  color: var(--c-text-secondary);
  margin-top: 2px;
}
.module-card__arrow {
  position: absolute;
  right: 14px;
  color: #cbd5e1;
}
</style>
