import { useEffect, useRef, useState } from 'react';
import { useRouter } from 'next/navigation';
import { studentService } from '../../services/studentService';
import { studentUrl } from '../../config/workspaceNavigation';
import { formatLabel } from '../../utils/formatLabel';
import { identity } from '../../config/studentForm';
import useStudentEntry from '../../hooks/useStudentEntry';
import { Inputs, Tracker } from './FormControls';
import SectionInputs from './SectionInputs';
import StudentCustomFields from './StudentCustomFields';
import StudentDocuments, { checklist } from './StudentDocuments';
import EntrySummary from './EntrySummary';
import ProfileSectionForm from './ProfileSectionForm';
import fields from './StudentFields.module.css';
import styles from './StudentDirectory.module.css';

function Review({ student, className, matches = [], reason, open }) {
  const { parent, firstName, middleName, lastName, gender, dateOfBirth, admissionNumber } = student;
  const details = [
    ['Student', [firstName, middleName, !student.singleName && lastName].filter(Boolean).join(' ')], ['Date of birth', dateOfBirth],
    ['Gender', formatLabel(gender)], ['Class or course', className], ['Admission number', admissionNumber],
    ...(parent ? [['Main contact', [parent.fullName, formatLabel(parent.relationship)].filter(Boolean).join(' · ')],
      ['Mobile', parent.mobile ? `•••• ${parent.mobile.slice(-4)}` : null]] : [])
  ];
  return <>
    <dl className={fields.grid}>{details.map(([label, value]) => <div key={label}>
      <dt className={fields.caption}>{label}</dt><dd>{value || '—'}</dd>
    </div>)}</dl>
    {matches.length > 0 && <section className={styles.warning}>
      <h2>Possible duplicate</h2>
      {matches.map(match => <p key={match.id}>{match.fullName} · {match.studentCode} · {match.standardName}
        {open && <button className={fields.secondary} onClick={() => open(match)}>Open existing student</button>}</p>)}
      <label>Why is this a different student?<textarea ref={reason} required maxLength={500} rows={2} /></label>
    </section>}
  </>;
}

export default function AddStudentForm({ slug, classes, sections, canExport, access, initial, onBack }) {
  const router = useRouter();
  const back = onBack || (() => router.replace(studentUrl(slug)));
  const form = useStudentEntry({ slug, classes, sections, initial, back });
  const { entry, steps, editable, short, move, change, busy, pending, review, created } = form;
  const [existing, setExisting] = useState(null);
  const [options, setOptions] = useState(null);
  const [retry, setRetry] = useState(0);
  const reason = useRef(null);
  const heading = useRef(null);
  const current = review ? 'review' : entry.step;
  const index = steps.findIndex(s => s.path === current);
  const last = index === steps.length - 1;
  const blocked = busy || pending;
  const className = classes.find(c => c.id === entry.student.standardId)?.name;
  const name = [entry.student.firstName, entry.student.middleName, !entry.student.singleName && entry.student.lastName].filter(Boolean).join(' ');
  useEffect(() => {
    if (short) return;
    let live = true;
    studentService.draftOptions(slug).then(data => { if (live) setOptions(data); }).catch(() => { if (live) setOptions(false); });
    return () => { live = false; };
  }, [slug, retry, short]);
  useEffect(() => {
    heading.current?.focus({ preventScroll: true });
    heading.current?.scrollIntoView({ block: 'nearest', behavior: 'instant' });
  }, [current]);

  function section(path) {
    const part = entry.sections[path];
    return <SectionInputs path={path} access={access} patch={part?.data} change={(key, value) => change(path, key, value)}
      minimal={!editable.includes(path)} />;
  }
  if (created || existing) return <div className={fields.panel}>
    {created && <p role="status">Student saved. {created.studentCode}</p>}
    {sections.length ? <ProfileSectionForm slug={slug} sections={sections} access={access} student={created || existing} canExport={canExport} onBack={existing ? () => setExisting(null) : back} />
      : <button className={fields.secondary} onClick={back}>Back to list</button>}
  </div>;
  if (!classes.length) return <p role="status">Ask your school administrator to add a class or course.</p>;
  if (!short && !options) return options === false ? <button className={fields.secondary} onClick={() => setRetry(n => n + 1)}>Retry form</button> : <p role="status">Loading form…</p>;
  return <div className={fields.panel}>
    <h1 ref={heading} tabIndex={-1}>{review ? 'Review details' : 'Add student'}</h1>
    <div className={fields.context}>
      <span>{review ? 'Final review' : `Step ${index + 1} of ${steps.length}`}</span>
      <span className={fields.studentName}>{name || 'New student'}{className && ` · ${className}`}</span>
      <span role="status">{busy ? 'Saving…' : form.dirty ? 'Unsaved changes' : entry.version != null ? 'Draft saved' : 'New draft'}</span>
    </div>
    <Tracker steps={[...steps, { path: 'review', label: 'Review' }]} saved={entry.saved} current={current} disabled={blocked} onSelect={move} />
    <fieldset className={fields.editor} key={current} disabled={busy} aria-busy={busy}>
      {review ? <>
        <Review {...review} reason={reason} open={sections.length ? setExisting : null} className={className} />
        {!short && <EntrySummary entry={entry} steps={steps} options={options} edit={move} />}
      </> : <>
        {current === 'personal' && <><h2>Student details</h2>
          <p>Required to save: first name, last name unless Single name is selected, date of birth, gender and class or course.</p>
          <Inputs fields={[...identity, ['standardId', 'Class or course', classes], ['admissionNumber', 'Admission number (optional)', 'text', 50]]}
            patch={entry.student} change={(k, v) => change('student', k, v)} />
          {short && section('parents')}
        </>}
        {current === 'documents' && <StudentDocuments items={checklist(options.types, entry.files, entry.sections)} access={access} editable
          busy={busy} setBusy={form.setBusy} onPending={form.setPending} onUpload={async (type, body) => {
            const draft = await form.persist(current);
            body.set('version', draft.version);
            form.attached(await studentService.upload(slug, draft, type, body));
          }} onRemove={async type => form.attached(await studentService.detach(slug, entry.reference, type, entry.version))} />}
        {(editable.includes(current) || current === 'parents') && section(current)}
        {[current, ...(current === 'personal' ? ['custom'] : [])].map(path => <StudentCustomFields key={path}
          answers={(options?.fields || []).filter(f => f.section === (path === 'custom' ? 'CUSTOM' : steps[index].value))
            .map(field => ({ field, value: field.defaultValue, suggested: field.defaultValue != null }))}
          changes={entry.sections[path]?.customValues || {}} onChange={(k, v) => change(path, k, v, true)}
          isDisabled={path === 'health' && !entry.sections.health?.data.emergencyTreatmentConsent} />)}
        <details className={fields.preview}><summary>Review section</summary>
          {current === 'personal' && <Review className={className} student={{ ...entry.student,
            parent: short ? entry.sections.parents?.data.parents?.find(person => person.primary) : null }} />}
          {!short && <EntrySummary entry={entry} steps={[steps[index]]} options={options} />}
          <button type="button" className={fields.secondary} onClick={event => {
            event.currentTarget.closest('details').open = false;
            heading.current.focus();
          }}>Edit section</button>
        </details>
      </>}
    </fieldset>
    <div className={fields.feedback}>
      {form.error && <span role="alert">{form.error}</span>}
      {pending && <span role="status">Save or cancel the file before continuing.</span>}
    </div>
    <fieldset disabled={blocked}><div className={fields.footer}>
      <button className={fields.secondary} onClick={() => {
        if (review) move(entry.step);
        else if (index) move(steps[index - 1].path);
        else if (!form.dirty || window.confirm('Discard unsaved changes?')) back();
      }}>{review ? 'Edit details' : index ? 'Previous' : 'Back to list'}</button>
      <button className={fields.secondary} onClick={() => move('exit')}>Save and exit</button>
      {!review && !last && <button className={fields.secondary} onClick={() => move('review')}>Review now</button>}
      <button className={fields.action} onClick={() => review ? form.submit(reason.current?.value.trim()) : move(last ? 'review' : steps[index + 1].path)}>
        {review ? 'Save student' : last ? 'Review details' : 'Save and next'}
      </button>
    </div></fieldset>
  </div>;
}
