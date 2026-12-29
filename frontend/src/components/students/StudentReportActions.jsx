import { useEffect, useRef, useState } from 'react';
import { studentService } from '../../services/studentService';
import styles from './StudentFields.module.css';

export function download(file, name) {
  const link = document.createElement('a');
  link.href = URL.createObjectURL(file);
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 1000);
}

export default function StudentReportActions({ slug, student, sections }) {
  const [selected, setSelected] = useState(() => sections.map(section => section.path));
  const [isChoosing, setIsChoosing] = useState(false);
  const [preview, setPreview] = useState('');
  const [error, setError] = useState('');
  const [isBusy, setIsBusy] = useState(false);
  const pending = useRef(null);
  const canPrintCard = sections.some(({ path }) => ['personal', 'parents', 'health'].includes(path));

  useEffect(() => () => pending.current?.abort(), []);

  function toggle(path) {
    setPreview('');
    setError('');
    setSelected(current => current.includes(path) ? current.filter(item => item !== path) : [...current, path]);
  }

  async function generate(action) {
    if (pending.current) return;
    const controller = new AbortController();
    pending.current = controller;
    setIsBusy(true);
    setError('');
    try {
      const result = await studentService.report(slug, student.id, action, selected, controller.signal);
      if (controller.signal.aborted) return;
      if (action === 'preview') setPreview(result);
      else download(result, action === 'download' ? 'student-profile.pdf' : 'emergency-card.pdf');
    } catch (err) {
      if (!controller.signal.aborted) {
        setPreview('');
        setError(err.message);
      }
    } finally {
      pending.current = null;
      if (!controller.signal.aborted) setIsBusy(false);
    }
  }

  return (
    <div className={styles.reports}>
      <button type="button" className={styles.secondary} aria-expanded={isChoosing}
        onClick={() => setIsChoosing(!isChoosing)}>Sections ({selected.length}/{sections.length})</button>
      <button type="button" className={styles.secondary} disabled={isBusy || !selected.length}
        onClick={() => preview ? setPreview('') : generate('preview')}>{preview ? 'Close preview' : 'Preview'}</button>
      <button type="button" className={styles.action} disabled={isBusy || !selected.length}
        onClick={() => generate('download')}>Download PDF</button>
      {canPrintCard && <button type="button" className={styles.secondary} disabled={isBusy}
        onClick={() => generate('emergency-card')}>Emergency card</button>}
      {isChoosing && <fieldset disabled={isBusy}>
        <legend>Sections for preview and profile PDF</legend>
        {sections.map(({ path, label }) => <label key={path}>
          <input type="checkbox" checked={selected.includes(path)} onChange={() => toggle(path)} /> {label}
        </label>)}
      </fieldset>}
      {isBusy && <p role="status">Preparing report…</p>}
      {error && <p role="alert">{error}</p>}
      {preview && <iframe title={`Profile preview for ${student.fullName}`} sandbox="" srcDoc={preview} />}
    </div>
  );
}
