import { useState } from 'react';
import { studentService } from '../../services/studentService';
import ProfileSectionForm from './ProfileSectionForm';
import StudentReportActions from './StudentReportActions';
import styles from './StudentFields.module.css';

export default function StudentProfileFields({ slug, sections, isList, canExport }) {
  const [query, setQuery] = useState('');
  const [result, setResult] = useState(null);
  const [student, setStudent] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState('');

  async function search(page) {
    setIsLoading(true);
    setError('');
    try {
      setResult(await studentService.search(slug, query.trim(), page));
    } catch (err) {
      setError(err.message);
      setResult(null);
    } finally {
      setIsLoading(false);
    }
  }

  if (student) {
    return <ProfileSectionForm slug={slug} student={student} sections={sections} canExport={canExport}
      onBack={() => setStudent(null)} />;
  }

  return (
    <>
      <h1>{isList ? 'All students' : 'Student profile'}</h1>
      <form className={styles.row} onSubmit={event => { event.preventDefault(); search(0); }}>
        <input aria-label="Student name or code" placeholder="Student name or code" value={query}
          disabled={isLoading} onChange={event => { setQuery(event.target.value); setResult(null); }} />
        <button className={styles.action} disabled={isLoading}>{isLoading ? 'Searching…' : 'Search'}</button>
      </form>
      {error && <p role="alert">{error}</p>}
      {result && !result.content.length && <p role="status">No students found.</p>}
      {result?.content.map(entry => (
        <div className={styles.row} key={entry.id}>
          <div><strong>{entry.fullName}</strong><small>{entry.studentCode} · {entry.standardName}</small></div>
          <button className={styles.secondary} disabled={isLoading} onClick={() => setStudent(entry)}>Open profile</button>
          {canExport && !isLoading && <StudentReportActions slug={slug} student={entry} sections={sections} />}
        </div>
      ))}
      {result?.totalPages > 1 && <div className={styles.row}>
        <button className={styles.secondary} disabled={isLoading || result.page === 0}
          onClick={() => search(result.page - 1)}>Previous</button>
        <span>Page {result.page + 1} of {result.totalPages}</span>
        <button className={styles.secondary} disabled={isLoading || result.page + 1 >= result.totalPages}
          onClick={() => search(result.page + 1)}>Next</button>
      </div>}
    </>
  );
}
