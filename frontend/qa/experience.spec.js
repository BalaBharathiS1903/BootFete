import { test, expect } from '@playwright/test';

test.beforeEach(async ({ page }) => {
  await page.route(url => url.pathname.startsWith('/api/'), route => route.abort());
});

test('mobile navigation leaves content in place and Escape returns focus', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 800 });
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await page.goto('/login');
  const menu = page.getByRole('button', { name: 'Toggle Menu' });
  const main = page.getByRole('main');
  const before = await main.boundingBox();
  await menu.click();
  await expect(menu).toHaveAttribute('aria-expanded', 'true');
  expect((await main.boundingBox()).y).toBe(before.y);
  await page.keyboard.press('Tab');
  await expect(page.locator('#mobile-navigation a').first()).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(menu).toBeFocused();
  await expect(menu).toHaveAttribute('aria-expanded', 'false');
  await expect(main).toHaveCSS('animation-name', 'none');
  await expect(page.locator('html')).toHaveCSS('scroll-behavior', 'auto');
  await menu.click();
  await page.locator('#mobile-navigation').getByText('Check Status').click();
  await expect(page.locator('#status-email')).toBeVisible();
});

test('sign-in focuses the code, validates it and accepts formatted paste', async ({ page }) => {
  await page.route('**/api/auth/otp', route => route.fulfill({ json: { message: 'Code sent' } }));
  await page.route('**/api/auth/login', route => route.fulfill({ status: 401, json: { error: 'Code expired' } }));
  await page.goto('/login');
  await page.locator('#login-username').fill('student');
  await page.getByRole('button', { name: 'Send OTP' }).click();
  const otp = page.locator('#login-otp');
  await expect(otp).toBeFocused();
  await otp.fill('123');
  await otp.press('Enter');
  await expect(otp).toHaveAccessibleDescription(/six digits/);
  await otp.fill('123 456');
  await expect(otp).toHaveValue('123456');
  await otp.press('Enter');
  await expect(page.getByRole('alert')).toHaveText('Code expired');
});

test('a late sign-in saves the session without overriding the next page', async ({ page }) => {
  let release;
  const wait = new Promise(resolve => { release = resolve; });
  await page.route('**/api/auth/login', async route => {
    await wait;
    return route.fulfill({ json: { token: 'test-session', role: 'STUDENT', userId: 1 } });
  });
  await page.goto('/login');
  await page.locator('#login-username').fill('student');
  await page.locator('#login-otp').fill('123456');
  await page.getByRole('button', { name: 'Verify & sign in' }).click();
  await expect(page.getByRole('button', { name: 'Verifying code…' })).toBeDisabled();
  await page.locator('header').getByRole('link', { name: 'Check Status' }).click();
  await expect(page.locator('#status-email')).toBeVisible();
  release();
  await expect.poll(() => page.evaluate(() => localStorage.getItem('bootfete_token'))).toBe('test-session');
  await expect(page).toHaveURL(/\/status$/);
});

test('retry keeps entered details, selection unlocks submit at phone and desktop widths', async ({ page }) => {
  let failed = true;
  const event = { id: 1, title: 'Debugging', eventType: 'INDIVIDUAL', isOpen: true, rounds: [] };
  await page.route('**/api/public/events', route => failed
    ? route.fulfill({ status: 503, json: {} })
    : route.fulfill({ json: [event] }));
  await page.route('**/api/public/events/1/form', route => route.fulfill({ json: { fields: [] } }));
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto('/register');
  const submit = page.getByRole('button', { name: 'Submit registration' });
  await expect(submit).toBeDisabled();
  await page.locator('#reg-name').fill('Test Student');
  await expect(page.getByRole('button', { name: 'Try Again' })).toBeVisible();
  failed = false;
  await page.getByRole('button', { name: 'Try Again' }).click();
  const choice = page.getByRole('button', { name: /Debugging/ });
  await choice.click();
  await expect(choice).toHaveAttribute('aria-pressed', 'true');
  await expect(submit).toBeEnabled();
  await expect(page.locator('#reg-name')).toHaveValue('Test Student');
  for (const width of [360, 768, 1440]) {
    await page.setViewportSize({ width, height: 800 });
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    await expect(page.locator('a button')).toHaveCount(0);
  }
});

test('pending lookups do not block navigation or retain an earlier result after failure', async ({ page }) => {
  let calls = 0;
  let release;
  const wait = new Promise(resolve => { release = resolve; });
  await page.route('**/api/public/registrations/history', async route => {
    if (++calls === 1) {
      await wait;
      return route.fulfill({ json: [] });
    }
    return route.fulfill({ status: 503, json: { error: 'Lookup unavailable' } });
  });
  await page.goto('/status');
  await page.locator('#status-email').fill('student@example.test');
  await page.locator('#status-roll').fill('TEST01');
  const submit = page.getByRole('button', { name: 'Check Status' });
  await submit.click();
  await expect(page.getByRole('status').filter({ hasText: 'Looking up' })).toBeVisible();
  await expect(page.locator('.request-progress')).toBeVisible();
  await page.locator('header').getByText('Events', { exact: true }).click({ trial: true });
  release();
  const empty = page.getByText('No Matching Registrations');
  await expect(empty).toBeVisible();
  await submit.click();
  await expect(page.getByRole('alert')).toHaveText('Lookup unavailable');
  await expect(empty).toHaveCount(0);
});
