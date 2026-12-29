import { apiRequest, getActiveTenantSlug } from './apiClient';

async function request(slug, path, options = {}) {
  if (!slug || slug !== getActiveTenantSlug()) {
    throw new Error('The active school changed. Reload the workspace.');
  }
  const result = await apiRequest(`/${encodeURIComponent(slug)}/students${path}`, options, true);
  if (slug !== getActiveTenantSlug()) throw new Error('The active school changed. Reload the workspace.');
  return result;
}

const FIELDS = '/settings/custom-fields';

export const studentService = {
  drafts: (slug, page) => request(slug, `/drafts?page=${page}`, { cache: 'no-store' }),
  draftOptions: slug => request(slug, '/drafts/options'),
  resume: (slug, ref) => request(slug, `/drafts/${ref}`, { cache: 'no-store' }),
  saveDraft: (slug, ref, entry) => request(slug, `/drafts/${ref}`, { method: 'PUT', body: JSON.stringify(entry) }),
  discard: (slug, ref, version) => request(slug, `/drafts/${ref}?version=${version}`, { method: 'DELETE' }),
  submit: (slug, ref, version, duplicateOverrideReason) => request(slug, `/drafts/${ref}/submit`, {
    method: 'POST', body: JSON.stringify({ version, duplicateOverrideReason })
  }),
  detach: (slug, ref, type, version) => request(slug, `/drafts/${ref}/files/${type}?version=${version}`, { method: 'DELETE' }),
  profile: (slug, id, path = '') => request(slug, `/${id}${path}`, { cache: 'no-store' }),
  changeStatus: (slug, id, input) => request(slug, `/${id}/status`, { method: 'POST', body: JSON.stringify(input) }),
  reveal: (slug, id, fieldCode) => request(slug, `/${id}/reveal`, { method: 'POST', body: JSON.stringify({ fieldCode }) }),
  upload(slug, { studentId, reference }, type, body) {
    const path = reference ? `/drafts/${reference}/files/${type}` : `/${studentId}/documents/${type}/files`;
    return request(slug, path, { method: 'POST', body });
  },
  review: (slug, id, doc, input) => request(slug, `/${id}/documents/${doc}/status`, { method: 'PUT', body: JSON.stringify(input) }),
  async document(slug, id, doc, file) {
    const path = `/${id}/documents/${doc}/files/${file}`;
    const { url } = await request(slug, path, { cache: 'no-store' });
    const ticket = new URL(url, window.location.origin).searchParams.get('ticket');
    return request(slug, `${path}/content?ticket=${encodeURIComponent(ticket)}`, { cache: 'no-store' });
  },
  settings: (slug, path) => request(slug, `/settings/${path}`),
  configure: (slug, path, input, update) => request(slug, `/settings/${path}`, {
    method: update ? 'PUT' : 'POST', body: JSON.stringify(input)
  }),
  async choices(slug, code, includeInactive = false) {
    const items = [];
    for (let page = 0; ; page++) {
      const result = await request(slug, `/settings/lookups/${code}?includeInactive=${includeInactive}&size=100&page=${page}`);
      items.push(...result.content);
      if (page + 1 >= result.totalPages || !result.content.length) return items;
    }
  },
  listFields(slug) {
    return request(slug, `${FIELDS}?size=20`);
  },

  saveField(slug, field) {
    const isNew = field.version == null;
    return request(slug, isNew ? FIELDS : `${FIELDS}/${encodeURIComponent(field.code)}`, {
      method: isNew ? 'POST' : 'PUT', body: JSON.stringify(field)
    });
  },

  standards(slug, signal) {
    return request(slug, '/settings/standards', { signal });
  },

  checkDuplicates(slug, { firstName, dateOfBirth, parent }) {
    return request(slug, '/duplicate-check', {
      method: 'POST', body: JSON.stringify({ firstName, dateOfBirth, parentMobile: parent.mobile })
    });
  },

  create(slug, student) {
    return request(slug, '', { method: 'POST', body: JSON.stringify(student) });
  },

  list(slug, { q, status, standardId, section, page = 0, size = 20, isReport = false }, signal) {
    const params = new URLSearchParams({ page, size });
    if (status) params.set('status', status);
    if (standardId) params.set('standardId', standardId);
    if (isReport && section) params.set('section', section);
    if (!isReport && q) params.set('q', q);
    return request(slug, `${isReport ? '/completion-report' : ''}?${params}`, { cache: 'no-store', signal });
  },

  async report(slug, studentId, action, sections, signal) {
    const selection = action === 'emergency-card' ? '' : `?sections=${sections.join(',')}`;
    const result = await request(slug, `/${studentId}/${action}${selection}`, { cache: 'no-store', signal });
    const valid = action === 'preview' ? typeof result === 'string' && result.startsWith('<html') : result instanceof Blob;
    if (!valid) throw new Error('The student report could not be loaded.');
    return result;
  },

  readSection(slug, studentId, path) {
    return request(slug, `/${studentId}/sections/${path}`);
  },

  saveSection(slug, studentId, path, { version, data, customValues, reason }) {
    return request(slug, `/${studentId}/sections/${path}`, {
      method: 'PUT', body: JSON.stringify({ version, data, customValues, reason })
    });
  }
};
