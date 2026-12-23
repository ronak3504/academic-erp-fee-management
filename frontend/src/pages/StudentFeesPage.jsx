import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api/client.js';
import FeeTable from '../components/FeeTable.jsx';
import Spinner from '../components/Spinner.jsx';

export default function StudentFeesPage() {
  const { studentId } = useParams();
  const [student, setStudent] = useState(null);
  const [data, setData] = useState(null);
  const [page, setPage] = useState(0);
  const [reload, setReload] = useState(0);                // bumped after a delete to refetch the page
  const [error, setError] = useState('');

  useEffect(() => {
    api.student(studentId).then(setStudent).catch((e) => setError(e.message));
  }, [studentId]);

  useEffect(() => {
    const controller = new AbortController();
    api.fees({ studentId, page }, controller.signal)
      .then((d) => {
        if (d.content.length === 0 && d.totalPages > 0) setPage(d.totalPages - 1);    // last page was emptied
        else setData(d);
      })
      .catch((e) => { if (!controller.signal.aborted) setError(e.message); });
    return () => controller.abort();
  }, [studentId, page, reload]);

  if (error) return <div className="alert alert-danger">{error} <Link to="/fees">Back to fee records</Link></div>;
  if (!student || !data) return <Spinner label="Loading student…" />;

  return (
    <>
      <Link to="/fees" className="btn btn-link px-0 mb-2"><i className="bi bi-arrow-left me-1" />Back to fee records</Link>
      <div className="card mb-3">
        <div className="card-body d-flex flex-wrap align-items-center gap-4">
          <div className="erp-avatar erp-avatar-lg">{student.name.split(' ').map((p) => p[0]).slice(0, 2).join('')}</div>
          <div>
            <div className="h5 mb-0">{student.name}</div>
            <div className="text-secondary">Roll No. <code className="text-dark">{student.rollNumber}</code> · {student.domainName}</div>
          </div>
          <Link to={`/fees/new?mode=student&studentId=${student.id}`} className="btn btn-primary ms-auto">
            <i className="bi bi-plus-lg me-1" />Add fee for this student
          </Link>
        </div>
      </div>
      <div className="card">
        <FeeTable data={data} showStudent={false} onPageChange={setPage} onDeleted={() => setReload((n) => n + 1)} />
      </div>
    </>
  );
}
