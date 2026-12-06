import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api/client.js';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import FeeFields from '../components/FeeFields.jsx';
import Spinner from '../components/Spinner.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { formatAmount, validateAmount, validateDescription } from '../utils.js';

const EMPTY = { category: '', description: '', amount: '' };

function validateFee(values) {
  const e = {};
  if (!values.category) e.category = 'Fee category is required';
  const d = validateDescription(values.description); if (d) e.description = d;
  const a = validateAmount(values.amount); if (a) e.amount = a;
  return e;
}

export default function AddFeePage() {
  const toast = useToast();
  const [params, setParams] = useSearchParams();
  const mode = params.get('mode') === 'domain' ? 'domain' : 'student';

  const [domains, setDomains] = useState([]);
  const [students, setStudents] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([api.domains(), api.students(), api.categories()])
      .then(([d, s, c]) => { setDomains(d); setStudents(s); setCategories(c); })
      .catch((e) => toast.error(e.message))
      .finally(() => setLoading(false));
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const switchMode = (m) => setParams({ mode: m }, { replace: true });

  return (
    <>
      <ul className="nav nav-pills mode-tabs mb-3" role="tablist">
        <li className="nav-item">
          <button className={`nav-link ${mode === 'student' ? 'active' : ''}`} role="tab" aria-selected={mode === 'student'} onClick={() => switchMode('student')}>
            <i className="bi bi-person me-2" />Individual student
          </button>
        </li>
        <li className="nav-item">
          <button className={`nav-link ${mode === 'domain' ? 'active' : ''}`} role="tab" aria-selected={mode === 'domain'} onClick={() => switchMode('domain')}>
            <i className="bi bi-diagram-3 me-2" />Entire domain
          </button>
        </li>
      </ul>

      {loading ? <Spinner /> : mode === 'student'
        ? <StudentFeeForm key="s" students={students} domains={domains} categories={categories} initialStudentId={params.get('studentId')} />
        : <DomainFeeForm key="d" domains={domains} students={students} categories={categories} />}
    </>
  );
}

// ----------------------------------------------------------------- Method 1
function StudentFeeForm({ students, domains, categories, initialStudentId }) {
  const toast = useToast();
  const [domainFilter, setDomainFilter] = useState('');
  const [search, setSearch] = useState('');
  const [studentId, setStudentId] = useState(initialStudentId || '');
  const [values, setValues] = useState(EMPTY);
  const [errors, setErrors] = useState({});
  const [saving, setSaving] = useState(false);
  const [lastCreated, setLastCreated] = useState(null);

  const filtered = useMemo(() => students.filter((s) =>
    (!domainFilter || String(s.domainId) === domainFilter) &&
    (!search || `${s.name} ${s.rollNumber}`.toLowerCase().includes(search.toLowerCase()))), [students, domainFilter, search]);
  const selected = students.find((s) => String(s.id) === String(studentId));

  const submit = async (e) => {
    e.preventDefault();
    const errs = validateFee(values);
    if (!selected) errs.student = 'Select a student';
    setErrors(errs);
    if (Object.keys(errs).length) return;
    setSaving(true);
    try {
      const fee = await api.createStudentFee({
        studentId: selected.id, category: values.category, description: values.description.trim(), amount: values.amount,
      });
      toast.success(`Fee of ${formatAmount(fee.amount)} added to ${fee.studentName} (${fee.rollNumber})`);
      setLastCreated(fee);
      setValues(EMPTY);
    } catch (err) {
      toast.error(err.message, err.details);
    } finally {
      setSaving(false);
    }
  };

  return (
    <form className="card" onSubmit={submit} noValidate>
      <div className="card-header bg-white">
        <div className="fw-semibold">Add fee to an individual student</div>
        <div className="small text-secondary">The fee is recorded against the selected student only.</div>
      </div>
      <div className="card-body">
        <h6 className="section-label">1. Select student</h6>
        <div className="row g-2 mb-2">
          <div className="col-md-4">
            <select className="form-select" value={domainFilter} onChange={(e) => setDomainFilter(e.target.value)} aria-label="Filter students by domain">
              <option value="">All domains</option>
              {domains.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
            </select>
          </div>
          <div className="col-md-8">
            <input className="form-control" placeholder="Search by name or roll number…" value={search} onChange={(e) => setSearch(e.target.value)} aria-label="Search students" />
          </div>
        </div>
        <select className={`form-select ${errors.student ? 'is-invalid' : ''}`} size={6} value={studentId}
                onChange={(e) => { setStudentId(e.target.value); setErrors({ ...errors, student: undefined }); }} aria-label="Student">
          {filtered.map((s) => <option key={s.id} value={s.id}>{s.rollNumber} — {s.name} ({s.domainName})</option>)}
        </select>
        <div className="invalid-feedback">{errors.student}</div>
        {filtered.length === 0 && <div className="small text-secondary mt-1">No students match.</div>}

        {selected && (
          <div className="selected-student mt-3">
            <i className="bi bi-person-badge fs-4 text-primary" />
            <div><div className="small text-secondary">Student name</div><div className="fw-semibold">{selected.name}</div></div>
            <div><div className="small text-secondary">Roll number</div><div className="fw-semibold"><code className="text-dark">{selected.rollNumber}</code></div></div>
            <div><div className="small text-secondary">Domain</div><div className="fw-semibold">{selected.domainName}</div></div>
            <Link to={`/students/${selected.id}/fees`} className="ms-auto small">View existing fees</Link>
          </div>
        )}

        <h6 className="section-label mt-4">2. Fee details</h6>
        <FeeFields values={values} errors={errors} categories={categories} onChange={setValues} disabled={saving} />

        {lastCreated && (
          <div className="alert alert-success mt-4 mb-0 d-flex align-items-center gap-2">
            <i className="bi bi-check-circle-fill" />
            <div>Saved <strong>{lastCreated.description}</strong> ({formatAmount(lastCreated.amount)}) for {lastCreated.studentName}.</div>
            <Link to={`/students/${lastCreated.studentId}/fees`} className="ms-auto">View student's fees</Link>
          </div>
        )}
      </div>
      <div className="card-footer bg-white d-flex justify-content-end gap-2">
        <Link to="/fees" className="btn btn-outline-secondary">Cancel</Link>
        <button type="submit" className="btn btn-primary" disabled={saving}>
          {saving ? <><span className="spinner-border spinner-border-sm me-2" />Saving…</> : <><i className="bi bi-check2 me-1" />Save fee</>}
        </button>
      </div>
    </form>
  );
}

// ----------------------------------------------------------------- Method 2
function DomainFeeForm({ domains, students, categories }) {
  const toast = useToast();
  const [domainId, setDomainId] = useState('');
  const [values, setValues] = useState(EMPTY);
  const [skipExisting, setSkipExisting] = useState(false);
  const [errors, setErrors] = useState({});
  const [confirming, setConfirming] = useState(false);
  const [saving, setSaving] = useState(false);
  const [result, setResult] = useState(null);
  const [conflict, setConflict] = useState(null);

  const domain = domains.find((d) => String(d.id) === domainId);
  const domainStudents = students.filter((s) => String(s.domainId) === domainId);

  const review = (e) => {
    e.preventDefault();
    const errs = validateFee(values);
    if (!domain) errs.domain = 'Select a domain';
    else if (domain.studentCount === 0) errs.domain = `"${domain.name}" has no students — there is nobody to assign this fee to.`;
    setErrors(errs);
    if (Object.keys(errs).length === 0) setConfirming(true);
  };

  const apply = async () => {
    setSaving(true);
    setConflict(null);
    try {
      const res = await api.createDomainFee({
        domainId: domain.id, category: values.category, description: values.description.trim(), amount: values.amount, skipExisting,
      });
      setResult(res);
      toast.success(`Fee added to ${res.createdCount} student${res.createdCount === 1 ? '' : 's'} of ${res.domainName}`);
      setValues(EMPTY);
      setSkipExisting(false);
    } catch (err) {
      if (err.status === 409) setConflict(err);
      toast.error(err.message);
    } finally {
      setSaving(false);
      setConfirming(false);
    }
  };

  return (
    <>
      <form className="card" onSubmit={review} noValidate>
        <div className="card-header bg-white">
          <div className="fw-semibold">Add fee to an entire domain</div>
          <div className="small text-secondary">One fee record is created for <strong>every</strong> student of the selected domain, in a single all-or-nothing transaction.</div>
        </div>
        <div className="card-body">
          <h6 className="section-label">1. Select domain</h6>
          <div className="row g-3">
            <div className="col-md-5">
              <select className={`form-select ${errors.domain ? 'is-invalid' : ''}`} value={domainId}
                      onChange={(e) => { setDomainId(e.target.value); setErrors({ ...errors, domain: undefined }); setResult(null); setConflict(null); }} aria-label="Domain">
                <option value="">Select domain…</option>
                {domains.map((d) => <option key={d.id} value={d.id}>{d.name} ({d.studentCount} students)</option>)}
              </select>
              <div className="invalid-feedback">{errors.domain}</div>
            </div>
            <div className="col-md-7">
              {domain && (
                <div className="domain-preview">
                  <div className="small fw-semibold mb-1">{domainStudents.length} student{domainStudents.length === 1 ? '' : 's'} will receive this fee</div>
                  {domainStudents.length === 0
                    ? <div className="small text-danger">This domain has no students.</div>
                    : <div className="d-flex flex-wrap gap-1">{domainStudents.map((s) => <span key={s.id} className="badge bg-light text-dark border" title={s.name}>{s.rollNumber}</span>)}</div>}
                </div>
              )}
            </div>
          </div>

          <h6 className="section-label mt-4">2. Fee details</h6>
          <FeeFields values={values} errors={errors} categories={categories} onChange={setValues} disabled={saving} />

          <div className="form-check mt-3">
            <input className="form-check-input" type="checkbox" id="skip-existing" checked={skipExisting} onChange={(e) => setSkipExisting(e.target.checked)} />
            <label className="form-check-label" htmlFor="skip-existing">
              Skip students who already have this fee
              <span className="d-block small text-secondary">If unchecked, the whole request is rejected when any student already has a fee with the same category and description.</span>
            </label>
          </div>

          {conflict && (
            <div className="alert alert-warning mt-3 mb-0">
              <div className="fw-semibold"><i className="bi bi-exclamation-triangle me-1" />Duplicate fee — nothing was saved</div>
              <div className="small">{conflict.message}</div>
              {conflict.details?.length > 0 && <div className="small mt-1">Already assigned to: {conflict.details.join(', ')}</div>}
            </div>
          )}

          {result && (
            <div className="alert alert-success mt-3 mb-0">
              <div className="fw-semibold"><i className="bi bi-check-circle-fill me-1" />
                Created {result.createdCount} fee record{result.createdCount === 1 ? '' : 's'} for {result.domainName}
              </div>
              {result.skippedCount > 0 && <div className="small">Skipped {result.skippedCount} student(s) who already had it: {result.skippedRollNumbers.join(', ')}</div>}
              <Link to={`/fees?domainId=${result.domainId}`} className="small">View fee records of {result.domainName} →</Link>
            </div>
          )}
        </div>
        <div className="card-footer bg-white d-flex justify-content-end gap-2">
          <Link to="/fees" className="btn btn-outline-secondary">Cancel</Link>
          <button type="submit" className="btn btn-primary" disabled={saving}><i className="bi bi-diagram-3 me-1" />Review &amp; apply to domain</button>
        </div>
      </form>

      <ConfirmDialog open={confirming} title="Apply fee to entire domain?" variant="primary" confirmLabel="Apply fee"
                     busy={saving} onConfirm={apply} onCancel={() => setConfirming(false)}>
        {domain && (
          <>
            <p>A separate fee record will be created for <strong>each of the {domain.studentCount} students</strong> in <strong>{domain.name}</strong>.</p>
            <dl className="row small mb-0">
              <dt className="col-4">Category</dt><dd className="col-8">{categories.find((c) => c.code === values.category)?.label}</dd>
              <dt className="col-4">Description</dt><dd className="col-8">{values.description.trim()}</dd>
              <dt className="col-4">Amount each</dt><dd className="col-8">{formatAmount(values.amount)}</dd>
              <dt className="col-4">Total</dt><dd className="col-8 fw-semibold">{formatAmount(Number(values.amount) * domain.studentCount)}</dd>
              <dt className="col-4">Duplicates</dt><dd className="col-8">{skipExisting ? 'Skip students who already have it' : 'Reject the whole request'}</dd>
            </dl>
          </>
        )}
      </ConfirmDialog>
    </>
  );
}
