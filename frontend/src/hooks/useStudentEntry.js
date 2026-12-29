import { useEffect, useState } from 'react';
import { studentService } from '../services/studentService';
import { STUDENT_SECTIONS } from '../config/studentSections';

const blank = { student: { singleName: false }, sections: {}, saved: [], step: 'personal', files: [] };
const core = ['relationship', 'mobile', 'fullName'];
function parentOf(sections) {
  const main = sections.parents?.data.parents?.find(person => person.primary);
  return main && Object.fromEntries(core.map(key => [key, main[key]?.trim() || undefined]));
}
function minimum(student, classes) {
  const { firstName, middleName, lastName, singleName, dateOfBirth, gender, standardId, parent } = student;
  if (!firstName || (!lastName && !singleName)) return 'Enter the student’s first and last name or select Single name.';
  const names = [firstName, middleName, lastName].filter(Boolean);
  if (names.some(name => !/^[\p{L}\p{M}][\p{L}\p{M} '.-]*$/u.test(name))) return 'Use letters, spaces, hyphen or apostrophe in names.';
  if (names.join(' ').length > 300) return 'Full name cannot exceed 300 characters.';
  if (!dateOfBirth || dateOfBirth >= new Date().toLocaleDateString('sv-SE')) return 'Enter a date of birth in the past.';
  if (!gender || !classes.some(c => c.id === standardId)) return 'Select gender and an active class or course.';
  if (!parent?.relationship || !parent.fullName) return 'Enter the main contact name and relationship.';
  if (!/^\+?[0-9]{7,20}$/.test(parent.mobile?.replace(/[ -]/g, '') || '')) return 'Enter a valid mobile number.';
}

export default function useStudentEntry({ slug, classes, sections, initial, back }) {
  const editable = sections.filter(s => s.canEdit).map(s => s.path);
  const short = !editable.length;
  const steps = STUDENT_SECTIONS.filter(s => s.path !== 'custom' && (editable.includes(s.path) || s.path === 'personal' || (!short && s.path === 'parents')));
  const [entry, setEntry] = useState(() => {
    if (!initial) return blank;
    const { entry, reference, version, files } = initial;
    const data = { ...entry.sections };
    if (!data.parents && entry.student.parent) data.parents = { data: { parents: [{ ...entry.student.parent, primary: true }] } };
    return { ...entry, sections: data, reference, version, files, step: steps.some(s => s.path === entry.step) ? entry.step : 'personal' };
  });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [dirty, setDirty] = useState(false);
  const [pending, setPending] = useState(false);
  const [review, setReview] = useState(null);
  const [created, setCreated] = useState(null);
  const { step } = entry;
  useEffect(() => {
    if ((!dirty && !pending) || created) return;
    const warn = e => { e.preventDefault(); e.returnValue = true; };
    window.addEventListener('beforeunload', warn);
    return () => window.removeEventListener('beforeunload', warn);
  }, [dirty, pending, created]);

  function change(path, key, value, custom = false) {
    const next = { ...entry, saved: entry.saved.filter(item => item !== step) };
    if (path === 'student') next.student = { ...entry.student, [key]: value };
    else {
      const part = entry.sections[path] || { data: {} };
      const field = custom ? 'customValues' : 'data';
      const values = { ...part[field], [key]: value };
      if (value === undefined || (!custom && value === null)) delete values[key];
      const updated = { ...part, [field]: values };
      if (!custom && key === 'governmentIdConsent' && !value) delete values.governmentId;
      if (!custom && key === 'emergencyTreatmentConsent' && value !== true) {
        if ((Object.keys(part.data).length > 1 || Object.keys(part.customValues || {}).length) && !window.confirm('Remove unsaved medical answers from this draft?')) return;
        updated.data = value === false ? { emergencyTreatmentConsent: false } : {};
        delete updated.customValues;
      }
      next.sections = { ...entry.sections, [path]: updated };
    }
    setDirty(true);
    setError('');
    setEntry(next);
  }

  async function persist(target, checking) {
    const reference = entry.reference || crypto.randomUUID();
    const student = { ...entry.student, parent: parentOf(entry.sections) };
    for (const key of ['firstName', 'middleName', 'lastName', 'admissionNumber']) student[key] = student[key]?.trim() || undefined;
    if (student.singleName) student.lastName = undefined;
    if (checking) {
      const issue = minimum(student, classes);
      if (issue) throw new Error(issue);
    }
    const parts = Object.fromEntries(Object.entries(entry.sections).filter(([path]) => editable.includes(path)));
    const people = parts.parents?.data.parents;
    if (people) {
      const roles = people.map(p => p.relationship).filter(Boolean);
      if (new Set(roles).size !== roles.length) throw new Error('Choose a different relationship for each contact.');
      parts.parents = { ...parts.parents, data: { ...parts.parents.data, parents: people.map(p => p.primary ? { ...p, ...student.parent } : p) } };
    }
    const hasProgress = step === 'documents' ? entry.files.length || Object.keys(parts.documents?.customValues || {}).length : dirty;
    const saved = entry.saved.filter(path => path !== 'documents' || step !== 'documents' || hasProgress);
    if (hasProgress && !saved.includes(step)) saved.push(step);
    const body = { version: entry.version, student, sections: parts, saved, step: target };
    setEntry(prev => ({ ...prev, reference }));
    const result = await studentService.saveDraft(slug, reference, body);
    setEntry(prev => ({ ...prev, reference, saved, version: result.version }));
    setDirty(false);
    return { reference, version: result.version, student };
  }

  async function move(target) {
    if (busy || pending) return;
    setError('');
    if (review) {
      if (target === 'exit') return back();
      setReview(null);
      setEntry(prev => ({ ...prev, step: target }));
      return;
    }
    setBusy(true);
    try {
      const checking = target === 'review';
      const next = checking || target === 'exit' ? step : target;
      const draft = await persist(next, checking);
      if (target === 'exit') return back();
      if (checking) setReview({ ...draft, matches: await studentService.checkDuplicates(slug, draft.student) });
      else { setReview(null); setEntry(prev => ({ ...prev, step: next })); }
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  async function submit(reason) {
    if (busy) return;
    if (review.matches.length && !reason) return setError('Enter a reason to continue.');
    setBusy(true); setError('');
    try { setCreated(await studentService.submit(slug, review.reference, review.version, reason || undefined)); }
    catch (e) {
      setError(e.message);
      if (/admission number/i.test(e.message)) { setReview(null); setEntry(prev => ({ ...prev, step: 'personal' })); }
    } finally { setBusy(false); }
  }
  function attached(result) { setEntry(prev => ({ ...prev, files: result.files, version: result.version })); }
  return { steps, editable, short, entry, busy, setBusy, pending, setPending, error, change, dirty, move, submit, persist, attached, review, created };
}
