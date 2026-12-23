import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/client.js';
import FeeFields from '../components/FeeFields.jsx';
import Spinner from '../components/Spinner.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { formatAmount, formatDate, validateAmount, validateDescription } from '../utils.js';

export default function EditFeePage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const [fee, setFee] = useState(null);
  const [categories, setCategories] = useState([]);
  const [values, setValues] = useState(null);
  const [errors, setErrors] = useState({});
  const [saving, setSaving] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [latest, setLatest] = useState(null);             // newer copy of the record, after a rejected stale edit

  const show = (f) => {
    setFee(f);
    setValues({ category: f.category, description: f.description, amount: String(f.amount) });
    setLatest(null);
  };

  useEffect(() => {
    Promise.all([api.fee(id), api.categories()])
      .then(([f, c]) => {
        show(f);
        setCategories(c);
      })
      .catch((e) => setLoadError(e.message));
  }, [id]);

  if (loadError) return <div className="alert alert-danger">{loadError} <Link to="/fees">Back to fee records</Link></div>;
  if (!fee) return <Spinner label="Loading fee record…" />;

  const unchanged = values.category === fee.category && values.description.trim() === fee.description
    && Number(values.amount) === Number(fee.amount);

  const submit = async (e) => {
    e.preventDefault();
    const errs = {};
    if (!values.category) errs.category = 'Fee category is required';
    const d = validateDescription(values.description); if (d) errs.description = d;
    const a = validateAmount(values.amount); if (a) errs.amount = a;
    setErrors(errs);
    if (Object.keys(errs).length) return;
    setSaving(true);
    try {
      const updated = await api.updateFee(fee.id, { category: values.category, description: values.description.trim(), amount: values.amount, version: fee.version });
      toast.success(`Updated fee for ${updated.studentName} (${updated.rollNumber})`);
      navigate(-1);
    } catch (err) {
      toast.error(err.message, err.details);
      if (err.status === 409) {
        // either a duplicate fee or a stale edit; only the latter comes with a newer version
        const current = await api.fee(fee.id).catch(() => null);
        if (current && current.version !== fee.version) setLatest(current);
      }
    } finally {
      setSaving(false);
    }
  };

  return (
    <form className="card" onSubmit={submit} noValidate style={{ maxWidth: 900 }}>
      <div className="card-header bg-white">
        <div className="fw-semibold">Edit fee record #{fee.id}</div>
        <div className="small text-secondary">Only this record is changed{fee.assignmentScope === 'DOMAIN' ? ' — copies of this domain-wide fee held by other students are not affected' : ''}.</div>
      </div>
      <div className="card-body">
        <div className="selected-student mb-4">
          <i className="bi bi-person-badge fs-4 text-primary" />
          <div><div className="small text-secondary">Student name</div><div className="fw-semibold">{fee.studentName}</div></div>
          <div><div className="small text-secondary">Roll number</div><div className="fw-semibold"><code className="text-dark">{fee.rollNumber}</code></div></div>
          <div><div className="small text-secondary">Domain</div><div className="fw-semibold">{fee.domainName}</div></div>
          <div className="ms-auto text-end small text-secondary">
            Created {formatDate(fee.createdAt)} by {fee.createdBy}
            {fee.updatedAt && <div>Last updated {formatDate(fee.updatedAt)}</div>}
          </div>
        </div>
        {latest && (
          <div className="alert alert-warning d-flex flex-wrap align-items-center gap-2" role="alert">
            <div>This record was changed while you were editing. It is now {latest.categoryLabel} · {latest.description} · {formatAmount(latest.amount)}.</div>
            <button type="button" className="btn btn-sm btn-outline-secondary ms-auto" onClick={() => show(latest)}>Load latest values</button>
          </div>
        )}
        <FeeFields values={values} errors={errors} categories={categories} onChange={setValues} disabled={saving} />
        {!unchanged && (
          <div className="small text-secondary mt-3">
            <i className="bi bi-info-circle me-1" />Current amount: {formatAmount(fee.amount)}
          </div>
        )}
      </div>
      <div className="card-footer bg-white d-flex justify-content-end gap-2">
        <button type="button" className="btn btn-outline-secondary" onClick={() => navigate(-1)}>Cancel</button>
        <button type="submit" className="btn btn-primary" disabled={saving || unchanged}>
          {saving ? <><span className="spinner-border spinner-border-sm me-2" />Saving…</> : <><i className="bi bi-check2 me-1" />Save changes</>}
        </button>
      </div>
    </form>
  );
}
