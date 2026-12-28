import { apiRequest, getActiveTenantSlug } from './apiClient';

async function request(slug, path, options = {}) {
  if (!slug || slug !== getActiveTenantSlug()) {
    throw new Error('The active school changed. Reload the workspace.');
  }
  return apiRequest(`/${encodeURIComponent(slug)}/students${path}`, options, true);
}

const FIELDS = '/settings/custom-fields';

export const studentService = {
  listFields(slug) {
    return request(slug, `${FIELDS}?size=20`);
  },

  saveField(slug, field) {
    const isNew = field.version == null;
    return request(slug, isNew ? FIELDS : `${FIELDS}/${encodeURIComponent(field.code)}`, {
      method: isNew ? 'POST' : 'PUT', body: JSON.stringify(field)
    });
  },

  search(slug, query, page) {
    return request(slug, `?${new URLSearchParams({ q: query, page, size: 10 })}`);
  },

  async report(slug, studentId, action, sections, signal) {
    const selection = action === 'emergency-card' ? '' : `?sections=${sections.join(',')}`;
    const result = await request(slug, `/${studentId}/${action}${selection}`, { cache: 'no-store', signal });
    if (slug !== getActiveTenantSlug()) throw new Error('The active school changed. Reload the workspace.');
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
