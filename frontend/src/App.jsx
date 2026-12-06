import { Navigate, Route, Routes } from 'react-router-dom';
import ProtectedRoute from './components/ProtectedRoute.jsx';
import Layout from './components/Layout.jsx';
import LoginPage from './pages/LoginPage.jsx';
import DashboardPage from './pages/DashboardPage.jsx';
import FeeRecordsPage from './pages/FeeRecordsPage.jsx';
import AddFeePage from './pages/AddFeePage.jsx';
import EditFeePage from './pages/EditFeePage.jsx';
import StudentFeesPage from './pages/StudentFeesPage.jsx';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<ProtectedRoute><Layout /></ProtectedRoute>}>
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/fees" element={<FeeRecordsPage />} />
        <Route path="/fees/new" element={<AddFeePage />} />
        <Route path="/fees/:id/edit" element={<EditFeePage />} />
        <Route path="/students/:studentId/fees" element={<StudentFeesPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  );
}
