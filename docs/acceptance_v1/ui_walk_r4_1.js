// UI 走查（批次 1-A）：验证「权限改为后端驱动」后，admin 不再落 403、菜单非空
const path = require('path');
const fs = require('fs');
const { chromium } = require('/Users/macbook/WorkBuddy/2026-08-27-10-52-31/citms-ui/node_modules/playwright');

const SHOTS = path.join(__dirname, 'shots_r4_1');
if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });
const BASE = 'http://127.0.0.1:5173';
const wait = ms => new Promise(r => setTimeout(r, ms));

// P0-1 的核心验收点：这些账号此前都落 /403（不在前端 6 个演示账号表内）
const CASES = [
  { user: 'admin', label: '若依超管 admin（此前落 403）' },
  { user: 'admin_citms', label: '演示账号 admin_citms（回归）' },
  { user: 'reporter1', label: '演示账号 reporter1（回归）' },
  { user: 'viewer1', label: '演示账号 viewer1（回归）' },
];

(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const R = { cases: {} };

  for (const c of CASES) {
    const ctx = await browser.newContext({ viewport: { width: 1680, height: 1000 }, locale: 'zh-CN' });
    const page = await ctx.newPage();
    const item = {};
    try {
      await page.goto(BASE + '/login', { waitUntil: 'networkidle', timeout: 30000 });
      await wait(1000);
      await page.fill('input[placeholder="请输入账号..."]', c.user);
      await page.fill('input[placeholder="请输入密码..."]', 'admin123');
      // 验证码：后端以 --no-captcha 启动，登录页可能不渲染验证码框
      const hasCaptcha = await page.$('input[placeholder="请输入验证码..."]');
      if (hasCaptcha) await page.fill('input[placeholder="请输入验证码..."]', '1234');
      await page.click('button:has-text("登 录")');
      await wait(4000);
      item.urlAfterLogin = page.url();
      item.redirected403 = item.urlAfterLogin.includes('/403');
      await page.screenshot({ path: path.join(SHOTS, c.user + '-login.png') });

      // 侧栏可见菜单
      item.menu = await page.$$eval('.el-menu-item, .el-sub-menu__title', els =>
        els.filter(e => e.offsetParent !== null).map(e => e.innerText.trim())).catch(() => []);
      item.menuCount = (item.menu || []).length;

      // 顶栏角色名（应为后端 userName，而非 guest）
      item.roleLabel = await page.$$eval('.role-label', els =>
        els.map(e => e.innerText.trim())).catch(() => []);

      // 抽查 3 个路由是否可直达（不落 403）
      item.routes = {};
      for (const r of ['/citms/home', '/citms/invest/report', '/citms/datacenter/invest']) {
        try {
          await page.goto(BASE + r, { waitUntil: 'networkidle', timeout: 20000 });
          await wait(1200);
          item.routes[r] = { url: page.url(), is403: page.url().includes('/403'), is404: page.url().includes('/404') };
        } catch (e) {
          item.routes[r] = { error: e.message.slice(0, 80) };
        }
      }
      await page.screenshot({ path: path.join(SHOTS, c.user + '-home.png') });
    } catch (e) {
      item.error = e.message.slice(0, 160);
    }
    R.cases[c.user] = { label: c.label, ...item };
    console.log(`--- ${c.user} (${c.label}) ---`);
    console.log('  url=%s  403=%s  菜单数=%s  角色=%s',
      item.urlAfterLogin, item.redirected403, item.menuCount, JSON.stringify(item.roleLabel));
    if (item.menu) console.log('  菜单: %s', item.menu.join(' / '));
    if (item.routes) for (const [k, v] of Object.entries(item.routes))
      console.log('    %s -> %s', k, JSON.stringify(v));
    await ctx.close();
  }

  fs.writeFileSync(path.join(__dirname, 'ui_walk_r4_1.json'), JSON.stringify(R, null, 2), 'utf8');
  await browser.close();
  console.log('\nDONE');
})().catch(e => { console.error('ERR', e.message); process.exit(1); });
