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
  await page.route('**/api/auth/send-otp', route => route.fulfill({ json: { message: 'Code sent' } }));
  await page.route('**/api/auth/verify-otp', route => route.fulfill({ status: 401, json: { error: 'Invalid code' } }));
  await page.goto('/login');
  await expect(page.locator('#login-otp')).toHaveCount(0);
  await page.locator('#login-username').fill('invalid@');
  await page.keyboard.press('Enter');
  await expect(page.getByRole('alert')).toHaveText('Enter a valid email address or User ID.');
  await page.locator('#login-username').fill('student@example.test');
  await page.getByRole('button', { name: 'Send OTP', exact: true }).click();
  const otp = page.locator('#login-otp');
  await expect(otp).toBeFocused();
  await expect(page.locator('#login-username')).toHaveCount(0);
  await expect(page.locator('[data-slot=input-otp-group]')).toHaveCount(2);
  await expect(page.locator('[data-slot=input-otp-slot]')).toHaveCount(6);
  await expect(page.getByText(/s\*{4}@example.test/)).toBeVisible();
  await otp.fill('123');
  await expect(page.getByRole('button', { name: 'Verify', exact: true })).toBeDisabled();
  await otp.fill('');
  await otp.evaluate(input => {
    const clipboardData = new DataTransfer();
    clipboardData.setData('text/plain', '123- 456');
    input.dispatchEvent(new ClipboardEvent('paste', { clipboardData, bubbles: true, cancelable: true }));
  });
  await expect(page.getByRole('alert')).toHaveText('Invalid code. Please try again.');
  await expect(otp).toHaveValue('');
  await page.getByText('Change email').click();
  await expect(page.locator('#login-username')).toBeFocused();
});

test('OTP handles expiry, cooldown, lockout and network errors at 360px', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 800 });
  await page.emulateMedia({ colorScheme: 'dark', reducedMotion: 'reduce' });
  await page.clock.install();
  let sends = 0;
  let status = 410;
  await page.route('**/api/auth/send-otp', route => {
    sends++;
    return sends === 1 ? route.abort() : route.fulfill({ json: {} });
  });
  await page.route('**/api/auth/verify-otp', route => route.fulfill({ status, json: {} }));
  await page.goto('/login');
  await page.locator('#login-username').fill('student@example.test');
  const send = page.getByRole('button', { name: 'Send OTP', exact: true });
  await send.click();
  await expect(page.getByRole('alert')).toContainText('Check your connection');
  await send.click();
  const otp = page.locator('#login-otp');
  await expect(otp).toBeFocused();
  await expect(page.getByRole('link', { name: /Resend in/ })).toBeDisabled();
  await otp.fill('123456');
  await expect(page.getByRole('alert')).toContainText('expired');
  await expect(otp).toHaveAttribute('aria-describedby', /code-error/);
  await page.clock.fastForward(31000);
  await page.getByRole('link', { name: 'Resend', exact: true }).click();
  await expect(page.getByRole('link', { name: /Resend in/ })).toBeDisabled();
  expect(sends).toBe(3);
  status = 429;
  await otp.fill('234567');
  await expect(page.getByRole('alert')).toContainText('15 minutes');
  await expect(otp).toHaveValue('');
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(360);
});

test('User ID sign-in uses the existing login endpoints without revealing an address', async ({ page }) => {
  await page.route('**/api/auth/otp', route => {
    expect(route.request().postDataJSON()).toEqual({ username: 'user_2027' });
    return route.fulfill({ json: {} });
  });
  await page.route('**/api/auth/login', route => {
    expect(route.request().postDataJSON()).toEqual({ username: 'user_2027', otp: '123456' });
    return route.fulfill({ status: 401, json: {} });
  });
  await page.goto('/login');
  await page.getByLabel('Email or User ID').fill('user_2027');
  await page.keyboard.press('Enter');
  await expect(page.getByText('We sent a 6-digit code to your registered email.')).toBeVisible();
  await page.getByLabel('Verify your sign-in').fill('123456');
  await expect(page.getByRole('alert')).toHaveText('Invalid code. Please try again.');
  await expect(page.locator('#login-otp')).toHaveValue('');
});

test('a late sign-in saves the session without overriding the next page', async ({ page }) => {
  let release;
  const wait = new Promise(resolve => { release = resolve; });
  await page.route('**/api/auth/verify-otp', async route => {
    await wait;
    return route.fulfill({ json: { token: 'test-session', role: 'STUDENT', userId: 1 } });
  });
  await page.goto('/login');
  await page.locator('#login-username').fill('student@example.test');
  await page.route('**/api/auth/send-otp', route => route.fulfill({ json: {} }));
  await page.getByRole('button', { name: 'Send OTP', exact: true }).click();
  await page.locator('#login-otp').fill('123456');
  await expect(page.getByRole('button', { name: 'Verifying...' })).toBeDisabled();
  await page.locator('header').getByRole('link', { name: 'Check Status' }).click();
  await expect(page.locator('#status-email')).toBeVisible();
  release();
  await expect.poll(() => page.evaluate(() => localStorage.getItem('bootfete_token'))).toBe('test-session');
  await expect(page).toHaveURL(/\/status$/);
});

test('retry loads department registration, selection unlocks submit at phone and desktop widths', async ({ page }) => {
  let failed = true;
  const event = { id: 1, title: 'Debugging - BUGQUEST', eventType: 'INDIVIDUAL', isOpen: true, rounds: [] };
  await page.route('**/api/public/events', route => failed
    ? route.fulfill({ status: 503, json: {} })
    : route.fulfill({ json: [event] }));
  await page.route('**/api/public/events/1/form', route => route.fulfill({ json: { fields: [] } }));
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto('/register');
  await expect(page.getByRole('button', { name: 'Try Again' })).toBeVisible();
  failed = false;
  await page.getByRole('button', { name: 'Try Again' }).click();
  const submit = page.getByRole('button', { name: 'Review registration' });
  await expect(submit).toBeDisabled();
  await page.getByLabel('College Name').selectOption('Bishop Heber College');
  await page.getByRole('combobox', { name: 'Shift', exact: true }).selectOption('Shift II');
  await page.getByLabel('Full name').fill('Test Student');
  const choice = page.getByRole('checkbox', { name: /Debugging/ });
  await choice.click();
  await expect(choice).toBeChecked();
  await expect(submit).toBeEnabled();
  await expect(page.getByLabel('Full name')).toHaveValue('Test Student');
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

test('the event wordmark fits the home page and form headers at phone and desktop widths', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'BOOTFETE2K27', exact: true })).toBeVisible();
  await expect(page.locator('.fest-brand .event-wordmark')).toHaveText('BOOTFETE2K27');
  await page.evaluate(() => document.fonts.ready);
  await expect(page.locator('#fest-title .event-wordmark')).toHaveCSS('font-family', /Anton/);
  for (const width of [320, 390, 768, 1024, 1440]) {
    await page.setViewportSize({ width, height: 880 });
    const name = await page.locator('#fest-title .event-wordmark').boundingBox();
    const brand = await page.locator('.fest-brand').boundingBox();
    const register = await page.locator('.fest-nav .fest-btn').boundingBox();
    expect(name.x).toBeGreaterThanOrEqual(0);
    const art = await page.locator('.fest-art').boundingBox();
    expect(name.x + name.width).toBeLessThanOrEqual(width > 740 ? art.x : width);
    expect(brand.x + brand.width).toBeLessThanOrEqual(register.x);
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  await page.goto('/login');
  await expect(page.locator('#login-username')).toHaveCSS('font-family', /Inter/);
  await expect(page.locator('main h1')).toHaveCSS('font-family', /Plus Jakarta Sans/);
  await expect(page.locator('header .event-wordmark')).toHaveText('BOOTFETE2K27');
});
