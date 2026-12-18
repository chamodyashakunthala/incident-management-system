import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { useAuth } from '../auth/useAuth'

export function LoginPage() {
    const { user, login } = useAuth()
    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [error, setError] = useState<string | null>(null)
    const [busy, setBusy] = useState(false)

    if (user) {
        return <Navigate to="/" replace />
    }

    async function handleSubmit(event: FormEvent) {
        event.preventDefault()
        setError(null)
        setBusy(true)
        try {
            await login(email, password)
        } catch (e) {
            setError(e instanceof ApiError ? e.message : 'Something went wrong')
        } finally {
            setBusy(false)
        }
    }

    return (
        <main className="card">
            <h1>Sign in</h1>
            <form onSubmit={handleSubmit}>
                <label>
                    Email
                    <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
                </label>
                <label>
                    Password
                    <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
                </label>
                {error && <p className="error" role="alert">{error}</p>}
                <button type="submit" disabled={busy}>{busy ? 'Signing in...' : 'Sign in'}</button>
            </form>
            <p>No account? <Link to="/register">Register</Link></p>
        </main>
    )
}