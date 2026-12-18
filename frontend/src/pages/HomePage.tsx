import { useAuth } from '../auth/useAuth'

export function HomePage() {
    const { user, logout } = useAuth()

    return (
        <main className="card">
            <h1>Incident Management</h1>
            <p>
                Signed in as <strong>{user?.fullName}</strong> ({user?.role})
            </p>
            <button onClick={logout}>Sign out</button>
        </main>
    )
}