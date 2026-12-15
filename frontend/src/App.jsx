import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { MotionConfig } from 'framer-motion';
import LandingPage from './pages/LandingPage';
import RegisterPage from './pages/RegisterPage';
import PayLinkPage from './pages/PayLinkPage';
import StatusPage from './pages/StatusPage';
import AdminLoginPage from './pages/admin/AdminLoginPage';
import AdminDashboardPage from './pages/admin/AdminDashboardPage';
import AdminParticipantsPage from './pages/admin/AdminParticipantsPage';
import AdminEventsPage from './pages/admin/AdminEventsPage';
import AdminEventDetailsPage from './pages/admin/AdminEventDetailsPage';
import AdminTeamLeadsPage from './pages/admin/AdminTeamLeadsPage';
import AdminVerificationsPage from './pages/admin/AdminVerificationsPage';
import AdminTestsPage from './pages/admin/AdminTestsPage';
import TeamLeadDashboardPage from './pages/teamlead/TeamLeadDashboardPage';
import TeamLeadVerificationsPage from './pages/teamlead/TeamLeadVerificationsPage';
import TeamLeadQuestionsPage from './pages/teamlead/TeamLeadQuestionsPage';
import StudentDashboardPage from './pages/student/StudentDashboardPage';
import StudentExamPage from './pages/student/StudentExamPage';
import LoginPage from './pages/auth/LoginPage';
import ChangePasswordPage from './pages/auth/ChangePasswordPage';
import ProtectedRoute from './components/admin/ProtectedRoute';

export default function App() {
  return (
    <MotionConfig reducedMotion="user">
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/status" element={<StatusPage />} />
          <Route path="/pay/:registrationCode" element={<PayLinkPage />} />

          <Route path="/login" element={<LoginPage />} />
          <Route
            path="/change-password"
            element={
              <ProtectedRoute allowedRoles={['ADMIN', 'TEAM_LEAD', 'STUDENT']} allowMustChangePassword>
                <ChangePasswordPage />
              </ProtectedRoute>
            }
          />
          <Route path="/admin/login" element={<AdminLoginPage />} />
          <Route
            path="/admin/dashboard"
            element={
              <ProtectedRoute>
                <AdminDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/participants"
            element={
              <ProtectedRoute>
                <AdminParticipantsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/events"
            element={
              <ProtectedRoute>
                <AdminEventsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/events/:eventId/participants"
            element={
              <ProtectedRoute>
                <AdminEventDetailsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/team-leads"
            element={
              <ProtectedRoute>
                <AdminTeamLeadsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/verifications"
            element={
              <ProtectedRoute>
                <AdminVerificationsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/examination-control"
            element={
              <ProtectedRoute>
                <AdminTestsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/tests"
            element={
              <ProtectedRoute>
                <AdminTestsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/team-lead/dashboard"
            element={
              <ProtectedRoute allowedRoles={['TEAM_LEAD']}>
                <TeamLeadDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/team-lead/verifications"
            element={
              <ProtectedRoute allowedRoles={['TEAM_LEAD']}>
                <TeamLeadVerificationsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/team-lead/questions"
            element={
              <ProtectedRoute allowedRoles={['TEAM_LEAD']}>
                <TeamLeadQuestionsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/student/dashboard"
            element={
              <ProtectedRoute allowedRoles={['STUDENT']}>
                <StudentDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/student/exam/:testId"
            element={
              <ProtectedRoute allowedRoles={['STUDENT']}>
                <StudentExamPage />
              </ProtectedRoute>
            }
          />
        </Routes>
      </BrowserRouter>
    </MotionConfig>
  );
}
