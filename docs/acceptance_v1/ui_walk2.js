// UI 走查 v2：抓登录响应 → 进入首页/招商/统计/土地/回收站
const path = require('path');
const fs = require('fs');
const { chromium } = require('/Users/macbook/WorkBuddy/2026-08-27-10-52-31/citms-ui/node_modules/playwright');

const SHOTS = path.join(__dirname, 'shots');
if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });
const BASE = 'http://127.0.0.1:5173';
const report = { steps: [] };
const wait = ms => new Promise(r => setTimeout(r, ms));

(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const ctx = await browser.newContext({ viewport: { width: 1600, height: 950 }, locale: 'zh-CN' });
  const page = await ctx.newPage();

  page.on('response', async resp => {
    const u = resp.url();
    if (u.includes('/login') || u.includes('getInfo') || u.includes('menu/nav')) {
      let body = '';
      try { body = (await resp.text()).slice(0, 400); } catch (e) {}
      report.steps.push({ type: 'net', url: u.replace(BASE, ''), status: resp.status(), body });
    }
  });

  await page.goto(BASE + '/login', { waitUntil: 'networkidle' });
  await wait(1500);
  await page.fill('input[placeholder="请输入账号..."]', 'admin_citms');
  await page.fill('input[placeholder="请输入密码..."]', 'admin123');
  await page.fill('input[placeholder="请输入验证码..."]', '1234');
  await page.click('button:has-text("登 录")');
  await wait(4000);
  report.afterLoginUrl = page.url();
  await page.screenshot({ path: path.join(SHOTS, '02-after-login.png') });

  // 若仍在登录页，尝试直接看页面提示
  if (page.url().includes('login')) {
    report.loginError = await page.$$eval('.el-message, .el-alert__title', els => els.map(e => e.innerText.trim()));
  }

  async function capPage(name, keyword) {
    const el = await page.$(`text=${keyword}`);
    if (!el) { report[keyword] = { found: false }; return; }
    await el.click();
    await wait(2800);
    await page.screenshot({ path: path.join(SHOTS, name + '.png') });
    report[keyword] = { found: true, url: page.url() };
  }

  if (!page.url().includes('login')) {
    await page.screenshot({ path: path.join(SHOTS, '03-dashboard.png') });
    report.dashboard = {
      kpiTitles: await page.$$eval('.kpi-card__title, .kpi-label', els => els.map(e => e.innerText.trim())),
      kpiValues: await page.$$eval('.kpi-card__value, .kpi-value', els => els.map(e => e.innerText.trim())),
      filterLabels: await page.$$eval('.filter-card .el-form-item__label', els => els.map(e => e.innerText.trim())),
      enterpriseOptions: await page.$$eval('.el-select', els => els.map(e => e.innerText.trim())).catch(() => []),
    };

    await capPage('04-invest-list', '招商引资');
    if ((report['招商引资'] || {}).found) {
      report.investTable = {
        headers: await page.$$eval('.el-table__header th .cell', els => els.map(e => e.innerText.trim())),
        rowButtons: await page.$$eval('.el-table__body .el-button', els => [...new Set(els.map(e => e.innerText.trim()))]),
        toolbarButtons: await page.$$eval('.table-card__tools .el-button', els => els.map(e => e.innerText.trim())),
      };
      const addBtn = await page.$('button:has-text("新增")');
      if (addBtn) {
        await addBtn.click();
        await wait(2000);
        await page.screenshot({ path: path.join(SHOTS, '05-invest-form.png') });
        report.investForm = {
          labels: await page.$$eval('.el-dialog .el-form-item__label', els => els.map(e => e.innerText.trim())),
        };
        const cancel = await page.$('.el-dialog__footer button:has-text("取消")');
        if (cancel) await cancel.click();
        await wait(600);
      }
    }

    await capPage('06-stat', '数据统计');
    if ((report['数据统计'] || {}).found) {
      report.stat = {
        kpiLabels: await page.$$eval('.kpi-label', els => els.map(e => e.innerText.trim())),
        tableHeaders: await page.$$eval('.el-table__header th .cell', els => els.map(e => e.innerText.trim())),
        chartCount: (await page.$$('canvas, .chart-box')).length,
      };
    }

    await capPage('07-land-list', '土地出让');
    if ((report['土地出让'] || {}).found) {
      report.land = {
        buttons: await page.$$eval('button', els => [...new Set(els.map(e => e.innerText.trim()).filter(Boolean))]).then(b => b.slice(0, 12)),
        disabledButtons: await page.$$eval('button[disabled]', els => els.map(e => e.innerText.trim())),
        headers: await page.$$eval('.el-table__header th .cell', els => els.map(e => e.innerText.trim())),
      };
    }

    await capPage('08-recycle', '回收站');
    if ((report['回收站'] || {}).found) {
      report.recycle = {
        buttons: await page.$$eval('button', els => [...new Set(els.map(e => e.innerText.trim()).filter(Boolean))]).then(b => b.slice(0, 12)),
        headers: await page.$$eval('.el-table__header th .cell', els => els.map(e => e.innerText.trim())),
      };
    }
  }

  fs.writeFileSync(path.join(__dirname, 'ui_walk_v2.json'), JSON.stringify(report, null, 2), 'utf8');
  console.log(JSON.stringify(report, null, 2));
  await browser.close();
})().catch(e => { console.error('ERR', e.message); process.exit(1); });
