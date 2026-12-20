'use client';

import React, { useCallback, useEffect, useState } from 'react';
import { Pencil } from 'lucide-react';
import { communicationService } from '../../services/communicationService';
import { Badge, ErrorBanner, Field, Modal, Toggle } from './CommonParts';
import { card, ghostBtn, inputStyle, primaryBtn, label } from './communicationUi';

const PLACEHOLDERS = ['{{schoolName}}', '{{recipientName}}', '{{title}}', '{{message}}', '{{actionUrl}}'];

function TemplateEditor({ slug, template, onClose, onSaved }) {
  const isEmail = template.channel === 'EMAIL';
  const [form, setForm] = useState({
    subjectTemplate: template.subjectTemplate || '',
    bodyTemplate: template.bodyTemplate || '',
    isActive: template.isActive !== false
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const invalid = form.bodyTemplate.trim() === '' || (isEmail && form.subjectTemplate.trim() === '');

  const save = async () => {
    if (invalid) return;
    setSaving(true);
    setError('');
    try {
      const saved = await communicationService.upsertTemplate(slug, template.templateKey, template.channel, {
        subjectTemplate: form.subjectTemplate.trim() || null,
        bodyTemplate: form.bodyTemplate,
        externalTemplateId: template.externalTemplateId || null,
        isActive: form.isActive
      });
      onSaved(saved);
    } catch (e) {
      setError(e.message || 'Unable to save template.');
      setSaving(false);
    }
  };

  return (
    <Modal
      title={`${label(template.templateKey)} · ${label(template.channel)}`}
      onClose={saving ? () => {} : onClose}
      footer={
        <>
          <button type="button" style={ghostBtn} onClick={onClose} disabled={saving}>Cancel</button>
          <button type="button" style={primaryBtn(saving || invalid)} onClick={save} disabled={saving || invalid}>{saving ? 'Saving…' : 'Save template'}</button>
        </>
      }
    >
      <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <ErrorBanner message={error} />
        {isEmail && (
          <Field label="Subject">
            <input style={inputStyle} maxLength={250} value={form.subjectTemplate} onChange={(e) => setForm({ ...form, subjectTemplate: e.target.value })} />
          </Field>
        )}
        <Field label="Body" hint={`Allowed placeholders: ${PLACEHOLDERS.join('  ')}`}>
          <textarea style={{ ...inputStyle, height: 140, padding: 12, resize: 'vertical', lineHeight: 1.5 }} maxLength={5000} value={form.bodyTemplate} onChange={(e) => setForm({ ...form, bodyTemplate: e.target.value })} />
        </Field>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <Toggle checked={form.isActive} onChange={(v) => setForm({ ...form, isActive: v })} ariaLabel="Use custom wording" />
          <span style={{ fontSize: 12, color: '#334155' }}>Use this wording (off = platform default applies)</span>
        </div>
      </div>
    </Modal>
  );
}

export default function TemplatesPanel({ slug, onToast }) {
  const [templates, setTemplates] = useState(null);
  const [error, setError] = useState('');
  const [editing, setEditing] = useState(null);

  const load = useCallback(() => {
    setError('');
    communicationService.listTemplates(slug)
      .then((list) => setTemplates(list.filter((t) => t.channel === 'IN_APP' || t.channel === 'EMAIL')))
      .catch((e) => setError(e.message || 'Unable to load templates.'));
  }, [slug]);
  useEffect(load, [load]);

  return (
    <section style={{ ...card, overflow: 'hidden' }}>
      <div style={{ padding: '16px 18px', borderBottom: '1px solid #f1f5f9' }}>
        <h3 style={{ margin: 0, fontSize: 15, color: '#0f172a' }}>Message templates</h3>
        <p style={{ margin: '4px 0 0', fontSize: 12, color: '#64748b' }}>Customize the wording of notifications for your school only.</p>
      </div>
      <div style={{ padding: error ? 14 : 0 }}><ErrorBanner message={error} onRetry={load} /></div>
      {!templates ? (!error && <div style={{ padding: 20, fontSize: 13, color: '#64748b' }}>Loading…</div>) : templates.map((t) => (
        <div key={`${t.templateKey}-${t.channel}`} style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12, padding: '12px 18px', borderBottom: '1px solid #f8fafc', flexWrap: 'wrap' }}>
          <div style={{ minWidth: 0, flex: '1 1 260px' }}>
            <div style={{ fontSize: 13, fontWeight: 600, color: '#0f172a' }}>{label(t.templateKey)}</div>
            <div style={{ fontSize: 12, color: '#64748b', marginTop: 2, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{t.bodyTemplate}</div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <Badge>{label(t.channel)}</Badge>
            {t.isCustomized && <Badge tone={{ bg: '#eef2ff', fg: '#4338ca' }}>Customized</Badge>}
            <button type="button" style={{ ...ghostBtn, height: 32 }} onClick={() => setEditing(t)}><Pencil size={13} /> Edit</button>
          </div>
        </div>
      ))}
      {editing && (
        <TemplateEditor
          slug={slug}
          template={editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            onToast('Template saved.');
            load();
          }}
        />
      )}
    </section>
  );
}
