import { useEffect, useState } from 'react';
import { studentService } from '../../services/studentService';
import styles from './StudentFields.module.css';

export default function StudentDrafts({ slug, resume, close }) {
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [page, setPage] = useState(0);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    let live = true;
    setError('');
    setResult(null);
    studentService.drafts(slug, page).then(data => {
      if (live) setResult(data);
    }).catch(e => { if (live) setError(e.message); });
    return () => { live = false; };
  }, [slug, page, retry]);
  async function select(draft, discard) {
    if (discard && !window.confirm('Discard this draft and its files?')) return;
    setBusy(true); setError('');
    try {
      if (discard) {
        await studentService.discard(slug, draft.reference, draft.version);
        if (page && result.content.length === 1) setPage(page - 1);
        else setRetry(n => n + 1);
      } else resume(await studentService.resume(slug, draft.reference));
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <div className={styles.panel}><fieldset disabled={busy}>
    <div className={styles.row}><h1>Drafts</h1><button className={styles.secondary} onClick={close}>Back to list</button></div>
    {error && <p role="alert">{error} <button className={styles.secondary} onClick={() => setRetry(n => n + 1)}>Reload drafts</button></p>}
    {!result && !error && <p role="status">Loading drafts…</p>}
    {result && !result.content.length && <p>No saved drafts.</p>}
    {result?.content.map(item => <div key={item.reference} className={styles.row}>
      <div>{item.name || 'Unnamed student'}<small>{new Date(item.updatedAt).toLocaleString()}</small></div>
      <button className={styles.secondary} onClick={() => select(item, true)}>Discard</button>
      <button className={styles.action} onClick={() => select(item, false)}>Resume</button>
    </div>)}
    {page > 0 && <button className={styles.secondary} onClick={() => setPage(page - 1)}>Previous</button>}
    {page + 1 < result?.totalPages && <button className={styles.secondary} onClick={() => setPage(page + 1)}>Next</button>}
  </fieldset></div>;
}
