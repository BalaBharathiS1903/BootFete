import RequestProgress, { FullScreenLoader } from './components/common/Busy';
import { Suspense, lazy, useLayoutEffect } from 'react';
import { BrowserRouter, Route, Routes, useLocation, useNavigationType } from 'react-router-dom';
import ErrorBoundary from './components/common/ErrorBoundary';
import ProtectedRoute from './components/admin/ProtectedRoute';
import { NotAuthorisedState } from './components/ui';

const LandingPage = lazy(() => import('./pages/LandingPage'));
const EventsPage = lazy(() => import('./pages/EventsPage'));
const EventDetailPage = lazy(() => import('./pages/EventDetailPage'));
const SchedulePage = lazy(() => import('./pages/SchedulePage'));
const RegisterPage = lazy(() => import('./pages/RegisterPage'));
const TeamLeadPage = lazy(() => import('./pages/TeamLeadPage'));
const StatusPage = lazy(() => import('./pages/StatusPage'));
const NotFoundPage = lazy(() => import('./pages/NotFoundPage'));

const LoginPage = lazy(() => import('./pages/auth/LoginPage'));
const AdminLoginPage = lazy(() => import('./pages/auth/AdminLoginPage'));

const EventLeadDashboardPage = lazy(() => import('./pages/eventlead/EventLeadDashboardPage'));
const EventLeadRegistrationsPage = lazy(() => import('./pages/eventlead/EventLeadRegistrationsPage'));
const EventLeadConflictsPage = lazy(() => import('./pages/eventlead/EventLeadConflictsPage'));
const EventLeadMessagesPage = lazy(() => import('./pages/eventlead/EventLeadMessagesPage'));
const EventLeadQuestionsPage = lazy(() => import('./pages/eventlead/EventLeadQuestionsPage'));


const Teams = lazy(() => import('./pages/admin/Teams'));
const Attendance = lazy(() => import('./pages/admin/Attendance'));
const Announcements = lazy(() => import('./pages/admin/Announcements'));
const AdminDashboardPage = lazy(() => import('./pages/admin/AdminDashboardPage'));
const EventOperationsPage = lazy(() => import('./pages/admin/EventOperationsPage'));
const AdminEventsPage = lazy(() => import('./pages/admin/AdminEventsPage'));
const AdminParticipantsPage = lazy(() => import('./pages/admin/AdminParticipantsPage'));
const AdminConflictsPage = lazy(() => import('./pages/admin/AdminConflictsPage'));
const AdminUsersPage = lazy(() => import('./pages/admin/AdminUsersPage'));
const AdminTestsPage = lazy(() => import('./pages/admin/AdminTestsPage'));
const AdminAuditLogsPage = lazy(() => import('./pages/admin/AdminAuditLogsPage'));
const AdminApiPage = lazy(() => import('./pages/admin/AdminApiPage'));

const StudentDashboardPage = lazy(() => import('./pages/student/StudentDashboardPage'));
const StudentExamPage = lazy(() => import('./pages/student/StudentExamPage'));

const Retests = lazy(() => import('./pages/admin/Retests'));
const HeadAccess = lazy(() => import('./pages/admin/HeadAccess'));
const HeadResults = lazy(()=>import('./pages/eventlead/HeadResults'));
const Directory = lazy(() => import('./pages/admin/Directory'));

function RouteScroll() {
  const { pathname, hash } = useLocation();
  const navigation = useNavigationType();
  useLayoutEffect(() => {
    if (hash) {
      document.getElementById(hash.slice(1))?.scrollIntoView();
    } else if (navigation === 'PUSH') {
      window.scrollTo({ top: 0, behavior: 'instant' });
    }
  }, [pathname, hash, navigation]);
  return null;
}

export default function App() {
  return (
    <BrowserRouter>
      <ErrorBoundary>
        <RequestProgress />
        <Suspense fallback={<FullScreenLoader />}>
          <RouteScroll />
          <Routes>
            {/* Public Pages */}
            <Route path="/" element={<LandingPage />} />
            <Route path="/events" element={<EventsPage />} />
            <Route path="/events/:id" element={<EventDetailPage />} />
            <Route path="/schedule" element={<SchedulePage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/team/:accessToken" element={<TeamLeadPage />} />
            <Route path="/status" element={<StatusPage />} />
            <Route path="/unauthorized" element={<NotAuthorisedState />} />

            {/* Auth Pages */}
            <Route path="/login" element={<LoginPage />} />
            <Route path="/admin/login" element={<AdminLoginPage />} />
            {/* Event Head Portal */}
            <Route
              path="/event-lead"
              element={
                <ProtectedRoute requiredRole="EVENT_HEAD">
                  <EventLeadDashboardPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/event-lead/registrations"
              element={
                <ProtectedRoute requiredRole="EVENT_HEAD">
                  <EventLeadRegistrationsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/event-lead/conflicts"
              element={
                <ProtectedRoute requiredRole="EVENT_HEAD">
                  <EventLeadConflictsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/event-lead/messages"
              element={
                <ProtectedRoute requiredRole="EVENT_HEAD">
                  <EventLeadMessagesPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/event-lead/questions"
              element={
                <ProtectedRoute requiredRole="EVENT_HEAD">
                  <EventLeadQuestionsPage />
                </ProtectedRoute>
              }
            />

            <Route path="/event-lead/results" element={<ProtectedRoute requiredRole="EVENT_HEAD"><HeadResults /></ProtectedRoute>} />
            {/* Admin Portal */}
            <Route path="/admin/teams" element={<ProtectedRoute requiredRole="ADMIN"><Teams /></ProtectedRoute>} />
            <Route path="/admin/attendance" element={<ProtectedRoute requiredRole="ADMIN"><Attendance /></ProtectedRoute>} />
            <Route path="/admin/announcements" element={<ProtectedRoute requiredRole="ADMIN"><Announcements /></ProtectedRoute>} />
            <Route path="/admin/schedule" element={<ProtectedRoute requiredRole="ADMIN"><AdminEventsPage schedule /></ProtectedRoute>} />
            <Route path="/admin/messages" element={<ProtectedRoute requiredRole="ADMIN"><AdminAuditLogsPage messages /></ProtectedRoute>} />
            <Route path="/admin/leaderboard" element={<ProtectedRoute requiredRole="ADMIN"><EventOperationsPage leaderboard /></ProtectedRoute>} />
            <Route path="/admin/reports" element={<ProtectedRoute requiredRole="ADMIN"><AdminParticipantsPage reports /></ProtectedRoute>} />
            <Route path="/admin/retests" element={<ProtectedRoute requiredRole="ADMIN"><Retests /></ProtectedRoute>} />
            <Route path="/admin/head-access" element={<ProtectedRoute requiredRole="ADMIN"><HeadAccess /></ProtectedRoute>} />
            <Route path="/admin/students" element={<ProtectedRoute requiredRole="ADMIN"><Directory kind="students"/></ProtectedRoute>} />
            <Route
              path="/admin"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminDashboardPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/events"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminEventsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/participants"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminParticipantsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/conflicts"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminConflictsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/users"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminUsersPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/tests"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminTestsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/audit-logs"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminAuditLogsPage />
                </ProtectedRoute>
              }
            />

            <Route path="/admin/operations" element={<ProtectedRoute requiredRole="ADMIN"><EventOperationsPage /></ProtectedRoute>} />
            <Route path="/admin/api" element={<ProtectedRoute requiredRole="ADMIN"><AdminApiPage /></ProtectedRoute>} />

            {/* Student / Online Test Portal */}
            <Route
              path="/student/dashboard"
              element={
                <ProtectedRoute requiredRole="STUDENT">
                  <StudentDashboardPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/student/exam/:attemptId"
              element={
                <ProtectedRoute requiredRole="STUDENT">
                  <StudentExamPage />
                </ProtectedRoute>
              }
            />

            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </Suspense>
      </ErrorBoundary>
    </BrowserRouter>
  );
}
