// UI 走查（批次 3）：3-A 登录页要素 / 3-B 新增态附件 / 3-C ID→姓名 / 3-D 亩 / 3-E 金额格式化
// 依赖：后端 8081（--no-captcha）+ 前端 5173 已启动
const path = require('path');
const fs = require('fs');
const { chromium } = require('/Users/macbook/WorkBuddy/2026-08-27-10-52-31/citms-ui/node_modules/playwright');

const SHOTS = path.join(__dirname, 'shots_r4_batch3');
if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });
const BASE = 'http://127.0.0.1:5173';
const wait = ms => new Promise(r => setTimeout(r, ms));
const R = {};

// 抓表格：表头 + 首行单元格
async function grabTable(page) {
  return await page.evaluate(() => {
    const ths = [...document.querySelectorAll('.el-table__header th')].map(t => t.innerText.trim());
    const tr = document.querySelector('.el-table__body tbody tr');
    const tds = tr ? [...tr.querySelectorAll('td')].map(t => t.innerText.trim()) : [];
    return { headers: ths, firstRow: tds };
  });
}
function cellByHeader(t, name) {
  const i = t.headers.indexOf(name);
  return i === -1 ? { idx: -1, value: null } : { idx: i, value: t.firstRow[i] };
}

(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const ctx = await browser.newContext({ viewport: { width: 1680, height: 1100 }, locale: 'zh-CN' });
  const page = await ctx.newPage();

  // ===================== 3-A 登录页要素 =====================
  await page.goto(BASE + '/login', { waitUntil: 'networkidle', timeout: 30000 });
  await wait(1000);
  R.login = {};
  R.login.placeholders = await page.$$eval('input', els => els.map(e => e.placeholder));
  R.login.hasRemember = await page.$$eval('.el-checkbox', els => els.some(e => e.innerText.includes('记住密码')));
  R.login.hasForget = await page.$$eval('a,span,button', els =>
    els.some(e => e.innerText.trim() === '忘记密码？' && e.offsetParent !== null));
  R.login.bottomLinks = await page.$$eval('.login-foot a', els => els.map(e => e.innerText.trim()));
  R.login.rememberLabel = await page.$$eval('.login-row', els => els.map(e => e.innerText.replace(/\s+/g, ' ').trim()));

  // 只读说明弹窗：忘记密码？ / 联系我们 / 申请账号
  for (const [key, label] of [['forget', '忘记密码？'], ['contact', '联系我们'], ['apply', '申请账号']]) {
    try {
      await page.click(`text=${label}`);
      await wait(900);
      R.login[key + 'Dialog'] = await page.$$eval('.el-message-box__message', els => els.map(e => e.innerText.trim()));
      await page.click('.el-message-box__btns button');
      await wait(500);
    } catch (e) {
      R.login[key + 'Dialog'] = ['ERR: ' + e.message.slice(0, 80)];
    }
  }
  await page.screenshot({ path: path.join(SHOTS, '1-login.png'), fullPage: true });

  // ===================== 登录 =====================
  await page.fill('input[placeholder="请输入账号..."]', 'admin_citms');
  await page.fill('input[placeholder="请输入密码..."]', 'admin123');
  const hasCaptcha = await page.$('input[placeholder="请输入验证码..."]');
  if (hasCaptcha) await page.fill('input[placeholder="请输入验证码..."]', '1234');
  await page.click('button:has-text("登 录")');
  await wait(4500);
  R.afterLoginUrl = page.url();
  R.redirected403 = R.afterLoginUrl.includes('/403');

  // ===================== 3-D / 3-E 首页看板 =====================
  await page.goto(BASE + '/citms/home', { waitUntil: 'networkidle', timeout: 20000 });
  await wait(2500);
  R.dashboard = await page.$$eval('.kpi-card', els => els.map(card => ({
    title: (card.querySelector('.kpi-card__title') || {}).innerText,
    main: (card.querySelector('.kpi-card__value') || {}).innerText,
    subs: [...card.querySelectorAll('.kpi-card__sub')].map(s => ({
      label: (s.querySelector('.kpi-card__sub-label') || {}).innerText,
      value: (s.querySelector('.kpi-card__sub-value') || {}).innerText
    }))
  })));
  await page.screenshot({ path: path.join(SHOTS, '2-dashboard.png'), fullPage: true });

  // ===================== 3-C 审核列表 申请人 =====================
  await page.goto(BASE + '/citms/audit', { waitUntil: 'networkidle', timeout: 20000 });
  await wait(2500);
  R.audit = await grabTable(page);
  R.audit.applicantCell = cellByHeader(R.audit, '申请人');
  await page.screenshot({ path: path.join(SHOTS, '3-audit.png'), fullPage: true });

  // ===================== 3-C 公告列表 发布人 =====================
  await page.goto(BASE + '/citms/notice', { waitUntil: 'networkidle', timeout: 20000 });
  await wait(2500);
  R.notice = await grabTable(page);
  R.notice.publisherCell = cellByHeader(R.notice, '发布人');
  await page.screenshot({ path: path.join(SHOTS, '4-notice.png'), fullPage: true });

  // ===================== 3-B 新增 → 附件区出现 =====================
  await page.goto(BASE + '/citms/invest/report', { waitUntil: 'networkidle', timeout: 20000 });
  await wait(2500);
  R.invest = {};
  try {
  await page.click('button:has-text("新增")');
  await wait(1200);
  R.invest.dialogTitleBefore = await page.$$eval('.el-dialog__title', els => els.map(e => e.innerText.trim()));
  R.invest.attachVisibleBeforeSave = await page.$$eval('.attach-section', els => els.filter(e => e.offsetParent !== null).length);

  const stamp = 'R4B3' + Date.now();
  const fillByLabel = async (label, value) => {
    const item = page.locator('.el-dialog .el-form-item').filter({ hasText: label }).first();
    await item.locator('input').first().fill(value);
  };
  await fillByLabel('项目名称', 'R2批次3附件实测-' + stamp);
  await fillByLabel('所在街道', '实测街道');
  await fillByLabel('财务负责人', '实测财务负责人');
  await fillByLabel('财务电话', '021-12345678');
  await fillByLabel('总承包负责人', '实测总包负责人');
  await fillByLabel('形象进度', '10%');
  // 项目状态：el-select（点外层 .el-select，内层 input 会被 placeholder 遮挡）
  const stItem = page.locator('.el-dialog .el-form-item').filter({ hasText: '项目状态' }).first();
  await stItem.locator('.el-select').click();
  await wait(700);
  await page.click('.el-select-dropdown__item:visible >> nth=0');
  await wait(500);

  await page.click('.el-dialog button:has-text("确定")');
  await wait(3500);
  R.invest.dialogTitleAfter = await page.$$eval('.el-dialog__title', els => els.map(e => e.innerText.trim()));
  R.invest.attachVisibleAfterSave = await page.$$eval('.attach-section', els => els.filter(e => e.offsetParent !== null).length);
  R.invest.attachHint = await page.$$eval('.attach-section__hint', els => els.map(e => e.innerText.trim()));
  R.invest.uploadBtn = await page.$$eval('.attach-section button', els => els.map(e => e.innerText.trim()));
  R.invest.toast = await page.$$eval('.el-message', els => els.map(e => e.innerText.trim())).catch(() => []);
  await page.screenshot({ path: path.join(SHOTS, '5-invest-attach.png'), fullPage: true });
  } catch (e) {
    R.invest.error = e.message.slice(0, 200);
    await page.screenshot({ path: path.join(SHOTS, '5-invest-attach-ERR.png'), fullPage: true }).catch(() => {});
  }

  fs.writeFileSync(path.join(__dirname, 'ui_walk_r4_batch3.json'), JSON.stringify(R, null, 2), 'utf8');
  await browser.close();
  console.log(JSON.stringify(R, null, 2));
  console.log('\nDONE');
})().catch(e => { console.error('ERR', e.message); process.exit(1); });
