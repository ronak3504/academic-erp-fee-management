import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api/client.js';
import FeeTable from '../components/FeeTable.jsx';
import Spinner from '../components/Spinner.jsx';
import { useToast } from '../context/ToastContext.jsx';

const FILTER_KEYS = ['studentName', 'rollNumber', 'domainId', 'category'];

export default function FeeRecordsPage() {
  const toast = useToast();
  const [searchParams, setSearchParams] = useSearchParams();
  const filters = Object.fromEntries(FILTER_KEYS.map((k) => [k, searchParams.get(k) || '']));
  const [inputs, setInputs] = useState(filters);           // text inputs (debounced into the URL)
  const [domains, setDomains] = useState([]);
  const [categories, setCategories] = useState([]);
  const [fees, setFees] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([api.domains(), api.categories()])
      .then(([d, c]) => { setDomains(d); setCategories(c); })
      .catch((e) => toast.error(e.message));
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const query = searchParams.toString();
  useEffect(() => {
    setLoading(true);
    api.fees(Object.fromEntries(searchParams))
      .then(setFees)
      .catch((e) => toast.error(e.message))
      .finally(() => setLoading(false));
  }, [query]); // eslint-disable-line react-hooks/exhaustive-deps

  const applyFilter = (key, value) => {
    const next = new URLSearchParams(searchParams);
    if (value) next.set(key, value); else next.delete(key);
    setSearchParams(next, { replace: true });
  };

  // debounce the free-text searches
  useEffect(() => {
    const t = setTimeout(() => {
      ['studentName', 'rollNumber'].forEach((k) => {
        if ((inputs[k] || '').trim() !== filters[k]) applyFilter(k, inputs[k].trim());
      });
    }, 350);
    return () => clearTimeout(t);
  }, [inputs.studentName, inputs.rollNumber]); // eslint-disable-line react-hooks/exhaustive-deps

  const clearAll = () => {
    setInputs({ studentName: '', rollNumber: '', domainId: '', category: '' });
    setSearchParams({}, { replace: true });
  };
  const hasFilters = FILTER_KEYS.some((k) => filters[k]);

  return (
    <>
      <div className="card mb-3">
        <div className="card-body">
          <div className="row g-2 align-items-end">
            <div className="col-md-3">
              <label className="form-label small text-secondary mb-1" htmlFor="f-name">Student name</label>
              <div className="input-group">
                <span className="input-group-text"><i className="bi bi-search" /></span>
                <input id="f-name" className="form-control" placeholder="e.g. Aarav" value={inputs.studentName}
                       onChange={(e) => setInputs({ ...inputs, studentName: e.target.value })} />
              </div>
            </div>
            <div className="col-md-3">
              <label className="form-label small text-secondary mb-1" htmlFor="f-roll">Roll number</label>
              <div className="input-group">
                <span className="input-group-text"><i className="bi bi-hash" /></span>
                <input id="f-roll" className="form-control" placeholder="e.g. MT2025001" value={inputs.rollNumber}
                       onChange={(e) => setInputs({ ...inputs, rollNumber: e.target.value })} />
              </div>
            </div>
            <div className="col-md-2">
              <label className="form-label small text-secondary mb-1" htmlFor="f-domain">Domain</label>
              <select id="f-domain" className="form-select" value={filters.domainId} onChange={(e) => applyFilter('domainId', e.target.value)}>
                <option value="">All domains</option>
                {domains.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
              </select>
            </div>
            <div className="col-md-2">
              <label className="form-label small text-secondary mb-1" htmlFor="f-cat">Fee category</label>
              <select id="f-cat" className="form-select" value={filters.category} onChange={(e) => applyFilter('category', e.target.value)}>
                <option value="">All categories</option>
                {categories.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}
              </select>
            </div>
            <div className="col-md-2 d-flex gap-2">
              <button className="btn btn-outline-secondary flex-fill" onClick={clearAll} disabled={!hasFilters}>
                <i className="bi bi-x-circle me-1" />Clear
              </button>
              <Link to="/fees/new" className="btn btn-primary flex-fill"><i className="bi bi-plus-lg" /> Add</Link>
            </div>
          </div>
        </div>
      </div>

      <div className="card">
        {loading && !fees ? <Spinner label="Loading fee records…" /> : (
          <div className={loading ? 'opacity-50' : ''}>
            <FeeTable fees={fees || []} onDeleted={(id) => setFees((list) => list.filter((f) => f.id !== id))} />
          </div>
        )}
      </div>
    </>
  );
}
