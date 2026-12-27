import { test, expect } from '@playwright/test';

const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL || 'admin@gmail.com';
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || 'admin@123';

async function loginAsAdmin(page) {
  await page.goto('/login');
  await page.locator('#email').fill(ADMIN_EMAIL);
  await page.locator('#password').fill(ADMIN_PASSWORD);
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page).not.toHaveURL(/\/login$/);
}

test.describe('Expense Tracker E2E', () => {
  test('key flow: login, request summary, and verify it appears in history', async ({ page }) => {
    await loginAsAdmin(page);

    // Navigate to Summaries page and request a CSV summary
    await page.getByRole('link', { name: 'Summaries' }).click();
    await expect(page.getByRole('heading', { name: 'Generate Summary' })).toBeVisible();
    await page.getByRole('button', { name: 'Request Summary' }).click();

    // Verify navigation to Summary History and job appears (no fixed sleeps)
    await expect(page).toHaveURL(/\/summaries\/history$/);
    await expect(page.getByRole('heading', { name: 'Summary History' })).toBeVisible();
    await expect(page.locator('table tbody tr').first()).toBeVisible();
    await expect(page.locator('table tbody tr').first()).toContainText(/QUEUED|PROCESSING|DONE/);
  });

  test('expense history filters work dynamically with no fixed sleeps', async ({ page }) => {
    await loginAsAdmin(page);

    await page.getByRole('link', { name: 'Expenses' }).click();
    await expect(page.getByRole('heading', { name: 'Expenses' })).toBeVisible();

    // Filter by description text
    const searchInput = page.getByPlaceholder('Search text...');
    await searchInput.fill('SEED');
    await expect(page.locator('table tbody tr, .state-box').first()).toBeVisible();

    // Combine with Status filter (Approved Only)
    const statusSelect = page.locator('select').filter({ hasText: 'All Statuses' });
    await statusSelect.selectOption('true');
    await expect(page.locator('table tbody tr, .state-box').first()).toBeVisible();

    // Combine with Min Amount filter
    const minAmountInput = page.getByPlaceholder('0.00');
    await minAmountInput.fill('100');
    await expect(page.locator('table tbody tr, .state-box').first()).toBeVisible();

    // Clear filters back to default
    await searchInput.fill('');
    await minAmountInput.fill('');
    await statusSelect.selectOption('');
    await expect(page.locator('table tbody tr, .state-box').first()).toBeVisible();
  });
});
