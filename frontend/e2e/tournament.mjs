// Run only against a disposable, locally seeded staging database. Each run publishes a test event.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { chromium } from 'playwright';

const web = new URL(process.env.E2E_WEB_URL).origin;
const api = new URL(process.env.E2E_API_URL).origin;
for (const origin of [web, api]) {
  assert.ok(['localhost', '127.0.0.1'].includes(new URL(origin).hostname), 'Only local servers are allowed');
}
assert.ok(process.env.E2E_PASSWORD, 'Set E2E_PASSWORD to the local staging fixture password');
const button = (page, name) => page.getByRole('button', { name }).last();

async function submit(page, name, path, method = 'POST') {
  const [response] = await Promise.all([
    page.waitForResponse(r => r.url() === api + '/api' + path && r.request().method() === method),
    button(page, name).click(),
  ]);
  assert.ok(response.ok(), method + ' ' + path + ' returned ' + response.status());
  return response.json();
}

test('publish a tournament, register a team and player, and retain the event roster', async t => {
  const browser = await chromium.launch({ channel: 'chrome' });
  t.after(() => browser.close());
  const errors = [];
  const year = new Date().getFullYear() + 1;
  const title = 'QA Cup ' + Date.now();
  const dates = [year + '-07-16', year + '-07-18', year + '-07-15'];
  let checkout;
  async function signIn(user, mobile = false) {
    const page = await browser.newPage({
      viewport: mobile ? { width: 390, height: 844 } : { width: 1440, height: 995 },
      isMobile: mobile, hasTouch: mobile, serviceWorkers: 'block',
    });
    page.setDefaultTimeout(15000);
    page.on('pageerror', error => errors.push(error.message));
    page.on('console', msg => {
      if (msg.text().includes('Expected static flag was missing')) errors.push(msg.text());
    });
    let attempts = 0;
    await page.route('**/*', route => {
      const request = route.request();
      const url = new URL(request.url());
      if (![web, api].includes(url.origin)) return route.abort();
      if (url.pathname === '/api/auth/login' && request.method() === 'POST') attempts++;
      // Never start a real checkout. Inspect the payload and exercise the redirect locally.
      if (url.pathname.startsWith('/api/payments/checkout/') && request.method() === 'POST') {
        assert.equal(url.pathname, '/api/payments/checkout/team-entry');
        checkout = request.postDataJSON();
        return route.fulfill({
          status: 201, headers: { 'Access-Control-Allow-Origin': web },
          json: { sessionId: 'local', url: web + '/?simulated=1' },
        });
      }
      return route.continue();
    });
    await page.addInitScript(() => {
      localStorage.setItem('dtached-lang', 'en');
      localStorage.setItem('dtached-lang-chosen', 'true');
    });
    await page.goto(web + '/login');
    await page.locator('form input[type=email]').fill(user + '@dtached.com');
    await page.locator('form input[type=password]').fill(process.env.E2E_PASSWORD);
    await page.locator('form button[type=submit]').click();
    await page.waitForURL(web + '/dashboard');
    assert.equal(attempts, 1, 'One password submission must create just one session');
    return page;
  }

  const admin = await signIn('admin');
  await button(admin, /^People$/i).waitFor();
  await button(admin, /^Events$/i).click();
  await button(admin, /^New Event$/i).click();
  await admin.getByPlaceholder('Event Name', { exact: true }).fill(title);
  await admin.getByPlaceholder('Venue / Location').fill('Indoor Field');
  await admin.getByPlaceholder('City', { exact: true }).fill('Montreal');
  for (const [index, date] of dates.entries()) await admin.locator('input[type=date]').nth(index).fill(date);
  const { id } = await submit(admin, /^Create Event$/i, '/events');
  const eventPath = '/events/' + id;
  await button(admin, new RegExp(title)).click();
  await submit(admin, /^Publish$/i, eventPath, 'PUT');

  // Create options through the admin API. Their IDs need not match any team roster ID.
  const token = await admin.evaluate(() => localStorage.getItem('dtached_token'));
  async function add(path, data) {
    const response = await admin.request.post(api + '/api' + eventPath + path, {
      data, headers: { Authorization: 'Bearer ' + token }, maxRedirects: 0,
    });
    assert.ok(response.ok(), 'Unable to add ' + path + ' to the local event');
    return response.json();
  }
  const division = await add('/divisions', { name: '16U', format: '7v7' });
  await add('/packages', { name: 'Test entry', scope: 'TEAM', price: 50, isDefault: true });
  await admin.close();

  const coach = await signIn('coach.carter');
  await button(coach, /^Approvals$/i).waitFor();
  await button(coach, /^Events$/i).click();
  const card = coach.locator('div').filter({ has: coach.getByRole('heading', { name: title }) })
    .filter({ has: coach.getByRole('button', { name: /^(Register Team|View Details)$/i }) }).last();
  await button(card, /^Register Team$/i).click();
  await button(coach, /16U/i).click();
  const next = () => button(coach, /^Continue$/i).click();
  await next();
  await next();
  await button(coach, /Test entry/i).click();
  await next();
  await button(coach, /^Select All$/i).click();
  const count = await coach.locator('input[type=checkbox]:checked').count();
  assert.ok(count > 0, 'The seeded 16U team must have eligible players');
  await next();
  const registration = await submit(coach, /^Confirm Registration$/i, eventPath + '/register');
  assert.equal(registration.divisionId, division.id);
  assert.equal(registration.divisionName, '16U');
  assert.equal(registration.assignedPlayerIds.length, count);
  await button(coach, /Edit Event Roster/i).click();
  await next();
  await next();
  await next();
  await button(coach, /^Deselect All$/i).waitFor();
  assert.equal(await coach.locator('input[type=checkbox]:checked').count(), count);
  await next();
  const updated = await submit(coach, /^Update Registration$/i, eventPath + '/register', 'PUT');
  assert.deepEqual(updated.assignedPlayerIds, registration.assignedPlayerIds);
  await button(coach, /^Done$/i).click();
  await button(card, /^View Details$/i).click();
  await button(coach, /^Pay Team Entry/i).click();
  await coach.waitForURL(web + '/?simulated=1');
  assert.deepEqual(checkout, { teamId: registration.teamId, eventRegistrationId: registration.id });
  await coach.close();

  const player = await signIn('player.james', true);
  await player.getByText(/Jaylen James/i).first().waitFor();
  await player.goto(web + '/events');
  await player.getByText(title, { exact: true }).first().click();
  await button(player, /^Register Now/i).click();
  const intent = await submit(player, /^Declare Intent/i, eventPath + '/register/player');
  assert.equal(intent.eventId, id);
  assert.deepEqual(errors, []);
});
