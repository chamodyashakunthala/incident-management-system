import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { useAuth } from '../auth/useAuth'

export function RegisterPage() {
    const { user, register } = useAuth()
    const [fullName, setFullName] = useState('')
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
        if (password.length < 8 || password.length > 72) {
            setError('Password must be between 8 and 72 characters')
            return
        }
        setBusy(true)
        try {
            await register(fullName, email, password)
        } catch (e) {
            setError(e instanceof ApiError ? e.message : 'Something went wrong')
        } finally {
            setBusy(false)
        }
    }

    return (
        <main className="card">
            <h1>Create an account</h1>
            <form onSubmit={handleSubmit}>
                <label>
                    Full name
                    <input value={fullName} onChange={(e) => setFullName(e.target.value)} required maxLength={100} />
                </label>
                <label>
                    Email
                    <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
                </label>
                <label>
                    Password (8 to 72 characters)
                    <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
                </label>
                {error && <p className="error" role="alert">{error}</p>}
                <button type="submit" disabled={busy}>{busy ? 'Creating...' : 'Register'}</button>
            </form>
            <p>Already registered? <Link to="/login">Sign in</Link></p>
        </main>
    )
}