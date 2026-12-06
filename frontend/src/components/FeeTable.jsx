import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client.js';
import { useToast } from '../context/ToastContext.jsx';
import { CATEGORY_BADGE, formatAmount, formatDate } from '../utils.js';
import ConfirmDialog from './ConfirmDialog.jsx';

const PAGE_SIZE = 15;

/** Fee records table with edit / delete actions, delete confirmation and client-side paging. */
export default function FeeTable({ fees, onDeleted, showStudent = true }) {
  const toast = useToast();
  const [toDelete, setToDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const [page, setPage] = useState(1);

  const pages = Math.max(1, Math.ceil(fees.length / PAGE_SIZE));
  const current = Math.min(page, pages);
  const visible = fees.slice((current - 1) * PAGE_SIZE, current * PAGE_SIZE);
  const total = fees.reduce((s, f) => s + Number(f.amount), 0);

  const confirmDelete = async () => {
    setDeleting(true);
    try {
      await api.deleteFee(toDelete.id);
      toast.success(`Deleted "${toDelete.description}" for ${toDelete.studentName} (${toDelete.rollNumber})`);
      onDeleted(toDelete.id);
      setToDelete(null);
    } catch (e) {
      toast.error(e.message);
    } finally {
      setDeleting(false);
    }
  };

  return (
    <>
      <div className="table-responsive">
        <table className="table table-hover align-middle mb-0 fee-table">
          <thead>
            <tr>
              {showStudent && <><th>Student Name</th><th>Roll Number</th><th>Domain</th></>}
              <th>Category</th>
              <th>Fee Description</th>
              <th className="text-end">Amount</th>
              <th>Created</th>
              <th className="text-end">Actions</th>
            </tr>
          </thead>
          <tbody>
            {visible.length === 0 && (
              <tr><td colSpan={showStudent ? 8 : 5} className="text-center text-secondary py-5">
                <i className="bi bi-inbox fs-3 d-block mb-2" />No fee records match the current filters.
              </td></tr>
            )}
            {visible.map((f) => (
              <tr key={f.id}>
                {showStudent && (
                  <>
                    <td><Link to={`/students/${f.studentId}/fees`} className="fw-medium text-decoration-none" title="View all fees of this student">{f.studentName}</Link></td>
                    <td><code className="text-dark">{f.rollNumber}</code></td>
                    <td>{f.domainName}</td>
                  </>
                )}
                <td><span className={`badge text-bg-${CATEGORY_BADGE[f.category] || 'secondary'}`}>{f.categoryLabel}</span></td>
                <td>
                  {f.description}
                  {f.assignmentScope === 'DOMAIN' && <span className="badge rounded-pill bg-light text-secondary border ms-2" title="Created by a domain-wide assignment">domain</span>}
                </td>
                <td className="text-end fw-semibold text-nowrap">{formatAmount(f.amount)}</td>
                <td className="small text-secondary text-nowrap">{formatDate(f.createdAt)}</td>
                <td className="text-end text-nowrap">
                  <Link to={`/fees/${f.id}/edit`} className="btn btn-sm btn-outline-primary me-1" title="Edit"><i className="bi bi-pencil" /></Link>
                  <button className="btn btn-sm btn-outline-danger" title="Delete" onClick={() => setToDelete(f)}><i className="bi bi-trash" /></button>
                </td>
              </tr>
            ))}
          </tbody>
          {fees.length > 0 && (
            <tfoot>
              <tr className="table-light">
                <td colSpan={showStudent ? 5 : 2} className="fw-semibold">{fees.length} record{fees.length === 1 ? '' : 's'}</td>
                <td className="text-end fw-bold text-nowrap">{formatAmount(total)}</td>
                <td colSpan="2" />
              </tr>
            </tfoot>
          )}
        </table>
      </div>

      {pages > 1 && (
        <div className="d-flex justify-content-between align-items-center px-3 py-2 border-top">
          <span className="small text-secondary">Page {current} of {pages}</span>
          <div className="btn-group btn-group-sm">
            <button className="btn btn-outline-secondary" disabled={current === 1} onClick={() => setPage(current - 1)}><i className="bi bi-chevron-left" /> Prev</button>
            <button className="btn btn-outline-secondary" disabled={current === pages} onClick={() => setPage(current + 1)}>Next <i className="bi bi-chevron-right" /></button>
          </div>
        </div>
      )}

      <ConfirmDialog open={!!toDelete} title="Delete fee record?" confirmLabel="Delete" busy={deleting}
                     onConfirm={confirmDelete} onCancel={() => setToDelete(null)}>
        {toDelete && (
          <>
            <p>This permanently deletes <strong>only this one</strong> fee record:</p>
            <dl className="row mb-0 small">
              <dt className="col-4">Student</dt><dd className="col-8">{toDelete.studentName} ({toDelete.rollNumber})</dd>
              <dt className="col-4">Domain</dt><dd className="col-8">{toDelete.domainName}</dd>
              <dt className="col-4">Fee</dt><dd className="col-8">{toDelete.categoryLabel} · {toDelete.description}</dd>
              <dt className="col-4">Amount</dt><dd className="col-8">{formatAmount(toDelete.amount)}</dd>
            </dl>
            {toDelete.assignmentScope === 'DOMAIN' && (
              <div className="alert alert-info small mt-3 mb-0 py-2">
                This fee was assigned domain-wide. Other students' copies of it will <strong>not</strong> be affected.
              </div>
            )}
          </>
        )}
      </ConfirmDialog>
    </>
  );
}
