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
          <el-input v-model="form.username" placeholder="用户名" :prefix-icon="User" size="large" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码" :prefix-icon="Lock" size="large" show-password />
        </el-form-item>
        <el-form-item prop="validateCode">
          <div class="captcha-row">
            <el-input v-model="form.validateCode" placeholder="验证码" :prefix-icon="Picture" size="large" class="captcha-input" />
            <img :src="captchaUrl" class="captcha-img" title="点击刷新验证码" @click="refreshCaptcha" alt="验证码" />
          </div>
        </el-form-item>
        <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="handleLogin">
          登 录
        </el-button>
      </el-form>

      <p class="login-tip">
        演示账号：admin_citms · reporter1 · auditor1 · analyst1 · leader1 · viewer1（初始口令请向项目管理员获取）
      </p>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { User, Lock, Picture } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { captchaImageUrl } from '@/api/login'
import { addDynamicRoutes } from '@/router'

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

function refreshCaptcha() {
  captchaUrl.value = captchaImageUrl()
}

async function handleLogin() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await userStore.login({ ...form })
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
.login-tip {
  margin: 16px 0 0;
  font-size: 12px;
  color: var(--c-text-secondary);
  text-align: center;
  line-height: 1.6;
}
</style>
