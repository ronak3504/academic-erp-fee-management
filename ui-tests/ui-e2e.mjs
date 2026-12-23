// Browser end-to-end test of the Fee Management UI.
// Requires: backend on :8080, frontend dev server on :5173, a freshly loaded sample database
// (database/01_schema.sql + 02_sample_data.sql) and Chrome, Edge or Chromium installed.
// The browser is found automatically; set CHROME_PATH to use a specific one.
// Run: cd ui-tests && npm install && npm test   (screenshots are written to ui-tests/shots/)
// Exits with code 1 if any check fails.
import { existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { chromium } from 'playwright-core';

const BASE = 'http://127.0.0.1:5173';
const SHOTS = fileURLToPath(new URL('./shots/', import.meta.url));
const results = [];
const check = (name, cond, extra = '') => { results.push(`${cond ? 'PASS' : 'FAIL'}  ${name}${extra ? '  — ' + extra : ''}`); };

async function launchBrowser() {
  const chromiumPath = ['/usr/bin/chromium', '/usr/bin/chromium-browser', '/snap/bin/chromium',
    '/Applications/Chromium.app/Contents/MacOS/Chromium'].find(existsSync);
  const options = process.env.CHROME_PATH
    ? [{ executablePath: process.env.CHROME_PATH }]
    : [{ channel: 'chrome' }, ...(chromiumPath ? [{ executablePath: chromiumPath }] : []), { channel: 'msedge' }];
  const errors = [];
  for (const option of options) {
    try { return await chromium.launch({ ...option, headless: true }); }
    catch (e) { errors.push(e.message.split('\n')[0]); }
  }
  throw new Error(`No Chrome, Chromium or Edge could be started. Set CHROME_PATH.\n${errors.join('\n')}`);
}
const browser = await launchBrowser();
const page = await browser.newPage({ viewport: { width: 1400, height: 900 } });
const consoleErrors = [];
page.on('console', (m) => { if (m.type() === 'error' && !/status of 40[139]/.test(m.text())) consoleErrors.push(m.text()); });
page.on('pageerror', (e) => consoleErrors.push(String(e)));
const shot = (n) => page.screenshot({ path: SHOTS + n + '.png', fullPage: true });
const toastText = async () => (await page.locator('.erp-toast').last().textContent({ timeout: 5000 }));
const rows = () => page.locator('.fee-table tbody tr').count();

try {
  // 1. protected route redirects to login
  await page.goto(BASE + '/fees');
  await page.waitForURL('**/login');
  check('Unauthenticated user redirected to /login', page.url().endsWith('/login'));

  // 2. client validation + non-accounts rejected
  await page.click('button[type=submit]');
  check('Login form validation', await page.locator('.invalid-feedback:visible').count() === 2);
  await page.fill('#email', 'ramesh.iyer@erp.local');
  await page.fill('#password', 'Faculty@123');
  await page.click('button[type=submit]');
  const alert = await page.locator('.alert-danger').textContent();
  check('Non-accounts employee rejected', /only Accounts department/.test(alert), alert.trim());
  await shot('01-login-rejected');
  await page.fill('#password', 'wrong');
  await page.click('button[type=submit]');
  await page.waitForFunction(() => document.querySelector('.alert-danger')?.textContent.includes('Invalid email'));
  check('Wrong password rejected', true);

  // 3. accounts login -> dashboard
  await page.fill('#email', 'suresh.kumar@erp.local');
  await page.fill('#password', 'Accounts@123');
  await page.click('button[type=submit]');
  await page.waitForURL('**/fees');          // returns to the page originally requested
  check('After login user returns to originally requested page', page.url().endsWith('/fees'));
  await page.click('.erp-nav-link:has-text("Dashboard")');
  await page.locator('.stat-value').first().waitFor();
  const records0 = Number(await page.locator('.stat-value').first().textContent());
  check('Accounts employee reaches dashboard', true, `fee records shown: ${records0}`);
  await shot('02-dashboard');

  // 4. individual student fee
  await page.click('text=Add Fee');
  await page.waitForURL('**/fees/new');
  await page.fill('input[aria-label="Search students"]', 'Meera');
  await page.selectOption('select[aria-label="Student"]', { index: 0 });
  const sel = await page.locator('.selected-student').textContent();
  check('Selected student shows name/roll/domain', sel.includes('Meera Joshi') && sel.includes('ME2025004') && sel.includes('M.Tech ECE'));
  await page.fill('#fee-amount', '-50');
  await page.click('button:has-text("Save fee")');
  check('Invalid amount blocked in form', (await page.locator('.invalid-feedback:visible').allTextContents()).some((t) => /greater than 0|positive number/.test(t)));
  await page.selectOption('#fee-category', 'TRANSPORT');
  await page.fill('#fee-description', 'Campus Bus Pass 2025-26');
  await page.fill('#fee-amount', '6500');
  await page.click('button:has-text("Save fee")');
  const t1 = await toastText();
  check('Individual fee saved', /added to Meera Joshi/.test(t1), t1.trim());
  await shot('03-add-individual');
  // duplicate
  await page.selectOption('#fee-category', 'TRANSPORT');
  await page.fill('#fee-description', 'campus bus pass 2025-26');
  await page.fill('#fee-amount', '6500');
  await page.click('button:has-text("Save fee")');
  await page.waitForFunction(() => [...document.querySelectorAll('.erp-toast')].some((t) => t.textContent.includes('Duplicate')));
  check('Duplicate individual fee rejected in UI', true);

  // 5. domain-wide fee
  await page.click('button:has-text("Entire domain")');
  await page.selectOption('select[aria-label="Domain"]', { label: 'M.Sc Digital Society (0 students)' });
  await page.selectOption('#fee-category', 'LIBRARY');
  await page.fill('#fee-description', 'Library Membership 2025-26');
  await page.fill('#fee-amount', '1500');
  await page.click('button:has-text("Review & apply")');
  check('Domain with no students blocked', (await page.locator('.invalid-feedback:visible').first().textContent()).includes('has no students'));
  await page.selectOption('select[aria-label="Domain"]', { label: 'iM.Tech ECE (5 students)' });
  await page.click('button:has-text("Review & apply")');
  await page.locator('.modal-content').waitFor();
  const modal = await page.locator('.modal-content').textContent();
  check('Domain confirmation dialog shows count & total', modal.includes('5 students') && modal.includes('7,500'));
  await shot('04-domain-confirm');
  await page.click('.modal-footer button:has-text("Apply fee")');
  await page.locator('.alert-success').waitFor();
  const res = await page.locator('.alert-success').textContent();
  check('Domain fee created for all 5 students', res.includes('Created 5 fee records for iM.Tech ECE'), res.trim());
  await shot('05-domain-result');
  // duplicate domain request
  await page.selectOption('select[aria-label="Domain"]', { label: 'iM.Tech ECE (5 students)' });
  await page.selectOption('#fee-category', 'LIBRARY');
  await page.fill('#fee-description', 'Library Membership 2025-26');
  await page.fill('#fee-amount', '1500');
  await page.click('button:has-text("Review & apply")');
  await page.click('.modal-footer button:has-text("Apply fee")');
  await page.locator('.alert-warning').waitFor();
  check('Duplicate domain fee rejected with student list', (await page.locator('.alert-warning').textContent()).includes('IME2025001'));
  await shot('06-domain-duplicate');

  // 6-9. records, search, filter
  await page.goto(BASE + '/fees');
  await page.locator('.fee-table tbody tr').first().waitFor();
  const all = await page.locator('.fee-table tfoot').textContent();
  check('Fee records list loads', /\d+ records/.test(all), all.trim());
  await page.fill('#f-name', 'aarav');
  await page.waitForURL(/studentName=aarav/);
  await page.waitForTimeout(400);
  const names = await page.locator('.fee-table tbody tr td:first-child').allTextContents();
  check('Search by student name', names.length > 0 && names.every((n) => n.includes('Aarav')), `${names.length} rows`);
  await page.click('button:has-text("Clear")');
  await page.fill('#f-roll', 'IME2025003');
  await page.waitForURL(/rollNumber=IME2025003/);
  await page.waitForTimeout(400);
  const rolls = await page.locator('.fee-table tbody tr td:nth-child(2)').allTextContents();
  check('Search by roll number', rolls.length === 1 && rolls[0] === 'IME2025003', `${rolls.length} rows`);
  await page.click('button:has-text("Clear")');
  await page.selectOption('#f-domain', { label: 'M.Tech CSE' });
  await page.waitForURL(/domainId=1/);
  await page.waitForTimeout(400);
  const doms = await page.locator('.fee-table tbody tr td:nth-child(3)').allTextContents();
  check('Filter by domain', doms.length === 7 && doms.every((d) => d === 'M.Tech CSE'), `${doms.length} rows`);
  await page.selectOption('#f-cat', 'TUITION');
  await page.waitForURL(/category=TUITION/);
  await shot('07-records-filtered');
  await page.click('button:has-text("Clear")');

  // view individual student's fees
  await page.fill('#f-roll', 'MT2025002');
  await page.waitForURL(/rollNumber=MT2025002/); await page.waitForTimeout(400);
  await page.locator('.fee-table tbody tr td:first-child a').first().click();
  await page.waitForURL(/students\/2\/fees/);
  await page.locator('.fee-table tbody tr').first().waitFor();
  check('Student fee view', (await rows()) === 2 && (await page.textContent('.card')).includes('Ishita Rao'));
  await shot('08-student-fees');

  // 10. edit
  await page.locator('a[title="Edit"]').first().click();
  await page.waitForURL(/\/fees\/\d+\/edit/);
  await page.locator('#fee-amount').waitFor();
  await page.fill('#fee-amount', '28000');
  await page.fill('#fee-description', 'Hostel Room Rent Semester 1 2025-26 (revised)');
  await shot('09-edit');
  await page.click('button:has-text("Save changes")');
  const t2 = await toastText();
  check('Edit saved', /Updated fee for Ishita Rao/.test(t2), t2.trim());
  await page.waitForURL(/students\/2\/fees/);
  await page.waitForFunction(() => document.body.textContent.includes('(revised)'));
  check('Edited values shown', (await page.textContent('.fee-table')).includes('28,000'));

  // 11. delete with confirmation
  const before = await rows();
  await page.locator('button[title="Delete"]').first().click();
  await page.locator('.modal-content').waitFor();
  check('Delete confirmation dialog shown', (await page.textContent('.modal-content')).includes('only this one'));
  await shot('10-delete-confirm');
  await page.click('.modal-footer button:has-text("Cancel")');
  check('Cancel keeps record', (await rows()) === before);
  await page.locator('button[title="Delete"]').first().click();
  await page.click('.modal-footer button:has-text("Delete")');
  await page.waitForFunction(() => [...document.querySelectorAll('.erp-toast')].some((t) => t.textContent.includes('Deleted')));
  await page.waitForFunction((n) => document.querySelectorAll('.fee-table tbody tr').length === n, before - 1);   // refetched
  check('Record deleted', (await rows()) === before - 1, `${before} -> ${await rows()} rows`);

  // responsive check
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto(BASE + '/dashboard');
  await page.locator('.stat-value').first().waitFor();
  await shot('11-mobile-dashboard');
  check('Sidebar hidden on mobile', !(await page.locator('.erp-sidebar').isVisible()) || (await page.locator('.erp-sidebar').boundingBox()).x < 0);

  // logout
  await page.setViewportSize({ width: 1400, height: 900 });
  await page.click('button:has-text("Logout")');
  await page.waitForURL('**/login');
  await page.goto(BASE + '/dashboard');
  await page.waitForURL('**/login');
  check('Logout clears session', true);
} catch (e) {
  check('UNEXPECTED ERROR', false, e.message.split('\n')[0]);
  await shot('error').catch(() => {});
}
check('No browser console errors', consoleErrors.length === 0, consoleErrors.slice(0, 3).join(' | '));
console.log(results.join('\n'));
await browser.close();
const failed = results.filter((r) => r.startsWith('FAIL')).length;
console.log(`\n${results.length - failed} passed, ${failed} failed`);
process.exitCode = failed ? 1 : 0;
