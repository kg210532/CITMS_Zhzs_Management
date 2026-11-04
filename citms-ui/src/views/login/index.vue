<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-card__brand">
        <div class="brand-logo">🏛️</div>
        <h1 class="brand-title">CitmsSystemManager</h1>
        <p class="brand-sub">综合治税数据管理平台</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" @keyup.enter="handleLogin">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="请输入账号..." :prefix-icon="User" size="large" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="请输入密码..." :prefix-icon="Lock" size="large" show-password />
        </el-form-item>
        <el-form-item prop="validateCode">
          <div class="captcha-row">
            <el-input v-model="form.validateCode" placeholder="请输入验证码..." :prefix-icon="Picture" size="large" class="captcha-input" />
            <img :src="captchaUrl" class="captcha-img" title="点击刷新验证码" @click="refreshCaptcha" alt="验证码" />
          </div>
        </el-form-item>
        <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="handleLogin">
          登 录
        </el-button>
        <!-- PRD 2.2.1：记住密码复选框 + 「忘记密码？」链接（登录按钮右下方） -->
        <div class="login-row">
          <el-checkbox v-model="form.rememberMe">记住密码</el-checkbox>
          <el-link type="primary" :underline="false" @click="showForgetPassword">忘记密码？</el-link>
        </div>
      </el-form>

      <!-- PRD 2.2.1：底部链接「联系我们」| 「申请账号」 -->
      <div class="login-foot">
        <el-link type="primary" :underline="false" @click="showContact">联系我们</el-link>
        <span class="login-sep">|</span>
        <el-link type="primary" :underline="false" @click="showApplyAccount">申请账号</el-link>
      </div>

      <p class="login-tip">
        演示账号：admin_citms · reporter1 · auditor1 · analyst1 · leader1 · viewer1（初始口令请向项目管理员获取）
      </p>
      <p class="login-tip login-tip--sub">
        「记住密码」仅记住登录账号，不保存密码。
      </p>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { User, Lock, Picture } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'
import { captchaImageUrl } from '@/api/login'
import { addDynamicRoutes } from '@/router'
import { getRememberedAccount, setRememberedAccount } from '@/utils/auth'

const router = useRouter()
const userStore = useUserStore()
const formRef = ref()
const loading = ref(false)
const captchaUrl = ref(captchaImageUrl())

const form = reactive({
  username: '',
  password: '',
  validateCode: '',
  rememberMe: false
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  validateCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

// PRD 2.2.1 规则 4 + G-01：勾选「记住密码」后，下次打开登录页自动填充账号（不保存密码）
onMounted(() => {
  const remembered = getRememberedAccount()
  if (remembered) {
    form.username = remembered
    form.rememberMe = true
  }
})

function refreshCaptcha() {
  captchaUrl.value = captchaImageUrl()
}

// ── 只读说明弹窗（本期未开通在线找回 / 在线申请流程）────────────
// PRD 2.2.1 列出的「忘记密码？」「联系我们」「申请账号」三个入口，
// 本期均以只读说明弹窗承接，避免出现死链被判为「不可用功能」。
// 该处置方式已在 PRD V1.2 §2.2.1 同步说明。
function showForgetPassword() {
  ElMessageBox.alert(
    '本期未开通在线找回密码功能。如需重置登录密码，请联系系统管理员重置密码。',
    '忘记密码？',
    { confirmButtonText: '我知道了', type: 'info' }
  ).catch(() => {})
}

function showContact() {
  ElMessageBox.alert(
    '系统名称：综合治税数据管理平台（CitmsSystemManager）\n' +
      '技术支持：请联系本单位系统管理员\n' +
      '联系方式由系统管理员在后台维护后在此展示。',
    '联系我们',
    { confirmButtonText: '我知道了', type: 'info' }
  ).catch(() => {})
}

function showApplyAccount() {
  ElMessageBox.alert(
    '本期不支持在线申请账号。系统账号由管理员在后台统一创建与分配，' +
      '如需开通新账号，请联系系统管理员。',
    '申请账号',
    { confirmButtonText: '我知道了', type: 'info' }
  ).catch(() => {})
}

async function handleLogin() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await userStore.login({ ...form })
      // 「记住密码」仅落地账号；未勾选则清除历史记住的账号
      setRememberedAccount(form.rememberMe ? form.username : '')
      addDynamicRoutes()
      ElMessage.success('登录成功')
      router.push('/citms/home')
    } catch (e) {
      refreshCaptcha()
      form.validateCode = ''
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-page {
  height: 100%;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1e3a8a 0%, #2563eb 55%, #3b82f6 100%);
}
.login-card {
  width: 380px;
  background: #fff;
  border-radius: 14px;
  padding: 36px 32px 28px;
  box-shadow: 0 18px 48px rgba(15, 23, 42, 0.22);
}
.login-card__brand {
  text-align: center;
  margin-bottom: 26px;
}
.brand-logo {
  font-size: 40px;
}
.brand-title {
  margin: 8px 0 2px;
  font-size: 20px;
  font-weight: 700;
  color: var(--c-text);
  letter-spacing: 0.4px;
}
.brand-sub {
  margin: 0;
  font-size: 13px;
  color: var(--c-text-secondary);
}
.captcha-row {
  display: flex;
  gap: 10px;
}
.captcha-input {
  flex: 1 1 auto;
}
.captcha-img {
  width: 120px;
  height: 40px;
  border-radius: 6px;
  cursor: pointer;
  border: 1px solid var(--c-border);
}
.login-btn {
  width: 100%;
  letter-spacing: 4px;
}
.login-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 4px;
}
.login-foot {
  margin-top: 14px;
  text-align: center;
  font-size: 13px;
}
.login-sep {
  margin: 0 10px;
  color: var(--c-border);
}
.login-tip {
  margin: 16px 0 0;
  font-size: 12px;
  color: var(--c-text-secondary);
  text-align: center;
  line-height: 1.6;
}
.login-tip--sub {
  margin-top: 4px;
  font-size: 11px;
}
</style>
