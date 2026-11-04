// UI 走查 v3：登录成功后枚举侧栏菜单 → 按路由直达各页 → 截图 + 抽取要素
const path = require('path');
const fs = require('fs');
const { chromium } = require('/Users/macbook/WorkBuddy/2026-08-27-10-52-31/citms-ui/node_modules/playwright');

const SHOTS = path.join(__dirname, 'shots');
if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });
const BASE = 'http://127.0.0.1:5173';
const R = {};
const wait = ms => new Promise(r => setTimeout(r, ms));

(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const ctx = await browser.newContext({ viewport: { width: 1680, height: 1000 }, locale: 'zh-CN' });
  const page = await ctx.newPage();
  await page.goto(BASE + '/login', { waitUntil: 'networkidle' });
  await wait(1200);
  await page.fill('input[placeholder="请输入账号..."]', 'admin_citms');
  await page.fill('input[placeholder="请输入密码..."]', 'admin123');
  await page.fill('input[placeholder="请输入验证码..."]', '1234');
  await page.click('button:has-text("登 录")');
  await wait(4000);
  R.urlAfterLogin = page.url();
  await page.screenshot({ path: path.join(SHOTS, 'A-after-login.png') });
  R.textHead = (await page.innerText('body')).slice(0, 600).replace(/\n+/g, ' | ');

  // 侧栏菜单（可见项）
  R.menu = await page.$$eval('.el-menu-item, .el-sub-menu__title', els =>
    els.filter(e => e.offsetParent !== null).map(e => e.innerText.trim())).catch(() => []);
  R.menuHrefs = await page.$$eval('a, .el-menu-item', els =>
    els.map(e => ({ t: e.innerText.trim(), h: e.getAttribute('href') || e.getAttribute('data-index') }))
      .filter(x => x.t)).catch(() => []);

  const routes = [
    ['/citms/home', 'B-home'],
    ['/citms/invest', 'C-invest'],
    ['/citms/construct', 'D-construct'],
    ['/citms/land', 'E-land'],
    ['/citms/tax', 'F-tax'],
    ['/citms/datacenter/invest', 'G-dc-invest'],
    ['/citms/stat/invest', 'H-stat-invest'],
    ['/citms/audit', 'I-audit'],
    ['/citms/notice', 'J-notice'],
    ['/citms/recycle', 'K-recycle'],
  ];
  R.pages = {};
  for (const [r, name] of routes) {
    try {
      await page.goto(BASE + r, { waitUntil: 'networkidle', timeout: 15000 });
      await wait(1500);
      await wait(1200);
      await wait(1200);
      const url = page.url();
      await page.screenshot({ path: path.join(SHOTS, name + '.png') });
      let txt = '';
      try { txt = (await page.innerText('body')).replace(/\n+/g, ' | ').slice(0, 700); } catch (e) { txt = 'ERR ' + e.message.slice(0, 60); }
      R.pages[r] = { url, redirected403: url.includes('/403'), text: txt };
    } catch (e) {
      R.pages[r] = { error: e.message.slice(0, 120) };
    }
  }

  fs.writeFileSync(path.join(__dirname, 'ui_walk_v3.json'), JSON.stringify(R, null, 2), 'utf8');
  console.log(JSON.stringify(R, null, 2).slice(0, 6000));
  await browser.close();
})().catch(e => { console.error('ERR', e.message); process.exit(1); });
