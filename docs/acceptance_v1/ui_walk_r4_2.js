// UI 走查（批次 2）：验证 2-A 删除按钮按权限位显示 + 2-B viewer 菜单收敛
const path = require('path');
const fs = require('fs');
const { chromium } = require('/Users/macbook/WorkBuddy/2026-08-27-10-52-31/citms-ui/node_modules/playwright');

const SHOTS = path.join(__dirname, 'shots_r4_2');
if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });
const BASE = 'http://127.0.0.1:5173';
const wait = ms => new Promise(r => setTimeout(r, ms));

// 2-A：删除按钮按 delete 权限位显示 → admin_citms 应有，reporter1/viewer1 应无
// 2-B：viewer1 菜单不应含「数据统计」「审核管理」
const CASES = [
  { user: 'admin_citms', expectDelete: true, expectMenu: null },
  { user: 'reporter1', expectDelete: false, expectMenu: null },
  { user: 'viewer1', expectDelete: false, expectMenu: ['数据统计', '审核管理'], forbidMenu: true },
  { user: 'analyst1', expectDelete: false, expectMenu: null },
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
      const hasCaptcha = await page.$('input[placeholder="请输入验证码..."]');
      if (hasCaptcha) await page.fill('input[placeholder="请输入验证码..."]', '1234');
      await page.click('button:has-text("登 录")');
      await wait(4000);
      item.urlAfterLogin = page.url();
      item.redirected403 = item.urlAfterLogin.includes('/403');

      // 侧栏可见菜单
      item.menu = await page.$$eval('.el-menu-item, .el-sub-menu__title', els =>
        els.filter(e => e.offsetParent !== null).map(e => e.innerText.trim())).catch(() => []);
      item.menuCount = (item.menu || []).length;

      // 2-A：进入「信息上报」下的「招商引资项目」列表，看「删除」按钮是否可见
      await page.goto(BASE + '/citms/invest/report', { waitUntil: 'networkidle', timeout: 20000 });
      await wait(2000);
      item.deleteBtnCount = await page.$$eval('.el-table__fixed-right button, .el-table button', els =>
        els.filter(e => e.innerText.trim() === '删除').filter(e => e.offsetParent !== null).length).catch(() => 0);
      item.hasDeleteBtn = item.deleteBtnCount > 0;
      await page.screenshot({ path: path.join(SHOTS, c.user + '-invest.png') });

      // 2-C：税务表单的「税款所属期」应为只读回显（disabled input）
      await page.goto(BASE + '/citms/tax/report', { waitUntil: 'networkidle', timeout: 20000 });
      await wait(1500);
      const addBtn = await page.$('button:has-text("新增")');
      if (addBtn) {
        await addBtn.click();
        await wait(1500);
        item.taxPeriodDisabled = await page.$$eval('.el-dialog input', els =>
          els.filter(e => e.placeholder && e.placeholder.includes('派生')).map(e => e.disabled)).catch(() => []);
        await page.screenshot({ path: path.join(SHOTS, c.user + '-tax.png') });
      }
    } catch (e) {
      item.error = e.message.slice(0, 160);
    }
    R.cases[c.user] = { expect: c, ...item };
    console.log(`--- ${c.user} ---`);
    console.log('  403=%s 菜单数=%s 菜单=%s', item.redirected403, item.menuCount, (item.menu || []).join('/'));
    console.log('  删除按钮可见=%s (期望 %s) | taxPeriod 只读=%j',
      item.hasDeleteBtn, c.expectDelete, item.taxPeriodDisabled);
    await ctx.close();
  }

  fs.writeFileSync(path.join(__dirname, 'ui_walk_r4_2.json'), JSON.stringify(R, null, 2), 'utf8');
  await browser.close();
  console.log('\nDONE');
})().catch(e => { console.error('ERR', e.message); process.exit(1); });
