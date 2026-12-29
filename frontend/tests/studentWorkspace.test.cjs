const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const { createServer } = require('node:http');
const { once } = require('node:events');
const next = require('next');

let browser, app, server, baseURL;
before(async () => {
  process.env.BACKEND_INTERNAL_URL = 'http://127.0.0.1:1';
  app = next({ dev: false });
  await app.prepare();
  server = createServer(app.getRequestHandler()).listen(0, '127.0.0.1');
  await once(server, 'listening');
  baseURL = `http://127.0.0.1:${server.address().port}`;
  browser = await chromium.launch({ channel: process.env.PLAYWRIGHT_CHANNEL || 'chrome' });
});
after(async () => {
  await browser?.close();
  server?.close();
  await app?.close();
});

const code = 'STUDENT_MANAGEMENT';
const workspace = '/workspace?tenant=oak&module=students';
async function open(t, permissions, path = workspace, options = {}) {
  const page = await browser.newPage({ baseURL, serviceWorkers: 'block' });
  const errors = [], requests = [], checks = [], creates = [];
  let draft;
  const type = { id: 4, name: 'Student photo', requirement: 'M', studentPhoto: true, active: true };
  page.setDefaultTimeout(6000);
  page.on('pageerror', error => errors.push(error.message));
  t.after(async () => { await page.close(); assert.deepEqual(errors, []); });
  await page.addInitScript(() => window === window.top && localStorage.setItem('auth_user', JSON.stringify({
    userId: 7, organizationId: 3, organizationSlug: 'oak', role: 'STAFF',
    authorizedApplications: ['STUDENT_MANAGEMENT'], permissions: ['student:update', 'student:manage']
  })));
  await page.route('**/*', route => {
    const url = new URL(route.request().url());
    const respond = json => route.fulfill({ json });
    if (!url.pathname.includes('/api/v1/')) return url.origin === baseURL ? route.continue() : route.abort();
    if (url.pathname.endsWith('/slug/oak')) return respond({ id: 3, slug: 'oak', name: 'Oak School',
      status: options.status || 'ACTIVE', enabledApplications: options.disabled ? [] : [code] });
    if (url.pathname.endsWith('/user-entitlements')) return respond({ userId: 7, tenantId: options.tenantId || 3,
      tenantSlug: 'oak', applications: [{ code, isAuthorized: !options.denied }], effectivePermissions: permissions });
    if (!url.pathname.includes('/students')) return respond([]);
    requests.push(url);
    const headers = route.request().headers();
    if (headers['x-tenant-id'] !== '3' || headers['x-tenant-slug'] !== 'oak' || !url.pathname.includes('/oak/students')) errors.push('Wrong school');
    if (url.pathname.endsWith('/standards')) return respond([
      { id: 9, name: 'Year 6', active: !options.noActiveClasses }, { id: 10, name: 'Old class', active: false }
    ]);
    if (url.pathname.endsWith('/duplicate-check') && route.request().method() === 'POST') {
      checks.push(route.request().postDataJSON());
      return respond(options.duplicate ? [{ id: 5, studentCode: 'STU-5', fullName: 'Test Student', standardName: 'Year 6' }] : []);
    }
    if (url.pathname.endsWith('/drafts/options')) return respond({ fields: options.fields || [], types: [type] });
    if (url.pathname.endsWith('/drafts')) return respond({ page: 0, totalPages: 1, content: draft ? [{ ...draft, name: draft.entry.student.firstName }] : [] });
    if (url.pathname.endsWith('/submit')) {
      const { version, duplicateOverrideReason } = route.request().postDataJSON();
      if (draft.version !== version || !url.pathname.endsWith(`/drafts/${draft.reference}/submit`)) errors.push('Wrong submission');
      const student = { ...draft.entry.student, ...(duplicateOverrideReason ? { duplicateOverrideReason } : {}) };
      creates.push(student);
      if (options.conflict) return route.fulfill({ status: 409, json: { message: 'This admission number is already used.' } });
      return route.fulfill({ status: 201, json: { id: 12, studentCode: 'STU-12', fullName: student.firstName, standardName: 'Year 6' } });
    }
    if (url.pathname.includes('/drafts/')) {
      if (route.request().method() === 'PUT') {
        if (options.failDraft) return route.fulfill({ status: 500, json: { message: 'Draft save failed.' } });
        const entry = route.request().postDataJSON();
        if (entry.version !== draft?.version) errors.push('Stale draft');
        draft = { reference: url.pathname.split('/').pop(), entry, version: (draft?.version ?? -1) + 1, files: draft?.files || [] };
      }
      if (route.request().method() === 'POST') {
        if (!headers['content-type'].includes('multipart/form-data; boundary=')) errors.push('Missing upload boundary');
        draft.files = [{ typeId: 4, fileName: 'photo.png' }]; draft.version++;
      }
      return respond(draft);
    }
    if (url.pathname.includes('/lookups/')) return respond({ content: [], totalPages: 0 });
    if (url.pathname.endsWith('/completion')) return respond({ completionPercent: 65, sections: {} });
    if (url.pathname.endsWith('/documents') && !url.pathname.includes('/sections/')) return respond({ version: 2, items: [
      { type, required: true, status: 'UPLOADED', documentId: 8, file: { id: 2, fileName: 'portrait.png' } }
    ] });
    if (url.pathname.endsWith('/document-types')) return respond([type]);
    if (url.pathname.endsWith('/document-policy')) return respond({ version: 0, separateReviewer: true, storageBytes: 0 });
    if (url.pathname.endsWith('/preview')) return route.fulfill({ contentType: 'text/html', body: '<html><body>Saved profile</body></html>' });
    if (url.pathname.endsWith('/custom-fields')) return respond({ content: [] });
    if (url.pathname.includes('/sections/')) return respond({ data: {}, version: 2, canUpdate: options.editable !== false,
      customFields: [{ field: { code: 'note', label: 'Note', dataType: 'TEXT' }, value: null }] });
    if (options.fail) return route.fulfill({ status: 500, json: { message: 'Unavailable' } });
    const params = url.searchParams;
    const isReport = url.pathname.endsWith('/completion-report');
    const totalElements = options.empty || params.get('q') === 'none' ? 0 : isReport ? 4 : params.has('status') ? 10 : 21;
    const entry = { id: 5, fullName: 'Test Student', studentCode: 'STU-5', status: 'ACTIVE', standardName: 'Year 6',
      completionPercent: 65, sections: { health: { missingItems: ['Consent'] }, personal: { missingItems: ['Nationality'] } } };
    return respond({ totalElements, totalPages: Math.ceil(totalElements / Number(params.get('size'))), content: totalElements ? [entry] : [] });
  });
  await page.goto(path);
  return { page, requests, checks, creates };
}

test('launchpad, dashboard and class drill-down use tenant totals and keep personal data off the dashboard', async t => {
  const { page, requests } = await open(t, ['student:read', 'student:export'], '/');
  await page.getByRole('link', { name: 'Dashboard', exact: true }).click();
  await page.getByRole('link', { name: /Total students.*21/ }).waitFor();
  await page.getByRole('link', { name: /Incomplete profiles.*4/ }).waitFor();
  await fits(page, 320);
  await fits(page, 1280);
  assert.doesNotMatch(await page.locator('body').innerText(), /Test Student|Custom fields|Enroll Student|New Admission/);
  assert.equal(await page.getByText('Add student').count(), 0);
  assert.equal(requests.length, 3);
  await page.getByRole('link', { name: 'Overview' }).click();
  await page.getByRole('heading', { name: 'Student overview' }).waitFor();
  await fits(page, 320);
  await fits(page, 1024);
  await page.getByLabel('Class or course').click();
  await page.getByRole('option', { name: 'Year 6' }).click();
  await page.getByText('Apply filters').click();
  await page.waitForURL(/class=Year\+6/);
  await page.getByRole('link', { name: /Active students.*10/ }).click();
  await page.getByText('STU-5').waitFor();
  assert.equal(requests.at(-1).searchParams.get('standardId'), '9');
  assert.equal(requests.at(-1).searchParams.get('status'), 'ACTIVE');
  assert(!page.url().includes('standardId'));
  await page.getByRole('button', { name: 'Export' }).click();
  await page.getByText('Download PDF').waitFor();
  await page.getByText('Clear', { exact: true }).click();
  await page.getByText('Next', { exact: true }).click();
  await page.getByText('Page 2 of 2').waitFor();
  await page.getByLabel('Search students').fill(' none ');
  await page.getByText('Search', { exact: true }).click();
  await page.getByText('No students match these filters.').waitFor();
  assert.equal(requests.at(-1).searchParams.get('page'), '0');
});

test('health-only access requests Health explicitly and cannot open other answers', async t => {
  const { page, requests } = await open(t, ['student:health:read'], workspace + '&view=completion');
  await page.locator('summary').click();
  await page.getByText('Consent').waitFor();
  await fits(page, 320);
  assert.equal(requests.at(-1).searchParams.get('section'), 'health');
  assert.doesNotMatch(await page.locator('body').innerText(), /Nationality|Overview|Custom fields|Export/);
  await page.getByText('Review Health').click();
  await page.getByText(/Emergency treatment consent/).waitFor();
  assert(await page.getByLabel('Note (Optional)').isDisabled());
  assert.equal(await page.getByText('Save section').count(), 0);
  await page.getByText('Back to list').click();
  await page.getByText('STU-5').waitFor();
  assert.equal(requests.at(-1).searchParams.get('section'), 'health');
});

test('role, tenant, plan and school restrictions override cached grants and direct links', async t => {
  for (const options of [{ denied: true }, { disabled: true }, { tenantId: 4 }, {}, { wrongSlug: true }]) {
    const path = options.wrongSlug ? '/workspace?module=students&tenant=elm' : workspace + '&view=overview';
    const { page, requests } = await open(t, Object.keys(options).length ? ['student:read'] : [], path, options);
    const message = options.wrongSlug || options.tenantId ? 'Workspace unavailable.' : 'You cannot open this page for the current school.';
    await page.getByRole('alert').filter({ hasText: message }).waitFor();
    assert.doesNotMatch(await page.locator('body').innerText(), /Student Management|Student overview|Test Student/);
    assert.equal(requests.length, 0);
  }
});

test('mobile filters apply or cancel and directory-only users see no profile actions', async t => {
  const { page, requests } = await open(t, ['student:create']);
  await page.setViewportSize({ width: 360, height: 740 });
  await page.getByText('STU-5').waitFor();
  const button = page.getByRole('button', { name: 'Filters', exact: true });
  await button.click();
  await page.getByLabel('Status', { exact: true }).click();
  await page.getByRole('option', { name: 'Inactive', exact: true }).click();
  await page.keyboard.press('Escape');
  await button.click();
  assert.equal(await page.getByLabel('Status', { exact: true }).innerText(), 'All statuses');
  await page.getByLabel('Class or course').click();
  await page.getByRole('option', { name: 'Year 6' }).click();
  await page.getByRole('button', { name: 'Apply filters' }).click();
  await page.getByText('Filters (1)').waitFor();
  await page.getByText('STU-5').waitFor();
  assert.equal(requests.at(-1).searchParams.get('standardId'), '9');
  assert.equal(await page.locator('tbody button').count(), 0);
  assert(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth));
  await page.getByLabel('Open navigation menu').click();
  await page.getByRole('link', { name: 'Students', exact: true }).waitFor();
  assert.doesNotMatch(await page.locator('nav').innerText(), /Completion report|Overview|Custom fields/);
});

test('settings and section writes require active school and matching grants', async t => {
  for (const status of ['ACTIVE', 'SUSPENDED']) {
    const { page } = await open(t, ['student:manage', 'student:address:update'], workspace + '&view=custom-fields', { status });
    await page.getByText('0 of 20 active fields').waitFor();
    assert.equal(await page.getByText('Add field').count(), status === 'ACTIVE' ? 1 : 0);
    await page.getByRole('link', { name: 'Students', exact: true }).click();
    await page.getByRole('button', { name: 'Test Student' }).click();
    const note = page.getByLabel('Note (Optional)');
    assert.equal(await note.isDisabled(), status !== 'ACTIVE');
    assert.equal(await page.getByText('Save section').count(), status === 'ACTIVE' ? 1 : 0);
    if (status === 'ACTIVE') {
      await note.fill('Updated');
      const sent = page.waitForRequest(req => req.method() === 'PUT' && req.url().endsWith('/sections/address'));
      await page.getByText('Save section').click();
      assert.deepEqual((await sent).postDataJSON(), { version: 2, data: {}, customValues: { note: 'Updated' } });
      await page.getByText('Section saved.').waitFor();
    }
  }
  const { page } = await open(t, ['student:update', 'student:health:read'], workspace, { editable: false });
  await page.getByRole('button', { name: 'Test Student' }).click();
  assert(await page.getByLabel('Note (Optional)').isDisabled());
  await page.getByRole('button', { name: /[0-9]\. Health/ }).click();
  await page.getByText(/Emergency treatment consent/).waitFor();
  assert.equal(await page.getByText('Save section').count(), 0);
});

test('revoking a role removes the open record, menu and links without another login', async t => {
  const permissions = ['student:address:read'];
  const { page, requests } = await open(t, permissions);
  await page.getByRole('button', { name: 'Test Student' }).click();
  await page.getByText(/Current address/).waitFor();
  const count = requests.length;
  permissions.length = 0;
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));
  await page.getByText(/cannot open this page/).waitFor();
  assert.doesNotMatch(await page.locator('body').innerText(), /Test Student|STU-5|Student Management|Completion report/);
  assert.equal(requests.length, count);
});

test('failed counts are retryable and confirmed zero is not an error', async t => {
  const options = { fail: true };
  const { page } = await open(t, ['student:read'], workspace + '&view=overview&status=INACTIVE', options);
  await page.getByText('Total students unavailable').waitFor();
  assert.equal(await page.getByText('Active students').count(), 0);
  options.fail = false;
  options.empty = true;
  await page.getByRole('alert').filter({ hasText: 'Total students' }).getByText('Try again').click();
  await page.getByRole('link', { name: /Total students.*0/ }).click();
  await page.getByText('No students match these filters.').waitFor();
});

async function fillStudent(page) {
  await page.getByLabel('First name').fill('दीया');
  await page.getByLabel('Date of birth').fill('2016-05-12');
  for (const [field, value] of [['Gender', 'Female'], ['Class or course', 'Year 6'], ['Relationship', 'Sister']]) {
    await page.getByRole('button', { name: field, exact: true }).click();
    assert.equal(await page.getByRole('option', { name: 'Old class' }).count(), 0);
    await page.getByRole('option', { name: value, exact: true }).click();
  }
  await page.getByLabel('Full name').fill('Test Contact');
  await page.getByLabel('Mobile').fill('90000 00001');
}

test('add student checks duplicates before a single final save and opens only an allowed section', async t => {
  const { page, checks, creates, requests } = await open(t, ['student:create', 'student:address:read'], '/workspace?tenant=oak', { duplicate: true });
  await page.getByRole('link', { name: 'Add student' }).click();
  await fillStudent(page);
  await page.getByLabel('Single name').check();
  await page.getByRole('button', { name: 'Review details' }).click();
  await page.getByText('Possible duplicate').waitFor();
  assert.deepEqual(checks, [{ firstName: 'दीया', dateOfBirth: '2016-05-12', parentMobile: '90000 00001' }]);
  assert.doesNotMatch(await page.locator('body').innerText(), /90000 00001/);
  assert.doesNotMatch(page.url(), /90000|2016|standardId/);
  const reason = page.getByLabel('Why is this a different student?');
  await reason.fill('  ');
  await page.getByRole('button', { name: 'Save student' }).click();
  await page.getByText('Enter a reason to continue.').waitFor();
  assert.equal(creates.length, 0);
  await reason.fill('  Different family  ');
  await page.getByRole('button', { name: 'Save student' }).click();
  await page.getByText(/Current address/).waitFor();
  assert.deepEqual(creates, [{ firstName: 'दीया', dateOfBirth: '2016-05-12', singleName: true, gender: 'FEMALE', standardId: 9,
    parent: { fullName: 'Test Contact', relationship: 'SISTER', mobile: '90000 00001' }, duplicateOverrideReason: 'Different family' }]);
  assert(requests.some(url => url.pathname.endsWith('/students/12/sections/address')));
  assert(!requests.some(url => url.pathname.includes('/sections/') && !url.pathname.endsWith('/sections/address')));
  await page.getByText('Back to list').click();
  await page.getByText('STU-5').waitFor();
});

test('create-only staff can correct an entry on mobile without opening any profile sections', async t => {
  const options = { conflict: true };
  const { page, requests, creates, checks } = await open(t, ['student:create'], workspace, options);
  await page.setViewportSize({ width: 360, height: 740 });
  await page.getByRole('link', { name: 'Add student' }).click();
  await fillStudent(page);
  const review = page.getByRole('button', { name: 'Review details' });
  await review.click();
  assert.equal(checks.length, 0);
  await page.getByLabel('Last name').fill('Rao');
  await page.getByLabel('Admission number').fill('A1');
  await page.getByLabel('Mobile').fill('123');
  await review.click();
  await page.getByText('Enter a valid mobile number.').waitFor();
  assert.equal(checks.length, 0);
  await page.getByLabel('Mobile').fill('9000000001');
  await review.click();
  await page.getByText('Edit details').click();
  assert.equal(await page.getByLabel('Last name').inputValue(), 'Rao');
  assert.equal(creates.length, 0);
  await review.click();
  await page.getByText('Save student').click();
  await page.getByText('This admission number is already used.').waitFor();
  assert.equal(await page.getByLabel('First name').inputValue(), 'दीया');
  options.conflict = false;
  await page.getByLabel('Admission number').fill('A2');
  assert(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth));
  await review.click();
  await page.getByText('Save student').click();
  await page.getByText('Student saved. STU-12').waitFor();
  assert.equal(creates.length, 2);
  assert.equal(creates[1].admissionNumber, 'A2');
  assert.equal(creates[1].singleName, false);
  assert.equal(creates[1].duplicateOverrideReason, undefined);
  assert(!requests.some(url => url.pathname.includes('/sections/')));
});

test('add student blocks direct links, inactive classes and revoked access', async t => {
  const path = workspace + '&view=add';
  for (const options of [{ status: 'SUSPENDED' }, { denied: true }, { readOnly: true }]) {
    const { page, requests } = await open(t, [options.readOnly ? 'student:read' : 'student:create'], path, options);
    await page.getByText(/cannot open this page/).waitFor();
    assert.equal(requests.length, 0);
  }
  const empty = await open(t, ['student:create'], path, { noActiveClasses: true });
  await empty.page.getByText(/Ask your school administrator/).waitFor();
  assert.equal(await empty.page.getByLabel('First name').count(), 0);
  const permissions = ['student:read', 'student:create'];
  const { page, creates } = await open(t, permissions, workspace + '&view=overview');
  await page.getByRole('link', { name: 'Add student' }).click();
  await page.getByLabel('First name').fill('Unsaved');
  permissions.pop();
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));
  await page.getByText(/cannot open this page/).waitFor();
  assert.equal(await page.getByLabel('First name').count(), 0);
  assert.equal(creates.length, 0);
});

async function fits(page, width, height = 800) {
  await page.setViewportSize({ width, height });
  await page.evaluate(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(() => resolve()))));
  for (const step of await page.locator('[aria-current="step"]').all()) {
    assert(await step.evaluate(el => {
      const bar = el.parentElement.getBoundingClientRect(), rect = el.getBoundingClientRect();
      return rect.left >= bar.left - 1 && rect.right <= bar.right + 1 && rect.height >= 44;
    }), `Active step clipped at ${width}`);
  }
  const overflow = await page.evaluate(() => [...document.querySelectorAll('input, textarea, [aria-current="step"], fieldset > div > button')]
    .filter(el => { const r = el.getBoundingClientRect(); return r.width && (r.right > innerWidth + 1 || r.left < -1); })
    .map(el => el.getAttribute('aria-label') || el.outerHTML.slice(0, 90)));
  assert.deepEqual(overflow, [], `Overflow at ${width}: ${overflow.join(', ')}`);
  assert(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
}

async function selectChoice(page, name, value) {
  await page.getByRole('button', { name, exact: true }).click();
  await page.getByRole('option', { name: value, exact: true }).click();
}

test('six steps preserve drafts, files, consent and review edits across phone, tablet and desktop', async t => {
  const options = { failDraft: true };
  const { page, requests, creates } = await open(t, ['student:create', 'student:update', 'student:health:update', 'student:export'], workspace + '&view=add', options);
  const click = name => page.getByRole('button', { name, exact: true }).click();
  await page.getByLabel('First name', { exact: true }).fill('Diya');
  await page.getByLabel('Last name', { exact: true }).fill('Rao');
  await page.getByLabel('Date of birth').fill('2016-05-12');
  await selectChoice(page, 'Gender', 'Female');
  await selectChoice(page, 'Class or course', 'Year 6');
  await fits(page, 320);
  await click('Save and next');
  await page.getByText('Draft save failed.').waitFor();
  assert.equal(await page.getByLabel('First name', { exact: true }).inputValue(), 'Diya');
  options.failDraft = false;
  await click('Save and next');
  await page.getByLabel('Latitude').fill('0');
  assert.equal(await page.getByRole('button', { name: '1. Personal, saved' }).getAttribute('data-saved'), 'true');
  assert.equal(await page.getByRole('button', { name: '1. Personal, saved' }).evaluate(el => getComputedStyle(el).color), 'rgb(22, 101, 52)');
  assert.equal(await page.locator('[aria-current=step]').evaluate(el => getComputedStyle(el).backgroundColor), 'rgb(23, 43, 77)');
  await selectChoice(page, 'Same as current address?', 'No');
  await page.getByLabel('Address line 1', { exact: true }).first().fill('Long road '.repeat(15));
  await fits(page, 320);
  await click('Save and exit');
  await click('Drafts'); await page.getByText('Resume').waitFor(); await fits(page, 320); await click('Resume');
  assert.equal(await page.getByLabel('Latitude').inputValue(), '0');
  assert.equal(await page.getByLabel('Address line 1', { exact: true }).count(), 2);
  await click('Previous');
  await page.getByLabel('First name', { exact: true }).waitFor();
  await click('3. Parents & guardians');
  await selectChoice(page, 'Relationship', 'Sister');
  await page.getByLabel('Full name', { exact: true }).fill('Test Guardian');
  await page.getByLabel('Mobile', { exact: true }).fill('9000000001');
  await click('Use main contact');
  await fits(page, 768, 1024);
  await click('Save and next');
  await selectChoice(page, 'First school or college?', 'Yes');
  await click('Save and next');
  await click('Upload');
  const file = page.locator('input[type=file]');
  await file.setInputFiles({ name: 'big.png', mimeType: 'image/png', buffer: Buffer.alloc(2097153) });
  await click('Save file'); await page.getByText(/Choose a supported file/).waitFor();
  assert(!requests.some(u => u.pathname.includes('/files/')));
  const photo = Buffer.alloc(2097152);
  photo.set([137, 80, 78, 71, 13, 10, 26, 10]);
  await file.setInputFiles({ name: 'photo.png', mimeType: 'image/png', buffer: photo });
  await click('Save file'); await page.getByText('photo.png').waitFor();
  await fits(page, 844, 390);
  await click('Save and next');
  await selectChoice(page, 'Emergency treatment consent', 'No');
  assert.equal(await page.getByLabel('Allergies').count(), 0);
  await selectChoice(page, 'Emergency treatment consent', 'Yes');
  await page.getByLabel('Allergies').fill('Private answer');
  await page.getByText('Review section', { exact: true }).click();
  await page.getByText('Hidden', { exact: true }).waitFor();
  assert.doesNotMatch(await page.locator('details').innerText(), /Private answer/);
  await click('Edit section');
  assert.equal(await page.getByLabel('Allergies').inputValue(), 'Private answer');
  await fits(page, 320);
  await click('Review details');
  await page.getByRole('heading', { name: 'Review details' }).waitFor();
  assert.doesNotMatch(await page.locator('body').innerText(), /Private answer|9000000001/);
  assert.equal(creates.length, 0);
  const beforeEdit = requests.length;
  await click('Edit Address');
  await page.getByLabel('Latitude').fill('1');
  assert(!requests.slice(beforeEdit).some(url => url.pathname.includes('/drafts/')));
  await click('Review now'); await fits(page, 1280);
  await click('Save student'); await page.getByText('Student saved. STU-12').waitFor();
  assert.equal(creates.length, 1);
  await click('Preview'); await page.frameLocator('iframe').getByText('Saved profile').waitFor();
  await fits(page, 320);
});

test('early review lists outstanding documents without requiring a visit or a second draft write on exit', async t => {
  const { page, requests, creates } = await open(t, ['student:create', 'student:update'], workspace + '&view=add');
  const click = name => page.getByRole('button', { name, exact: true }).click();
  await page.getByLabel('First name', { exact: true }).fill('Ria');
  await page.getByLabel('Single name').check();
  await page.getByLabel('Date of birth').fill('2016-05-12');
  await selectChoice(page, 'Gender', 'Female');
  await selectChoice(page, 'Class or course', 'Year 6');
  await click('3. Parents & guardians');
  await selectChoice(page, 'Relationship', 'Sister');
  await page.getByLabel('Full name', { exact: true }).fill('Main contact');
  await page.getByLabel('Mobile', { exact: true }).fill('9000000001');
  await click('Review now');
  await page.getByText('Required later', { exact: true }).waitFor();
  assert(await page.getByText('Student photo', { exact: true }).isVisible());
  assert.equal(await page.getByRole('button', { name: '5. Documents', exact: true }).getAttribute('data-saved'), 'false');
  await fits(page, 320, 568);
  const beforeExit = requests.length;
  await click('Save and exit');
  await page.getByText('STU-5').waitFor();
  assert(!requests.slice(beforeExit).some(url => url.pathname.includes('/drafts/')));
  assert.equal(creates.length, 0);
});

test('keyboard entry keeps controls in place on slow saves and retains focus on refresh', async t => {
  const fields = [{ code: 'route', section: 'PERSONAL', label: 'Bus pickup point '.repeat(5), dataType: 'TEXT' },
    { code: 'stop', section: 'PERSONAL', label: 'Stop', dataType: 'TEXT', defaultValue: 'East' }];
  const { page, creates } = await open(t, ['student:create', 'student:update'], workspace + '&view=add', { fields });
  const first = page.getByLabel('First name', { exact: true });
  const top = locator => locator.evaluate(el => el.getBoundingClientRect().top + scrollY);
  await first.waitFor();
  assert.equal(await top(page.getByLabel(/Bus pickup point/)), await top(page.getByLabel('Stop (Optional)')));
  assert.equal(await top(page.getByLabel('Date of birth')), await top(page.getByRole('button', { name: 'Gender', exact: true })));
  await page.getByRole('button', { name: 'Clear Stop', exact: true }).click();
  await first.fill('A'.repeat(100));
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await page.addStyleTag({ content: 'main * { font-size: 20px !important; }' });
  await fits(page, 320, 568);
  assert(await page.getByText('Step 1 of 5', { exact: true }).evaluate(el => el.scrollWidth <= el.clientWidth));
  const refreshed = page.waitForResponse(response => new URL(response.url()).pathname.endsWith('/user-entitlements'));
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));
  await refreshed;
  assert(await first.evaluate(input => document.activeElement === input));
  const gender = page.getByRole('button', { name: 'Gender', exact: true });
  await gender.focus();
  for (const key of ['Enter', 'ArrowDown', 'ArrowDown', 'Enter']) await page.keyboard.press(key);
  assert.equal(await gender.innerText(), 'Female');
  const admission = page.getByLabel('Admission number (optional)');
  const admissionTop = await top(admission);
  await selectChoice(page, 'Class or course', 'Year 6');
  assert.equal(await top(admission), admissionTop);
  await fits(page, 320, 568);
  const next = page.getByRole('button', { name: 'Save and next' });
  const position = () => next.evaluate(el => [el.offsetTop, el.offsetLeft, el.offsetHeight, el.offsetWidth]);
  const before = await position();
  let release;
  const hold = new Promise(resolve => { release = resolve; });
  await page.route('**/students/drafts/*', async route => { await hold; await route.fallback(); });
  try {
    await next.click();
    await page.getByText('Saving…', { exact: true }).waitFor();
    assert(await next.isDisabled());
    assert.deepEqual(await position(), before);
  } finally { release(); }
  await page.getByRole('heading', { name: 'Current address' }).waitFor();
  await fits(page, 320);
  await page.getByRole('button', { name: 'Previous', exact: true }).click();
  assert.equal(await first.inputValue(), 'A'.repeat(100));
  assert.equal(await page.getByText('Use suggestion').count(), 0);
  await page.getByRole('button', { name: 'Undo Stop' }).click();
  await page.getByText('Suggested: East (not saved)').waitFor();
  assert.equal(creates.length, 0);
});

test('profile saves changed fields only and document rejection requires a reason', async t => {
  const { page } = await open(t, ['student:update']);
  await page.getByRole('button', { name: 'Test Student' }).click();
  await page.getByLabel('First name', { exact: true }).fill('Mina');
  await page.getByLabel('Reason for change').fill('Correction');
  const sent = page.waitForRequest(req => req.method() === 'PUT' && req.url().endsWith('/sections/personal'));
  await page.getByText('Save and next').click();
  assert.deepEqual((await sent).postDataJSON(), { version: 2, data: { firstName: 'Mina' }, reason: 'Correction' });
  await page.getByRole('heading', { name: 'Current address' }).waitFor();
  await page.getByRole('button', { name: /5\. Documents/ }).click();
  await page.getByText('Awaiting review').waitFor();
  await fits(page, 320);
  await page.getByText('Reject', { exact: true }).click();
  await page.getByLabel('Reason for rejection').fill('Unreadable');
  const review = page.waitForRequest(req => req.url().endsWith('/documents/8/status'));
  await page.getByText('Reject document').click();
  assert.deepEqual((await review).postDataJSON(), { version: 2, status: 'REJECTED', reason: 'Unreadable' });
});

test('managers can edit classes, document rules and school lists on mobile', async t => {
  const { page } = await open(t, ['student:manage'], workspace + '&view=custom-fields');
  for (const [tab, action] of [['Classes and courses', 'Add class or course'], ['Document requirements', 'Add document type'], ['Lists', 'Add choice']]) {
    await page.getByRole('button', { name: tab }).click();
    await page.getByRole('button', { name: action }).click();
    await fits(page, 320);
    await page.getByLabel('Display order').fill('0');
    await page.locator('input[name=name]').fill('New choice');
    if (tab === 'Lists') await page.getByLabel('Choice code').fill('LOCAL');
    const post = page.waitForRequest(req => req.method() === 'POST' && req.url().includes('/settings/'));
    await page.getByText('Save changes').click();
    assert.equal((await post).postDataJSON().sortOrder, 0);
  }
});
