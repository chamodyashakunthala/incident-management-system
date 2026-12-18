import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'

export function Layout() {
    const { user, logout } = useAuth()

    return (
        <>
            <header className="topbar">
                <strong>Incident Management</strong>
                <nav>
                    <NavLink to="/" end>Incidents</NavLink>
                    <NavLink to="/incidents/new">New incident</NavLink>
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