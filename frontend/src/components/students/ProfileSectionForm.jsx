import { useEffect, useState } from 'react';
import { studentService } from '../../services/studentService';
import SmoothDropdown from '../common/SmoothDropdown';
import StudentCustomFields from './StudentCustomFields';
import StudentReportActions from './StudentReportActions';
import styles from './StudentFields.module.css';

function SectionDetails({ path, data }) {
  switch (path) {
    case 'personal':
      return <p>Date of birth: {data.dateOfBirth} · Gender: {data.gender}</p>;
    case 'address': {
      const address = [data?.currentLine1, data?.currentCity, data?.currentState].filter(Boolean).join(', ');
      return <p>Current address: {address || 'Not recorded'}</p>;
    }
    case 'parents':
      return <p>Main contact: {data.parents.find(contact => contact.primary)?.fullName || 'Not recorded'}</p>;
    case 'previous-institution':
      return <p>Institution: {data?.institutionName || 'Not recorded'}</p>;
    case 'health': {
      const consent = data.emergencyTreatmentConsent;
      return <p>Emergency treatment consent: {consent == null ? 'Not recorded' : consent ? 'Given' : 'Declined'}</p>;
    }
    default:
      return null;
  }
}

export default function ProfileSectionForm({ slug, student, sections, canExport, onBack }) {
  const [selected, setSelected] = useState(sections[0].value);
  const [section, setSection] = useState(null);
  const [changes, setChanges] = useState({});
  const [hasConsent, setHasConsent] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const [isSaved, setIsSaved] = useState(false);
  const [error, setError] = useState('');
  const [revision, setRevision] = useState(0);
  const path = sections.find(option => option.value === selected).path;
  const hasChanges = Object.keys(changes).length > 0 || hasConsent;

  useEffect(() => {
    let isCurrent = true;
    studentService.readSection(slug, student.id, path).then(response => {
      if (isCurrent) setSection(response);
    }).catch(err => {
      if (isCurrent) setError(err.message);
    });
    return () => { isCurrent = false; };
  }, [slug, student.id, path, revision]);

  function canLeave() {
    return !hasChanges || window.confirm('Discard unsaved answers?');
  }

  function openSection(next) {
    if (!canLeave()) return;
    setSection(null);
    setError('');
    setIsSaved(false);
    setChanges({});
    setHasConsent(false);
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

  async function save(event) {
    event.preventDefault();
    if (isSaving || !section.canUpdate || !hasChanges) return;
    setIsSaving(true);
    setError('');
    setIsSaved(false);
    try {
      const updated = await studentService.saveSection(slug, student.id, path, {
        version: section.version,
        data: hasConsent ? { emergencyTreatmentConsent: true } : {},
        customValues: changes
      });
      setSection(updated);
      setChanges({});
      setHasConsent(false);
      setIsSaved(true);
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
        <button className={styles.secondary} disabled={isSaving} onClick={() => canLeave() && onBack()}>Back to search</button>
      </div>
      <div className={styles.grid}>
        <div><span className={styles.caption}>Student</span>{student.fullName} · {student.studentCode}</div>
        <div><span className={styles.caption}>Class or course</span>{student.standardName}</div>
        <div><span className={styles.caption}>Section</span>
          <SmoothDropdown fullWidth ariaLabel="Section" options={sections} value={selected}
            onChange={openSection} disabled={isSaving} />
        </div>
      </div>
      {canExport && (hasChanges || isSaving ? <p>Save your changes before exporting the profile.</p>
        : <div className={styles.row}><StudentReportActions slug={slug} student={student} sections={sections} /></div>)}
      {!section && !error && <p role="status">Loading section…</p>}
      {section && <form onSubmit={save}>
        <h2>{section.label}</h2>
        <SectionDetails path={path} data={section.data} />
        {!section.canUpdate && <p>This section is read-only.</p>}
        {!section.customFields.length ? <p>No additional fields in this section.</p> : <>
          {selected === 'HEALTH' && !section.data.emergencyTreatmentConsent && section.canUpdate && (
            <label><input type="checkbox" checked={hasConsent} disabled={isSaving}
              onChange={event => { setHasConsent(event.target.checked); setIsSaved(false); }} />
              Guardian consent for emergency treatment received. Required for new health details.</label>
          )}
          <StudentCustomFields answers={section.customFields} changes={changes}
            onChange={changeAnswer} isDisabled={!section.canUpdate || isSaving} />
          {section.canUpdate && <>
            <p>You can save now and complete required answers later.</p>
            <button className={styles.action} disabled={isSaving || !hasChanges}>{isSaving ? 'Saving…' : 'Save section'}</button>
          </>}
        </>}
      </form>}
      {isSaved && <p role="status">Section saved.</p>}
      {error && <div role="alert">
        <p>{error}</p>
        <button className={styles.secondary} disabled={isSaving} onClick={() => openSection(selected)}>Reload section</button>
      </div>}
    </>
  );
}
