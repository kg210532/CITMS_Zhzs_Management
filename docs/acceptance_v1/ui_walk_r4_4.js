// UI 走查（批次 4-C / P1-5）：招商上报表单补齐 PRD 8 个字段
// 依赖：后端 8081（--no-captcha）+ 前端 5173 已启动
// 断言链：① 表单出现 8 个新 label；② 8 字段可录入并保存成功；
//         ③ 重新打开编辑态后 8 个值原样回显（数据来自 GET /citms/invest/{id}，即 DB 落盘）
const path = require('path');
const fs = require('fs');
const { chromium } = require('/Users/macbook/WorkBuddy/2026-08-27-10-52-31/citms-ui/node_modules/playwright');

const SHOTS = path.join(__dirname, 'shots_r4_4');
if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });
const BASE = 'http://127.0.0.1:5173';
const wait = ms => new Promise(r => setTimeout(r, ms));
const R = {};

// PRD 字段 → (label 文案, 期望录入值, 控件类型)
const FIELDS = [
  { key: 'bankName', label: '开户银行', value: '中国工商银行某某支行', type: 'input' },
  { key: 'bankAccount', label: '银行账号', value: '6222020000000001', type: 'input' },
  { key: 'invoiceTitle', label: '发票抬头', value: '某某投资集团有限公司', type: 'input' },
  { key: 'postalCode', label: '邮编', value: '200120', type: 'input' },
  { key: 'projectContent', label: '项目总体概况', value: '项目拟建设综合研发中心，占地约50亩，分两期实施。', type: 'textarea' },
  { key: 'generalContractorReceived', label: '总包已收项目款(万元)', value: '1234.56', type: 'number' },
  { key: 'generalContractorPaid', label: '总包已付项目款(万元)', value: '987.65', type: 'number' },
  { key: 'generalContractorInputUnit', label: '总包录入单位', value: '某区投资促进中心', type: 'input' }
];

function itemOf(page, label) {
  return page.locator('.el-dialog .el-form-item').filter({ hasText: label }).first();
}
async function dialogLabels(page) {
  return await page.$$eval('.el-dialog .el-form-item__label', els => els.map(e => e.innerText.trim()));
}
async function readField(page, f) {
  const item = itemOf(page, f.label);
  if (f.type === 'textarea') return (await item.locator('textarea').first().inputValue()).trim();
  return (await item.locator('input').first().inputValue()).trim();
}

(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const ctx = await browser.newContext({ viewport: { width: 1680, height: 1200 }, locale: 'zh-CN' });
  const page = await ctx.newPage();
  const stamp = 'R4C' + Date.now();
  const projectName = 'R2批次4C实测-' + stamp;
  R.projectName = projectName;

  // ===================== 登录 =====================
  await page.goto(BASE + '/login', { waitUntil: 'networkidle', timeout: 30000 });
  await wait(800);
  await page.fill('input[placeholder="请输入账号..."]', 'admin_citms');
  await page.fill('input[placeholder="请输入密码..."]', 'admin123');
  const hasCaptcha = await page.$('input[placeholder="请输入验证码..."]');
  if (hasCaptcha) await page.fill('input[placeholder="请输入验证码..."]', '1234');
  await page.click('button:has-text("登 录")');
  await wait(4500);
  R.afterLoginUrl = page.url();

  // ===================== 打开新增弹窗，检查 8 个 label =====================
  await page.goto(BASE + '/citms/invest/report', { waitUntil: 'networkidle', timeout: 20000 });
  await wait(2500);
  await page.click('button:has-text("新增")');
  await wait(1200);

  const labels = await dialogLabels(page);
  R.dialogLabelCount = labels.length;
  R.newFieldsPresent = {};
  for (const f of FIELDS) R.newFieldsPresent[f.label] = labels.includes(f.label);

  // ===================== 录入：必填 + 8 新字段 =====================
  await itemOf(page, '项目名称').locator('input').first().fill(projectName);
  await itemOf(page, '所在街道').locator('input').first().fill('实测街道');
  await itemOf(page, '财务负责人').locator('input').first().fill('实测财务');
  await itemOf(page, '财务电话').locator('input').first().fill('021-12345678');
  await itemOf(page, '总承包负责人').locator('input').first().fill('实测总包负责人');
  await itemOf(page, '形象进度').locator('input').first().fill('10%');
  // 项目状态（el-select 必须点外层，内层 input 会被 placeholder 遮挡）
  const stItem = itemOf(page, '项目状态');
  await stItem.locator('.el-select').click();
  await wait(700);
  await page.click('.el-select-dropdown__item:visible >> nth=0');
  await wait(400);

  R.fillErrors = [];
  for (const f of FIELDS) {
    try {
      const item = itemOf(page, f.label);
      const target = f.type === 'textarea' ? item.locator('textarea').first() : item.locator('input').first();
      await target.fill(f.value);
    } catch (e) {
      R.fillErrors.push(f.label + ': ' + e.message.slice(0, 80));
    }
  }
  R.filledValuesBeforeSave = {};
  for (const f of FIELDS) R.filledValuesBeforeSave[f.label] = await readField(page, f).catch(e => 'ERR');
  await page.screenshot({ path: path.join(SHOTS, '1-dialog-filled.png'), fullPage: true });

  // ===================== 保存 =====================
  await page.click('.el-dialog button:has-text("确定")');
  await wait(4000);
  R.toast = await page.$$eval('.el-message', els => els.map(e => e.innerText.trim())).catch(() => []);
  R.dialogTitleAfterSave = await page.$$eval('.el-dialog__title', els => els.map(e => e.innerText.trim()));
  // 保存成功后仍处编辑态（P2-2 行为），此时 8 字段应保持原值
  R.valuesAfterSave = {};
  for (const f of FIELDS) R.valuesAfterSave[f.label] = await readField(page, f).catch(e => 'ERR');
  await page.screenshot({ path: path.join(SHOTS, '2-after-save.png'), fullPage: true });

  // ===================== 关闭 → 查询 → 重新打开编辑，读回显 =====================
  await page.keyboard.press('Escape');
  await wait(1200);
  try { await page.click('.el-dialog__headerbtn'); } catch (e) {}
  await wait(1200);
  // 搜索区「项目名称」输入框 placeholder 是「请输入」，须按 label 定位
  const qItem = page.locator('.search-card .el-form-item').filter({ hasText: '项目名称' }).first();
  await qItem.locator('input').first().fill(projectName);
  await page.click('button:has-text("查询")');
  await wait(2500);
  R.searchRowCount = await page.$$eval('.el-table__body tbody tr', els => els.length);
  await page.locator('.el-table__body tbody tr').first().locator('button:has-text("编辑")').click();
  await wait(3500);
  R.valuesAfterReopen = {};
  for (const f of FIELDS) R.valuesAfterReopen[f.label] = await readField(page, f).catch(e => 'ERR');
  await page.screenshot({ path: path.join(SHOTS, '3-edit-readback.png'), fullPage: true });

  // ===================== 判定 =====================
  const norm = s => String(s == null ? '' : s).replace(/,/g, '');
  R.verdict = {};
  for (const f of FIELDS) {
    const got = norm(R.valuesAfterReopen[f.label]);
    const want = norm(f.value);
    // 金额控件会补两位小数
    const ok = got === want || parseFloat(got) === parseFloat(want);
    R.verdict[f.label] = ok ? 'PASS' : `FAIL(want=${want} got=${got})`;
  }
  R.passCount = Object.values(R.verdict).filter(v => v === 'PASS').length;
  R.allPass = R.passCount === FIELDS.length;

  fs.writeFileSync(path.join(__dirname, 'ui_walk_r4_4.json'), JSON.stringify(R, null, 2), 'utf8');
  await browser.close();
  console.log(JSON.stringify(R, null, 2));
  console.log('\nDONE');
})().catch(e => { console.error('ERR', e.message); process.exit(1); });
