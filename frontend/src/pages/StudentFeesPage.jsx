import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api/client.js';
import FeeTable from '../components/FeeTable.jsx';
import Spinner from '../components/Spinner.jsx';

export default function StudentFeesPage() {
  const { studentId } = useParams();
  const [student, setStudent] = useState(null);
  const [fees, setFees] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([api.student(studentId), api.fees({ studentId })])
      .then(([s, f]) => { setStudent(s); setFees(f); })
      .catch((e) => setError(e.message));
  }, [studentId]);

  if (error) return <div className="alert alert-danger">{error} <Link to="/fees">Back to fee records</Link></div>;
  if (!student) return <Spinner label="Loading student…" />;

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
        <FeeTable fees={fees} showStudent={false} onDeleted={(id) => setFees((l) => l.filter((f) => f.id !== id))} />
      </div>
    </>
  );
}
