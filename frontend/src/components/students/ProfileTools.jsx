import { useEffect, useState } from 'react';
import { studentService } from '../../services/studentService';
import { formatLabel } from '../../utils/formatLabel';
import { Choice } from './FormControls';
import { STATUS_LABELS } from './StudentFilters';
import styles from './StudentFields.module.css';

const transitions = { APPLICANT: ['ACTIVE', 'WITHDRAWN'], ACTIVE: ['TC_ISSUED', 'PASSED_OUT', 'WITHDRAWN', 'INACTIVE'], INACTIVE: ['ACTIVE'] };

export function StatusAction({ access, header, disabled, onStatus }) {
  const [status, setStatus] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const options = (transitions[header.status] || []).filter(s => s === 'INACTIVE' ? access.deactivate : access.update)
    .map(value => ({ value, label: STATUS_LABELS[value] }));
  if (!options.length || header.version == null) return null;
  async function submit(e) {
    e.preventDefault();
    const reason = new FormData(e.currentTarget).get('reason')?.trim();
    if (!status || busy || !window.confirm(`Change ${header.fullName} to ${STATUS_LABELS[status]}?`)) return;
    setBusy(true); setError('');
    try {
      const result = await studentService.changeStatus(access.slug, header.id, { status, version: header.version, reason });
      setStatus(''); onStatus(result);
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }
  return <details><summary>Change status</summary><form onSubmit={submit}><fieldset disabled={busy || disabled}>
    <div className={styles.row}><Choice label="New status" options={options} value={status} onChange={setStatus} disabled={disabled || busy} />
      {status && status !== 'ACTIVE' && <label>Reason for leaving<input name="reason" maxLength={500} required /></label>}
      <button className={styles.action} disabled={!status}>Save status</button></div>
    {status === 'INACTIVE' && <p>This keeps the student on file and removes them from active totals.</p>}
    {error && <p role="alert">{error}</p>}
  </fieldset></form></details>;
}

export function ProfileHistory({ access, path, title }) {
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  async function load(page) {
    setBusy(true); setError('');
    try { setResult(await studentService.profile(access.slug, access.studentId, `${path}?page=${page}`)); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <details onToggle={e => { if (e.currentTarget.open && !result && !busy) load(0); }}><summary>{title}</summary>
    {error && <p role="alert">{error}</p>}
    {busy && <p role="status">Loading…</p>}
    {result && !result.content.length && <p>Nothing recorded.</p>}
    {result?.content.map((row, i) => <p key={i}>{path === '/history' ? <>
      {new Date(row.changedAt).toLocaleString()} · Staff {row.changedBy} · {formatLabel(row.fieldCode.replace(/([a-z])([A-Z])/g, '$1 $2').replaceAll('.', ' '))}
      <small>{row.oldValue ?? '—'} → {row.newValue ?? '—'} {row.reason}</small></>
      : path === '/siblings' ? `${row.fullName} · ${row.studentCode}` : `${row.measuredOn} · ${row.heightCm ?? '—'} cm · ${row.weightKg ?? '—'} kg`}</p>)}
    {result?.page > 0 && <button className={styles.secondary} disabled={busy} onClick={() => load(result.page - 1)}>Newer</button>}
    {result && result.page + 1 < result.totalPages && <button className={styles.secondary} disabled={busy} onClick={() => load(result.page + 1)}>Older</button>}
  </details>;
}

export default function ProfileTools({ access, header, version, sections, disabled, open, onStatus }) {
  const [completion, setCompletion] = useState(null);
  const { slug, studentId } = access;
  useEffect(() => {
    let live = true;
    studentService.profile(slug, studentId, '/completion').then(data => { if (live) setCompletion(data); })
      .catch(() => { if (live) setCompletion(false); });
    return () => { live = false; };
  }, [slug, studentId, version]);
  const gaps = sections.filter(s => completion?.sections?.[s.path]?.missingItems.length);
  return <div>
    <p>{STATUS_LABELS[header.status]} {header.admissionNumber} · {completion?.completionPercent ?? header.completionPercent ?? '—'}% complete
      {completion && (completion.readyForRegistration ? ' · Ready for registration' : ' · Incomplete')}</p>
    {completion === false && <p role="alert">Completion not available.</p>}
    {gaps.length > 0 && <details><summary>Missing information</summary>{gaps.map(s => <div key={s.path} className={styles.row}>
      <span>{completion.sections[s.path].missingItems.join(', ')}</span>
      <button className={styles.secondary} disabled={disabled} onClick={() => open(s.value)}>{s.label}</button></div>)}</details>}
    <ProfileHistory key={version} access={access} path="/history" title="History" />
    <StatusAction access={access} header={header} disabled={disabled} onStatus={onStatus} />
  </div>;
}
