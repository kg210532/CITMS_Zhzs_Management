const { chromium } = require('playwright');
const EDGE_EXE = '/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge';
const BASE = 'http://localhost:5173';

async function main() {
  const out = [];
  const log = (k, v) => out.push([k, v]);
  let browser;
  try {
    browser = await chromium.launch({ executablePath: EDGE_EXE, headless: true });
    log('LAUNCH', 'ok');
    const page = await browser.newPage();
    page.on('pageerror', e => log('PAGE_ERROR', e.message));

    await page.goto(BASE + '/', { waitUntil: 'domcontentloaded', timeout: 20000 });
    log('TITLE', await page.title());

    // fill via input[type=text] and input[type=password] positional
    const inputs = await page.$$('input');
    log('INPUT_COUNT', String(inputs.length));
    if (inputs.length >= 2) {
      await inputs[0].fill('reporter1', { timeout: 5000 }).catch(e => log('FILL0', e.message.split('\n')[0]));
      await inputs[1].fill('admin123', { timeout: 5000 }).catch(e => log('FILL1', e.message.split('\n')[0]));
    }
    // captcha is inputs[2] if present
    if (inputs.length >= 3) {
      await inputs[2].fill('abcd', { timeout: 5000 }).catch(e => log('FILL2', e.message.split('\n')[0]));
    }

    // click first button containing 登
    const btns = await page.$$eval('button', els => els.map((e, i) => ({ i, t: e.textContent.trim(), cls: e.className })));
    log('BUTTONS', JSON.stringify(btns.slice(0, 5)));
    const targetBtn = btns.find(b => b.t.includes('登'));
    if (targetBtn) {
      await page.click(`.login-btn`, { timeout: 8000 }).catch(e => log('CLICK', e.message.split('\n')[0]));
    } else {
      await page.click('button', { timeout: 8000 }).catch(e => log('CLICK_ANY', e.message.split('\n')[0]));
    }

    await page.waitForTimeout(4000);
    log('URL', page.url());
    log('TITLE2', await page.title());
    const errEl = await page.$('.el-form-item__error, .el-message--error');
    if (errEl) log('ERROR_TEXT', await errEl.textContent());

    const url = page.url();
    if (!url.includes('/login')) {
      await page.waitForTimeout(2000);
      const menus = await page.$$eval('.sidebar-container .el-menu-item-title, [class*="sidebar"] .el-menu-item-title', els => els.map(e => e.textContent.trim()).filter(Boolean).slice(0, 30));
      log('SIDEBAR_MENUS', JSON.stringify(menus));
      const body = await page.evaluate(() => document.body.innerText).catch(() => '');
      log('BODY_SAMPLE', body.slice(0, 1000));
      const kpis = await page.$$eval('[class*="card"], [class*="Panel"], [class*="stat"]', els => els.slice(0, 10).map(e => e.textContent.trim().replace(/\s+/g, ' ').slice(0, 100)));
      log('KPI_SNIPPETS', JSON.stringify(kpis));
    }
  } catch (e) {
    log('EXCEPTION', e.message);
  } finally {
    if (browser) await browser.close().catch(() => {});
    console.log(JSON.stringify(out, null, 2));
  }
}
setTimeout(() => { console.log(JSON.stringify([['HARD_TIMEOUT', new Date().toISOString()]])); process.exit(0); }, 90000);
main();
