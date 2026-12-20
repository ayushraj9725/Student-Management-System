'use client';

import React, { useCallback, useEffect, useState } from 'react';
import { communicationService } from '../../services/communicationService';
import { Badge, ErrorBanner, Field, Toggle } from './CommonParts';
import TemplatesPanel from './TemplatesPanel';
import { card, inputStyle, primaryBtn, label } from './communicationUi';

function SettingsPanel({ slug, onToast }) {
  const [form, setForm] = useState(null);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let alive = true;
    communicationService.getSettings(slug)
      .then((s) => alive && setForm({ senderDisplayName: s.senderDisplayName || '', replyToEmail: s.replyToEmail || '', emailSyncEnabled: !!s.emailSyncEnabled }))
      .catch((e) => alive && setError(e.message || 'Unable to load settings.'));
    return () => { alive = false; };
  }, [slug]);

  const emailInvalid = form && form.replyToEmail.trim() !== '' && !/^\S+@\S+\.\S+$/.test(form.replyToEmail.trim());
  const nameInvalid = form && form.senderDisplayName.trim() === '';

  const save = async () => {
    if (emailInvalid || nameInvalid) return;
    setSaving(true);
    setError('');
    try {
      await communicationService.updateSettings(slug, {
        senderDisplayName: form.senderDisplayName.trim(),
        replyToEmail: form.replyToEmail.trim() || null,
        emailSyncEnabled: form.emailSyncEnabled
      });
      onToast('Communication settings saved.');
    } catch (e) {
      setError(e.message || 'Unable to save settings.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <section style={{ ...card, padding: 18, display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div>
        <h3 style={{ margin: 0, fontSize: 15, color: '#0f172a' }}>School identity & email</h3>
        <p style={{ margin: '4px 0 0', fontSize: 12, color: '#64748b' }}>How emails from your school appear to recipients.</p>
      </div>
      <ErrorBanner message={error} />
      {!form ? (!error && <div style={{ fontSize: 13, color: '#64748b' }}>Loading…</div>) : (
        <>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))', gap: 14 }}>
            <Field label="Sender display name" error={nameInvalid && 'Sender name is required.'}>
              <input style={inputStyle} maxLength={150} value={form.senderDisplayName} onChange={(e) => setForm({ ...form, senderDisplayName: e.target.value })} />
            </Field>
            <Field label="Reply-to email" hint="Optional. Replies from recipients go here." error={emailInvalid && 'Enter a valid email address.'}>
              <input style={inputStyle} type="email" maxLength={150} value={form.replyToEmail} onChange={(e) => setForm({ ...form, replyToEmail: e.target.value })} placeholder="office@yourschool.edu" />
            </Field>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
              <Toggle checked={form.emailSyncEnabled} onChange={(v) => setForm({ ...form, emailSyncEnabled: v })} ariaLabel="Email delivery" />
              <span style={{ fontSize: 13, color: '#334155', fontWeight: 600 }}>Email delivery {form.emailSyncEnabled ? 'on' : 'off'}</span>
            </div>
            <button type="button" style={primaryBtn(saving || emailInvalid || nameInvalid)} disabled={saving || emailInvalid || nameInvalid} onClick={save}>
              {saving ? 'Saving…' : 'Save settings'}
            </button>
          </div>
        </>
      )}
    </section>
  );
}

function EventRulesPanel({ slug, onToast }) {
  const [rules, setRules] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState('');

  const load = useCallback(() => {
    setError('');
    communicationService.listEventRules(slug).then(setRules).catch((e) => setError(e.message || 'Unable to load event rules.'));
  }, [slug]);
  useEffect(load, [load]);

  const toggleEmail = async (rule, value) => {
    setBusy(rule.eventCode);
    try {
      const saved = await communicationService.updateEventRule(slug, rule.eventCode, { inAppEnabled: true, emailEnabled: value });
      setRules((prev) => prev.map((r) => (r.eventCode === rule.eventCode ? { ...r, ...saved } : r)));
      onToast(`Email for “${label(rule.eventCode)}” turned ${value ? 'on' : 'off'}.`);
    } catch (e) {
      onToast(e.message || 'Unable to update rule.', 'error');
    } finally {
      setBusy('');
    }
  };

  return (
    <section style={{ ...card, overflow: 'hidden' }}>
      <div style={{ padding: '16px 18px', borderBottom: '1px solid #f1f5f9' }}>
        <h3 style={{ margin: 0, fontSize: 15, color: '#0f172a' }}>Event notifications</h3>
        <p style={{ margin: '4px 0 0', fontSize: 12, color: '#64748b' }}>In-app alerts are always on. Choose which events also send an email.</p>
      </div>
      <div style={{ padding: error ? 14 : 0 }}><ErrorBanner message={error} onRetry={load} /></div>
      {!rules ? (!error && <div style={{ padding: 20, fontSize: 13, color: '#64748b' }}>Loading…</div>) : rules.map((r) => (
        <div key={r.eventCode} style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 14, padding: '12px 18px', borderBottom: '1px solid #f8fafc', flexWrap: 'wrap' }}>
          <div style={{ minWidth: 0, flex: '1 1 260px' }}>
            <div style={{ fontSize: 13, fontWeight: 600, color: '#0f172a' }}>{label(r.eventCode)}</div>
            <div style={{ fontSize: 12, color: '#64748b', marginTop: 2 }}>{r.description}</div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
            <Badge tone={{ bg: '#dcfce7', fg: '#15803d' }}>In-app</Badge>
            <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 12, color: '#334155', fontWeight: 600 }}>
              Email
              <Toggle checked={r.emailEnabled} disabled={busy === r.eventCode} onChange={(v) => toggleEmail(r, v)} ariaLabel={`Email for ${r.eventCode}`} />
            </label>
          </div>
        </div>
      ))}
    </section>
  );
}

export default function SettingsTab({ slug, onToast }) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
      <SettingsPanel slug={slug} onToast={onToast} />
      <EventRulesPanel slug={slug} onToast={onToast} />
      <TemplatesPanel slug={slug} onToast={onToast} />
    </div>
  );
}
