import { Navigate, Route, Routes } from 'react-router-dom'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { RoleRoute } from './auth/RoleRoute'
import { Layout } from './components/Layout'
import { AuditPage } from './pages/AuditPage'
import { CreateIncidentPage } from './pages/CreateIncidentPage'
import { DashboardPage } from './pages/DashboardPage'
import { IncidentDetailPage } from './pages/IncidentDetailPage'
import { IncidentsPage } from './pages/IncidentsPage'
import { LoginPage } from './pages/LoginPage'
import { RegisterPage } from './pages/RegisterPage'
import { UsersPage } from './pages/UsersPage'

function App() {
    return (
        <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route element={<ProtectedRoute />}>
                <Route element={<Layout />}>
                    <Route path="/" element={<IncidentsPage />} />
                    <Route path="/incidents/new" element={<CreateIncidentPage />} />
                    <Route path="/incidents/:id" element={<IncidentDetailPage />} />
                    <Route element={<RoleRoute roles={['ADMIN', 'SUPPORT_ENGINEER']} />}>
                        <Route path="/dashboard" element={<DashboardPage />} />
                    </Route>
                    <Route element={<RoleRoute roles={['ADMIN']} />}>
                        <Route path="/admin/users" element={<UsersPage />} />
                        <Route path="/admin/audit" element={<AuditPage />} />
                    </Route>
                </Route>
            </Route>
            <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
    )
}

export default App