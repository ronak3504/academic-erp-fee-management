import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client.js';
import Spinner from '../components/Spinner.jsx';
import { formatAmount, formatDate } from '../utils.js';

function StatCard({ icon, label, value, tone }) {
  return (
    <div className="col-sm-6 col-xl-3">
      <div className="card stat-card h-100">
        <div className="card-body d-flex align-items-center gap-3">
          <div className={`stat-icon bg-${tone}-subtle text-${tone}`}><i className={`bi ${icon}`} /></div>
          <div>
            <div className="stat-label">{label}</div>
            <div className="stat-value">{value}</div>
          </div>
        </div>
      </div>
    </div>
  );
}

function BreakdownTable({ title, rows }) {
  const max = Math.max(1, ...rows.map((r) => Number(r.amount)));
  return (
    <div className="card h-100">
      <div className="card-header bg-white fw-semibold">{title}</div>
      <div className="card-body">
        {rows.length === 0 && <div className="text-secondary">No fee records yet.</div>}
        {rows.map((r) => (
          <div key={r.label} className="mb-3">
            <div className="d-flex justify-content-between small">
              <span className="fw-medium">{r.label}</span>
              <span className="text-secondary">{r.count} record{r.count === 1 ? '' : 's'} · <span className="text-dark fw-semibold">{formatAmount(r.amount)}</span></span>
            </div>
            <div className="progress mt-1" style={{ height: 6 }} role="presentation">
              <div className="progress-bar" style={{ width: `${(Number(r.amount) / max) * 100}%` }} />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

export default function DashboardPage() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.summary().then(setData).catch((e) => setError(e.message));
  }, []);

  if (error) return <div className="alert alert-danger">{error}</div>;
  if (!data) return <Spinner label="Loading dashboard…" />;

  return (
    <>
      <div className="row g-3 mb-4">
        <StatCard icon="bi-receipt" label="Fee records" value={data.totalRecords} tone="primary" />
        <StatCard icon="bi-currency-rupee" label="Total fees assigned" value={formatAmount(data.totalAmount)} tone="success" />
        <StatCard icon="bi-people" label="Students" value={data.totalStudents} tone="info" />
        <StatCard icon="bi-diagram-3" label="Domains" value={data.totalDomains} tone="warning" />
      </div>

      <div className="row g-3 mb-4">
        <div className="col-md-6"><Link to="/fees/new?mode=student" className="quick-action">
          <i className="bi bi-person-plus" /><div><div className="fw-semibold">Add fee to a student</div><div className="small text-secondary">Charge one student individually</div></div>
        </Link></div>
        <div className="col-md-6"><Link to="/fees/new?mode=domain" className="quick-action">
          <i className="bi bi-diagram-3" /><div><div className="fw-semibold">Add fee to a domain</div><div className="small text-secondary">Charge every student of a programme at once</div></div>
        </Link></div>
      </div>

      <div className="row g-3 mb-4">
        <div className="col-lg-6"><BreakdownTable title="Fees by domain" rows={data.byDomain} /></div>
        <div className="col-lg-6"><BreakdownTable title="Fees by category" rows={data.byCategory} /></div>
      </div>

      <div className="card">
        <div className="card-header bg-white d-flex justify-content-between align-items-center">
          <span className="fw-semibold">Recently added fees</span>
          <Link to="/fees" className="btn btn-sm btn-outline-primary">View all records</Link>
        </div>
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0">
            <thead><tr><th>Student</th><th>Domain</th><th>Description</th><th className="text-end">Amount</th><th>Created</th></tr></thead>
            <tbody>
              {data.recentFees.length === 0 && <tr><td colSpan="5" className="text-center text-secondary py-4">No fee records yet.</td></tr>}
              {data.recentFees.map((f) => (
                <tr key={f.id}>
                  <td><div className="fw-medium">{f.studentName}</div><div className="small text-secondary">{f.rollNumber}</div></td>
                  <td>{f.domainName}</td>
                  <td>{f.description}</td>
                  <td className="text-end fw-semibold">{formatAmount(f.amount)}</td>
                  <td className="small text-secondary">{formatDate(f.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}
