import { Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import Layout from './components/Layout';
import { ProtectedRoute } from './components/ProtectedRoute';
import Login from './pages/Login';
import Register from './pages/Register';
import ForgotPassword from './pages/ForgotPassword';
import ResetPassword from './pages/ResetPassword';
import VerifyEmail from './pages/VerifyEmail';
import Profile from './pages/Profile';
import Dashboard from './pages/Dashboard';
import RfiList from './pages/RfiList';
import RfiCreate from './pages/RfiCreate';
import RfiEdit from './pages/RfiEdit';
import RfiDetail from './pages/RfiDetail';
import StripView from './pages/StripView';
import PlannedVsActual from './pages/PlannedVsActual';
import Reports from './pages/Reports';
import Packages from './pages/Packages';
import PackageDetail from './pages/PackageDetail';
import Admin from './pages/Admin';
import { AccessDenied, NotFound } from './pages/ErrorPages';

const ALL_ROLES = ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER', 'CONTRACTOR'];

export default function App() {
  return (
    <AuthProvider>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/reset-password" element={<ResetPassword />} />
        <Route path="/verify" element={<VerifyEmail />} />
        <Route element={<ProtectedRoute roles={ALL_ROLES} />}>
          <Route element={<Layout />}>
            <Route path="/" element={<Navigate to="/dashboard" replace />} />
            <Route path="/dashboard" element={<Dashboard />} />
            <Route path="/profile" element={<Profile />} />
            <Route path="/rfis" element={<RfiList />} />
            <Route path="/rfis/new" element={<RfiCreate />} />
            <Route path="/rfis/:id/edit" element={<RfiEdit />} />
            <Route path="/rfis/:id" element={<RfiDetail />} />
            <Route path="/strip-view" element={<StripView />} />
            <Route path="/packages" element={<Packages />} />
            <Route path="/packages/:id" element={<PackageDetail />} />
            <Route path="/access-denied" element={<AccessDenied />} />
            <Route path="*" element={<NotFound />} />
          </Route>
        </Route>
        {/* PM / Engineer / Admin only */}
        <Route element={<ProtectedRoute roles={['ADMIN', 'PROJECT_MANAGER', 'ENGINEER']} />}>
          <Route element={<Layout />}>
            <Route path="/planned-vs-actual" element={<PlannedVsActual />} />
            <Route path="/reports" element={<Reports />} />
          </Route>
        </Route>
        {/* Admin only */}
        <Route element={<ProtectedRoute roles={['ADMIN']} />}>
          <Route element={<Layout />}>
            <Route path="/admin" element={<Admin />} />
          </Route>
        </Route>
        <Route path="*" element={<Navigate to="/dashboard" replace />} />
      </Routes>
    </AuthProvider>
  );
}
