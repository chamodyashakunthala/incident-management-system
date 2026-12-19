import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'

export function Layout() {
    const { user, logout } = useAuth()
    const isAdmin = user?.role === 'ADMIN'
    const isStaff = isAdmin || user?.role === 'SUPPORT_ENGINEER'

    return (
        <>
            <header className="topbar">
                <strong>Incident Management</strong>
                <nav>
                    <NavLink to="/" end>Incidents</NavLink>
                    <NavLink to="/incidents/new">New incident</NavLink>
                    {isStaff && <NavLink to="/dashboard">Dashboard</NavLink>}
                    {isAdmin && <NavLink to="/admin/users">Users</NavLink>}
                    {isAdmin && <NavLink to="/admin/audit">Audit log</NavLink>}
                </nav>
                <div className="topbar-user">
                    <span>{user?.fullName} ({user?.role})</span>
                    <button onClick={logout}>Sign out</button>
                </div>
            </header>
            <div className="page">
                <Outlet />
            </div>
        </>
    )
}