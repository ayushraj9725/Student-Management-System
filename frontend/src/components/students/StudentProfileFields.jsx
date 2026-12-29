import { Fragment, useEffect, useState } from 'react';
import { FileText } from 'lucide-react';
import { studentService } from '../../services/studentService';
import ProfileSectionForm from './ProfileSectionForm';
import AddStudentForm from './AddStudentForm';
import StudentDrafts from './StudentDrafts';
import StudentReportActions from './StudentReportActions';
import styles from './StudentFields.module.css';
import directory from './StudentDirectory.module.css';
import { STATUS_LABELS } from './StudentFilters';
import { AddStudentLink } from './StudentOverview';

export default function StudentProfileFields({ slug, access, classes, sections, isReport, filters, toolbar, canExport, canCreate, isReadOnly }) {
  const [draft, setDraft] = useState(null);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [student, setStudent] = useState(null);
  const [exportId, setExportId] = useState(null);
  const [revision, setRevision] = useState(0);
  const { status, standardId, section, q } = filters;
  const title = isReport ? 'Completion report' : 'Students';
  const columns = ['Student', ...(isReport ? [] : ['Admission no.']), 'Class / course', 'Status', 'Completion',
    ...(isReport ? ['Missing items'] : canExport ? ['Actions'] : [])];
  const reportSections = sections.filter(s => section ? s.path === section : s.path !== 'health');

  useEffect(() => {
    if (student || draft) return;
    const controller = new AbortController();
    const { signal } = controller;
    studentService.list(slug, { page, isReport, status, standardId, section, q }, signal).then(data => {
      if (signal.aborted) return;
      if (page && page >= data.totalPages) setPage(Math.max(0, data.totalPages - 1));
      else setResult(data);
    }).catch(() => { if (!signal.aborted) setResult(false); });
    return () => controller.abort();
  }, [slug, page, isReport, status, standardId, section, q, student, revision, draft]);

  function changePage(next) {
    setExportId(null);
    setResult(null);
    setPage(next);
  }

  if (draft && canCreate) {
    const close = () => { changePage(page); setDraft(null); };
    return draft === true ? <StudentDrafts slug={slug} resume={setDraft} close={close} />
      : <AddStudentForm initial={draft} slug={slug} access={access} classes={classes.filter(c => c.active)} sections={sections} canExport={canExport} onBack={close} />;
  }
  if (student) {
    return <div className={styles.panel}><ProfileSectionForm slug={slug} access={access} student={student.entry} sections={sections}
      canExport={canExport} initialSection={student.initialSection} isReadOnly={isReadOnly}
      onBack={() => { changePage(page); setStudent(null); }} /></div>;
  }

  return (
    <div className={styles.panel}>
      <div className={directory.heading}>
        <h1>{title} {result && <span>{result.totalElements.toLocaleString('en-IN')}</span>}</h1>
        {!isReport && canCreate && <div className={directory.actions}>
          <button className={styles.secondary} onClick={() => setDraft(true)}>Drafts</button><AddStudentLink slug={slug} />
        </div>}
      </div>
      {toolbar}
      {result === null && <p role="status">Loading students…</p>}
      {result === false && <p role="alert">Could not load students. <button className={styles.secondary}
        onClick={() => { setResult(null); setRevision(value => value + 1); }}>Try again</button></p>}
      {result && !result.content.length && <p role="status">{isReport ? 'No outstanding items for these filters.'
        : q || status || standardId ? 'No students match these filters.' : 'No students have been added.'}</p>}
      {result?.content?.length > 0 && <table className={directory.table} aria-label={title}>
        <thead><tr>{columns.map(label => <th key={label} scope="col">{label}</th>)}</tr></thead>
        <tbody>{result.content.map(entry => {
          const gaps = isReport ? reportSections.filter(s => entry.sections[s.path]?.missingItems.length) : [];
          const isExpanded = exportId === entry.id;
          return <Fragment key={entry.id}>
            <tr>
              <th scope="row">{sections.length ? <button className={directory.textButton}
                onClick={() => setStudent({ entry, initialSection: gaps[0]?.value })}>{entry.fullName}</button> : entry.fullName}
                <small>{entry.studentCode}</small></th>
              {!isReport && <td data-label="Admission no.">{entry.admissionNumber || '—'}</td>}
              <td data-label="Class / course">{entry.standardName}</td>
              <td data-label="Status"><span className={directory.badge} data-active={entry.status === 'ACTIVE'}>{STATUS_LABELS[entry.status]}</span></td>
              <td data-label="Completion"><span className={directory.progress}>
                <progress max="100" value={entry.completionPercent} aria-label="Profile completion" />{entry.completionPercent}%
              </span></td>
              {isReport ? <td data-label="Missing items"><div>{gaps.map(gap => <details key={gap.path}>
                <summary>{gap.label} ({entry.sections[gap.path].missingItems.length})</summary>
                <ul>{entry.sections[gap.path].missingItems.map((label, i) => <li key={i}>{label}</li>)}</ul>
                <button className={directory.textButton} onClick={() => setStudent({ entry, initialSection: gap.value })}>Review {gap.label}</button>
              </details>)}</div></td> : canExport && <td data-label="Actions">
                <button className={directory.textButton} aria-expanded={isExpanded} onClick={() => setExportId(isExpanded ? null : entry.id)}>
                  <FileText size={15} aria-hidden />Export</button></td>}
            </tr>
            {isExpanded && canExport && <tr><td colSpan={columns.length}>
              <div className={styles.row}><StudentReportActions slug={slug} student={entry} sections={sections} /></div>
            </td></tr>}
          </Fragment>;
        })}</tbody>
      </table>}
      {result?.totalPages > 1 && <div className={directory.pagination}>
        <button className={styles.secondary} disabled={!page} onClick={() => changePage(page - 1)}>Previous</button>
        <span>Page {page + 1} of {result.totalPages}</span>
        <button className={styles.secondary} disabled={page + 1 >= result.totalPages} onClick={() => changePage(page + 1)}>Next</button>
      </div>}
    </div>
  );
}
