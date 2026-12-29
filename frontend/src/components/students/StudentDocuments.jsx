import { useState } from 'react';
import { studentService } from '../../services/studentService';
import { download } from './StudentReportActions';
import { isStudentPhoto } from './StudentPhotoInput';
import { formatLabel } from '../../utils/formatLabel';
import styles from './StudentFields.module.css';

export function checklist(types, files, sections) {
  return types.map(type => {
    const file = files.find(item => item.typeId === type.id);
    const required = type.requirement === 'M' || (type.conditionCode === 'PREVIOUS_SCHOOL' && sections['previous-institution']?.data.firstTimeAdmission === false)
      || (type.conditionCode === 'CATEGORY_BENEFIT' && sections.personal?.data.categoryBenefitClaimed === true);
    return { type, file, required, status: file ? 'ATTACHED' : 'PENDING' };
  });
}

function DocumentRow({ item, access, editable, busy, run, onUpload, onRemove, onReview, onPending }) {
  const { type, file, documentId, status, required } = item;
  const { slug, studentId, reveal } = access;
  const [mode, setMode] = useState('');
  const [history, setHistory] = useState(null);
  const allowed = !type.sensitive || reveal;
  const edit = allowed && editable && type.active;
  function close() { setMode(''); onPending(false); }
  function submit(event) {
    event.preventDefault();
    const body = new FormData(event.currentTarget);
    run(async () => {
      if (mode === 'reject') {
        const reason = body.get('reason').trim();
        if (!reason) throw new Error('Enter a reason for rejection.');
        await onReview(documentId, 'REJECTED', reason);
      } else {
        const selected = body.get('file');
        const valid = type.studentPhoto ? await isStudentPhoto(selected)
          : /\.(png|jpe?g|pdf)$/i.test(selected.name) && selected.size > 0 && selected.size <= 2 * 1024 * 1024;
        if (!valid) throw new Error('Choose a supported file up to 2 MB.');
        for (const name of ['issueDate', 'expiryDate', 'documentNumber']) if (!body.get(name)) body.delete(name);
        await onUpload(type.id, body);
      }
      close();
    });
  }
  function downloadButton(entry) {
    return <button type="button" className={styles.secondary} onClick={() => run(async () =>
      download(await studentService.document(slug, studentId, documentId, entry.id), entry.fileName))}>Download {entry.fileName}</button>;
  }
  function versions(page) {
    run(async () => setHistory(await studentService.profile(slug, studentId, `/documents/${documentId}/files?page=${page}`)));
  }
  return <section><div className={styles.row}><div><strong>{type.name}</strong> · {required ? 'Required' : 'Optional'}
    <small>{status === 'UPLOADED' ? 'Awaiting review' : formatLabel(status)}{file?.expiryDate && ` · Expires ${file.expiryDate}`}</small>
    {type.conditionNote && <small>{type.conditionNote}</small>}
    {allowed && file && <small>{file.fileName} {file.rejectionReason} {file.reviewedAt && ` · Reviewed ${file.reviewedAt.slice(0, 10)}`}</small>}</div>
    {allowed && documentId && file && downloadButton(file)}
    {allowed && documentId && <button type="button" className={styles.secondary} onClick={() => history ? setHistory(null) : versions(0)}>{history ? 'Hide versions' : 'Versions'}</button>}
    {edit && !mode && <>
      <button type="button" className={styles.secondary} onClick={() => setMode('upload')}>{file ? 'Replace' : 'Upload'}</button>
      {onRemove && file && <button type="button" className={styles.secondary} onClick={() => run(() => onRemove(type.id))}>Remove</button>}
      {status === 'UPLOADED' && <><button type="button" className={styles.action} onClick={() => run(() => onReview(documentId, 'VERIFIED'))}>Verify</button>
        <button type="button" className={styles.secondary} onClick={() => setMode('reject')}>Reject</button></>}
    </>}
  </div>
    {history && <div>{history.content.map(entry => <div className={styles.row} key={entry.id}>
      <span>{entry.current ? 'Current' : 'Earlier'} · {entry.uploadedAt.slice(0, 10)} · {formatLabel(entry.status)}</span>{downloadButton(entry)}</div>)}
      {history.page > 0 && <button className={styles.secondary} onClick={() => versions(history.page - 1)}>Newer</button>}
      {history.page + 1 < history.totalPages && <button className={styles.secondary} onClick={() => versions(history.page + 1)}>Older</button>}
    </div>}
    {edit && mode && <form onSubmit={submit} onChange={() => onPending(true)}><fieldset disabled={busy}>
      {mode === 'reject' ? <label>Reason for rejection<textarea name="reason" maxLength={500} required /></label> : <div className={styles.grid}>
        <label>{type.studentPhoto ? 'JPG or PNG' : 'PDF, JPG or PNG'} · up to 2 MB<input type="file" name="file" required
          accept={type.studentPhoto ? '.jpg,.jpeg,.png' : '.pdf,.jpg,.jpeg,.png'} /></label>
        {!type.studentPhoto && <><label>Document number<input name="documentNumber" maxLength={100} /></label>
          <label>Issue date<input type="date" name="issueDate" /></label><label>Expiry date<input type="date" name="expiryDate" /></label></>}
      </div>}
      <div className={styles.row}><button type="button" className={styles.secondary} onClick={close}>Cancel</button>
        <button className={styles.action}>{mode === 'reject' ? 'Reject document' : 'Save file'}</button></div>
    </fieldset></form>}
  </section>;
}

export default function StudentDocuments({ items, busy, setBusy, onPending, ...props }) {
  const [error, setError] = useState('');
  const [pending, setPending] = useState(null);
  const required = items.filter(item => item.required);
  const verified = required.filter(item => item.status === 'VERIFIED').length;
  async function run(work) {
    if (busy) return;
    setBusy(true);
    setError('');
    try { await work(); } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <div><p>{required.length} required · {verified} verified · {required.length - verified} outstanding</p>
    {[...items].sort((a, b) => Number(b.required) - Number(a.required)).map(item => <fieldset key={item.type.id}
      disabled={busy || (pending != null && pending !== item.type.id)}>
      <DocumentRow {...props} item={item} busy={busy} run={run} onPending={value => {
        setPending(value ? item.type.id : null); onPending(value);
      }} />
    </fieldset>)}
    {error && <p role="alert">{error}</p>}
  </div>;
}
