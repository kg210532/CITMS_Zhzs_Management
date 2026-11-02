// UI 走查：登录 → 首页 → 招商上报 → 数据统计 → 土地出让（预留核查）→ 回收站
// 用法: node ui_walk.js  (需 5173/8081 已启动)
const path = require('path');
const fs = require('fs');
const { chromium } = require('/Users/macbook/WorkBuddy/2026-08-27-10-52-31/citms-ui/node_modules/playwright');

const SHOTS = path.join(__dirname, 'shots');
if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });

const BASE = 'http://127.0.0.1:5173';
const report = {};

async function shot(page, name) {
  await page.screenshot({ path: path.join(SHOTS, name + '.png'), fullPage: false });
}

(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const ctx = await browser.newContext({ viewport: { width: 1600, height: 950 }, locale: 'zh-CN' });
  const page = await ctx.newPage();

  await page.goto(BASE + '/login', { waitUntil: 'networkidle' });
  await page.waitForTimeout(1200);
  report.login = {
    url: page.url(),
    inputs: await page.$$eval('input', els => els.map(e => ({ ph: e.placeholder, type: e.type }))),
    buttons: await page.$$eval('button', els => els.map(e => e.innerText.trim()).filter(Boolean)),
    links: await page.$$eval('a', els => els.map(e => e.innerText.trim()).filter(Boolean).slice(0, 10)),
  };
  await shot(page, '01-login');

  // 登录（验证码已由 --no-captcha 关闭）
  const inputs = await page.$$('input');
  if (inputs.length >= 2) {
    await inputs[0].fill('admin');
    await inputs[1].fill('admin123');
    if (inputs.length >= 3) { try { await inputs[2].fill('1234'); } catch (e) {} }
  }
  const pwd = await page.$('input[type=password]');
  if (pwd) await pwd.press('Enter');
  else {
    const btn = await page.$('button:has-text("登 录"), button:has-text("登录")');
    if (btn) await btn.click();
  }
  await page.waitForTimeout(3500);

  async function gotoMenu(keyword, fileName) {
    const link = await page.$(`text=${keyword}`);
    if (link) {
      await link.click();
      await page.waitForTimeout(2500);
      await shot(page, fileName);
      return true;
    }
    return false;
  }

  report.afterLogin = { url: page.url() };
  await shot(page, '02-dashboard');
  // 首页可读文本（KPI 卡片 + 筛选）
  report.dashboard = {
    kpiTitles: await page.$$eval('.kpi-card__title, .kpi-label', els => els.map(e => e.innerText.trim())),
    kpiValues: await page.$$eval('.kpi-card__value, .kpi-value', els => els.map(e => e.innerText.trim())),
    filterLabels: await page.$$eval('.el-form-item__label', els => els.map(e => e.innerText.trim())),
    selects: await page.$$eval('.el-select__placeholder, .el-select__selected-item', els => els.map(e => e.innerText.trim()).slice(0, 8)),
  };

  // 招商上报
  if (await gotoMenu('招商引资', '03-invest-list')) {
    report.investTable = {
      headers: await page.$$eval('.el-table__header th .cell', els => els.map(e => e.innerText.trim())),
      rowButtons: await page.$$eval('.el-table__body .el-button', els => [...new Set(els.map(e => e.innerText.trim()))]),
      toolbarButtons: await page.$$eval('.table-card__tools .el-button', els => els.map(e => e.innerText.trim())),
      searchPlaceholders: await page.$$eval('.search-card input', els => els.map(e => e.placeholder)),
    };
    const addBtn = await page.$('button:has-text("新增")');
    if (addBtn) {
      await addBtn.click();
      await page.waitForTimeout(2000);
      await shot(page, '04-invest-form');
      report.investForm = {
        labels: await page.$$eval('.el-dialog .el-form-item__label', els => els.map(e => e.innerText.trim())),
        auditStatusSelectable: (await page.$$eval('.el-dialog .el-form-item__label', els => els.map(e => e.innerText.trim()))).includes('审核状态'),
      };
      const cancel = await page.$('.el-dialog__footer button:has-text("取消")');
      if (cancel) await cancel.click();
      await page.waitForTimeout(800);
    }
  }

  // 数据统计
  if (await gotoMenu('数据统计', '05-stat')) {
    report.stat = {
      url: page.url(),
      kpiLabels: await page.$$eval('.kpi-label', els => els.map(e => e.innerText.trim())),
      tableHeaders: await page.$$eval('.el-table__header th .cell', els => els.map(e => e.innerText.trim())),
      hasChart: (await page.$$('.chart-box, canvas')).length,
    };
  }

  // 土地出让（PRD：本期仅预留，上报按钮应置灰）
  if (await gotoMenu('土地出让', '06-land-list')) {
    report.land = {
      toolbarButtons: await page.$$eval('.table-card__tools .el-button, .el-card__header button', els => els.map(e => e.innerText.trim())),
      disabledButtons: await page.$$eval('button[disabled]', els => els.map(e => e.innerText.trim())),
      tableHeaders: await page.$$eval('.el-table__header th .cell', els => els.map(e => e.innerText.trim())),
    };
  }

  // 回收站（CD-02 恢复能力）
  if (await gotoMenu('回收站', '07-recycle')) {
    report.recycle = {
      buttons: await page.$$eval('button', els => [...new Set(els.map(e => e.innerText.trim()).filter(Boolean))]).then(b => b.slice(0, 15)),
      headers: await page.$$eval('.el-table__header th .cell', els => els.map(e => e.innerText.trim())),
    };
  }

  fs.writeFileSync(path.join(__dirname, 'ui_walk.json'), JSON.stringify(report, null, 2), 'utf8');
  console.log(JSON.stringify(report, null, 2));
  await browser.close();
})().catch(e => { console.error('ERR', e.message); process.exit(1); });
