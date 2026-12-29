import { useEffect, useState } from 'react';
import { studentService } from '../../services/studentService';
import { Tracker } from './FormControls';
import SectionInputs from './SectionInputs';
import StudentDocuments from './StudentDocuments';
import ProfileTools, { ProfileHistory } from './ProfileTools';
import { identity } from '../../config/studentForm';
import StudentCustomFields from './StudentCustomFields';
import StudentReportActions from './StudentReportActions';
import styles from './StudentFields.module.css';

export default function ProfileSectionForm({ slug, student, access, sections, canExport, onBack, initialSection, isReadOnly }) {
  const [selected, setSelected] = useState(initialSection || sections[0].value);
  const [section, setSection] = useState(null);
  const [changes, setChanges] = useState({});
  const [patch, setPatch] = useState({});
  const [reason, setReason] = useState('');
  const [pending, setPending] = useState(false);
  const [documents, setDocuments] = useState(null);
  const [saved, setSaved] = useState([]);
  const [header, setHeader] = useState(student);
  const [isSaving, setIsSaving] = useState(false);
  const [isSaved, setIsSaved] = useState(false);
  const [error, setError] = useState('');
  const [revision, setRevision] = useState(0);
  const [profileRevision, setProfileRevision] = useState(0);
  const { path, canEdit, label } = sections.find(option => option.value === selected);
  const hasChanges = Object.keys(changes).length > 0 || Object.keys(patch).length > 0;
  const needsReason = selected === 'PERSONAL' && identity.some(([key]) => Object.hasOwn(patch, key));
  const consent = { ...section?.data, ...patch }.emergencyTreatmentConsent;
  const scope = { ...access, studentId: student.id };
  const index = sections.findIndex(s => s.value === selected);
  const canUpdate = !isReadOnly && canEdit && section?.canUpdate === true;

  useEffect(() => {
    let isCurrent = true;
    Promise.all([studentService.readSection(slug, student.id, path),
      path === 'documents' ? studentService.profile(slug, student.id, '/documents') : null]).then(([response, docs]) => {
      if (isCurrent) { setSection(response); setDocuments(docs); }
    }).catch(err => {
      if (isCurrent) setError(err.message);
    });
    return () => { isCurrent = false; };
  }, [slug, student.id, path, revision]);

  function canLeave() {
    return (!hasChanges && !pending) || window.confirm('Discard unsaved answers?');
  }

  function openSection(next, afterSave = false) {
    if (!afterSave && !canLeave()) return;
    if (afterSave) setProfileRevision(value => value + 1);
    setSection(null);
    setError('');
    setIsSaved(false);
    setChanges({});
    setPatch({});
    setPending(false);
    setDocuments(null);
    setReason('');
    setSelected(next);
    setRevision(value => value + 1);
  }

  function changeAnswer(code, value) {
    setIsSaved(false);
    setChanges(previous => {
      const next = { ...previous };
      if (value === undefined) delete next[code];
      else next[code] = value;
      return next;
    });
  }

  function change(key, value) {
    setIsSaved(false);
    if (key === 'emergencyTreatmentConsent' && value !== true) {
      if (hasChanges && !window.confirm('Discard unsaved health answers? Saved information will be kept.')) return;
      setChanges({}); setPatch({ [key]: value });
    } else setPatch(previous => ({ ...previous, [key]: value }));
  }

  async function save(event) {
    event.preventDefault();
    if (isSaving || pending || !canUpdate || !hasChanges) return;
    if (needsReason && !reason.trim()) return setError('Enter a reason for the change.');
    const next = event.nativeEvent.submitter?.value === 'next';
    setIsSaving(true);
    setError('');
    setIsSaved(false);
    try {
      const updated = await studentService.saveSection(slug, student.id, path, {
        version: section.version,
        data: patch, reason: needsReason ? reason.trim() : undefined,
        customValues: Object.keys(changes).length ? changes : undefined
      });
      setSection(updated);
      setChanges({});
      setReason(''); setPatch({});
      if (documents) setDocuments({ ...documents, version: updated.version });
      setHeader(old => ({ ...old, fullName: updated.data?.fullName || old.fullName, version: updated.version }));
      setSaved(old => [...new Set([...old, path])]);
      setIsSaved(true);
      if (next) openSection(sections[index + 1].value, true);
      else setProfileRevision(value => value + 1);
    } catch (err) {
      setError(err.message);
    } finally {
      setIsSaving(false);
    }
  }

  return (
    <>
      <div className={styles.row}>
        <h1>Student profile</h1>
        <button className={styles.secondary} disabled={isSaving} onClick={() => canLeave() && onBack()}>Back to list</button>
      </div>
      <div className={styles.grid}>
        <div><span className={styles.caption}>Student</span>{header.fullName} · {student.studentCode}</div>
        <div><span className={styles.caption}>Class or course</span>{student.standardName}</div>
      </div>
      <ProfileTools access={scope} header={{ ...header, version: section?.version ?? header.version }} version={profileRevision} sections={sections} disabled={!section || hasChanges || pending || isSaving}
        open={openSection} onStatus={result => { setHeader(result); openSection(selected, true); }} />
      {canExport && <fieldset disabled={hasChanges || pending || isSaving}>
        <div className={styles.row}><StudentReportActions key={profileRevision} slug={slug} student={header} sections={sections} /></div>
      </fieldset>}
      <Tracker steps={sections} current={path} saved={saved} disabled={isSaving} onSelect={target => openSection(sections.find(s => s.path === target).value)} />
      {!section && !error && <p role="status">Loading section…</p>}
      {section && <div className={styles.editor} key={path}>
        <h2>{label}</h2>
        {!canUpdate && <p>Read-only</p>}
        {documents && <StudentDocuments items={documents.items} access={scope} editable={canUpdate && !hasChanges}
          busy={isSaving} setBusy={setIsSaving} onPending={setPending} onUpload={async (type, body) => {
            body.set('version', documents.version);
            await studentService.upload(slug, scope, type, body);
            openSection(selected, true);
          }} onReview={async (doc, status, reason) => {
            await studentService.review(slug, student.id, doc, { version: documents.version, status, reason });
            openSection(selected, true);
          }} />}
        {!section.customFields.length && selected === 'CUSTOM' && <p>No additional fields.</p>}
        <form onSubmit={save} autoComplete="off">
          <fieldset disabled={isSaving || pending}>
            <SectionInputs path={path} base={section.data || {}} patch={patch} access={scope} change={change} disabled={!canUpdate} />
            {needsReason && <label>Reason for change<textarea required maxLength={500} value={reason} onChange={e => setReason(e.target.value)} /></label>}
            <StudentCustomFields answers={section.customFields} changes={changes} access={scope}
              onChange={changeAnswer} isDisabled={!canUpdate || (path === 'health' && !consent)} />
          </fieldset>
          <div className={styles.footer}>
            {index > 0 && <button type="button" className={styles.secondary} disabled={isSaving} onClick={() => openSection(sections[index - 1].value)}>Previous</button>}
            {canUpdate && hasChanges && <button type="button" className={styles.secondary} disabled={isSaving} onClick={() => openSection(selected)}>Cancel</button>}
            {canUpdate && <button className={styles.action} disabled={isSaving || pending || !hasChanges}>Save section</button>}
            {sections[index + 1] && (hasChanges ? <button className={styles.secondary} value="next" disabled={isSaving || pending}>Save and next</button>
              : <button type="button" className={styles.secondary} disabled={isSaving} onClick={() => openSection(sections[index + 1].value)}>Next</button>)}
          </div>
        </form>
        {selected === 'HEALTH' && <ProfileHistory key={section.version} access={scope} path="/sections/health/measurements" title="Measurements" />}
        {selected === 'PARENTS' && <ProfileHistory key={section.version} access={scope} path="/siblings" title="Possible siblings" />}
      </div>}
      {isSaved && <p role="status">Section saved.</p>}
      {error && <div role="alert">
        <p>{error}</p>
        <button className={styles.secondary} disabled={isSaving} onClick={() => openSection(selected)}>Reload section</button>
      </div>}
    </>
  );
}
