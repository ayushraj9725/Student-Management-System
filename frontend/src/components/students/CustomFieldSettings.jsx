import { useEffect, useState } from 'react';
import { STUDENT_SECTIONS } from '../../config/studentSections';
import { studentService } from '../../services/studentService';
import FieldDefinitionForm from './FieldDefinitionForm';
import styles from './StudentFields.module.css';

export default function CustomFieldSettings({ slug, isReadOnly }) {
  const [fields, setFields] = useState(null);
  const [draft, setDraft] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    let isCurrent = true;
    studentService.listFields(slug).then(({ content }) => {
      if (isCurrent) setFields(content.filter(field => !field.retired));
    }).catch(err => {
      if (isCurrent) setError(err.message);
    });
    return () => { isCurrent = false; };
  }, [slug, revision]);

  function edit(field) {
    setDraft(field);
    setError('');
    setNotice('');
  }

  function reload() {
    edit(null);
    setFields(null);
    setRevision(value => value + 1);
  }

  async function save(field) {
    setIsSaving(true);
    setError('');
    setNotice('');
    try {
      const saved = await studentService.saveField(slug, field);
      reload();
      setNotice(`${saved.label} ${saved.retired ? 'retired' : 'saved'}.`);
    } catch (err) {
      setError(err.message);
    } finally {
      setIsSaving(false);
    }
  }

  return (
    <>
      <h1>Custom fields</h1>
      <p>These questions appear after the standard details in each selected section, not on Add Student.</p>
      {isReadOnly && <p>Settings are read-only for this school.</p>}
      {notice && <p role="status">{notice}</p>}
      {error && <p role="alert">{error}</p>}
      {!fields && !error && <p role="status">Loading fields…</p>}
      {draft ? (
        <FieldDefinitionForm field={draft} onSave={save} onCancel={reload} isSaving={isSaving} />
      ) : fields && (
        <fieldset disabled={isSaving}>
          <div className={styles.row}>
            <strong>{fields.length} of 20 active fields</strong>
            {!isReadOnly && <button className={styles.action} disabled={fields.length >= 20}
              onClick={() => edit({})}>Add field</button>}
          </div>
          {fields.map(field => (
            <div key={field.code} className={styles.row}>
              <div>
                <strong>{field.label}</strong> · {field.required ? 'Required' : 'Optional'}
                <small>{STUDENT_SECTIONS.find(section => section.value === field.section)?.label} · {field.code}</small>
              </div>
              {!isReadOnly && <>
                <button className={styles.secondary} onClick={() => edit(field)}>Edit</button>
                <button className={styles.secondary} onClick={() => {
                  if (window.confirm(`Permanently retire ${field.label}? Saved answers will be kept.`)) {
                    save({ ...field, retired: true });
                  }
                }}>Retire</button>
              </>}
            </div>
          ))}
        </fieldset>
      )}
      {error && !draft && <button className={styles.secondary} onClick={reload}>Reload fields</button>}
    </>
  );
}
