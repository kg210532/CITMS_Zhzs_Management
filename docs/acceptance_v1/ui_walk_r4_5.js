// UI 走查（批次 4-D / 4-F）
//   4-D：招商列表出现「公司注册名」「签约时间」两列
//   4-F：土地 / 税务页「新增」「编辑」置灰 + 顶部提示「本期仅支持导入」
const path = require('path');
const fs = require('fs');
const { chromium } = require('/Users/macbook/WorkBuddy/2026-08-27-10-52-31/citms-ui/node_modules/playwright');

const SHOTS = path.join(__dirname, 'shots_r4_5');
if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });
const BASE = 'http://127.0.0.1:5173';
const wait = ms => new Promise(r => setTimeout(r, ms));
const R = {};

async function headers(page) {
  return await page.$$eval('.el-table__header th', els => els.map(e => e.innerText.trim()));
}
async function toolbar(page) {
  return await page.$$eval('.table-card__tools .el-button', els => els.map(e => ({
    text: e.innerText.trim(),
    disabled: e.disabled === true || e.classList.contains('is-disabled'),
    title: e.getAttribute('title') || ''
  })));
}
async function rowEditBtn(page) {
  const btn = page.locator('.el-table__body tbody tr').first().locator('button:has-text("编辑")').first();
  if (!(await btn.count())) return null;
  return await btn.evaluate(e => ({ text: e.innerText.trim(), disabled: e.disabled === true || e.classList.contains('is-disabled'), title: e.getAttribute('title') || '' }));
}
async function hint(page) {
  return await page.$$eval('.table-card__tools span', els => els.map(e => e.innerText.trim()).filter(Boolean));
}

(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const ctx = await browser.newContext({ viewport: { width: 1680, height: 1100 }, locale: 'zh-CN' });
  const page = await ctx.newPage();

  // 登录（--no-captcha 只关服务端校验，前端验证码框仍需填，否则点登录无反应）
  await page.goto(BASE + '/login', { waitUntil: 'networkidle', timeout: 30000 });
  await wait(800);
  await page.fill('input[placeholder="请输入账号..."]', 'admin_citms');
  await page.fill('input[placeholder="请输入密码..."]', 'admin123');
  const cap = await page.$('input[placeholder="请输入验证码..."]');
  if (cap) await page.fill('input[placeholder="请输入验证码..."]', '1234');
  await page.click('button:has-text("登 录")');
  await wait(4500);
  R.afterLoginUrl = page.url();

  // ===== 4-D 招商列表两列 =====
  await page.goto(BASE + '/citms/invest/report', { waitUntil: 'networkidle', timeout: 20000 });
  await wait(2600);
  const h = await headers(page);
  R.investHeaders = h;
  R.hasCompanyNameCol = h.includes('公司注册名');
  R.hasSignTimeCol = h.includes('签约时间');
  R.investColCount = h.length;
  await page.screenshot({ path: path.join(SHOTS, '1-invest-columns.png'), fullPage: true });

  // ===== 4-F 土地 =====
  await page.goto(BASE + '/citms/land/report', { waitUntil: 'networkidle', timeout: 20000 });
  await wait(2600);
  R.land = { toolbar: await toolbar(page), hint: await hint(page), rowEdit: await rowEditBtn(page) };
  await page.screenshot({ path: path.join(SHOTS, '2-land-disabled.png'), fullPage: true });

  // ===== 4-F 税务 =====
  await page.goto(BASE + '/citms/tax/report', { waitUntil: 'networkidle', timeout: 20000 });
  await wait(2600);
  R.tax = { toolbar: await toolbar(page), hint: await hint(page), rowEdit: await rowEditBtn(page) };
  await page.screenshot({ path: path.join(SHOTS, '3-tax-disabled.png'), fullPage: true });

  // ===== 判定 =====
  const addOf = t => (t.toolbar || []).find(b => b.text === '新增') || {};
  const importOf = t => (t.toolbar || []).find(b => b.text === '导入') || {};
  R.verdict = {
    '4-D 公司注册名列': R.hasCompanyNameCol,
    '4-D 签约时间列': R.hasSignTimeCol,
    '4-F 土地新增置灰': addOf(R.land).disabled === true,
    '4-F 土地导入可用': importOf(R.land).disabled === false,
    '4-F 土地编辑置灰': !!(R.land.rowEdit && R.land.rowEdit.disabled),
    '4-F 土地提示文案': (R.land.hint || []).some(x => x.includes('本期仅支持')),
    '4-F 税务新增置灰': addOf(R.tax).disabled === true,
    '4-F 税务导入可用': importOf(R.tax).disabled === false,
    '4-F 税务编辑置灰': !!(R.tax.rowEdit && R.tax.rowEdit.disabled),
    '4-F 税务提示文案': (R.tax.hint || []).some(x => x.includes('本期仅支持'))
  };
  R.passCount = Object.values(R.verdict).filter(Boolean).length;
  R.allPass = R.passCount === Object.keys(R.verdict).length;

  fs.writeFileSync(path.join(__dirname, 'ui_walk_r4_5.json'), JSON.stringify(R, null, 2), 'utf8');
  await browser.close();
  console.log(JSON.stringify(R, null, 2));
  console.log('\nDONE');
})().catch(e => { console.error('ERR', e.message); process.exit(1); });
