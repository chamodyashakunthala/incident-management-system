import { useState } from 'react'
import type { FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { ApiError, apiFetch } from '../api/client'
import type { Incident, Priority } from '../api/types'

const PRIORITIES: Priority[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']

export function CreateIncidentPage() {
    const navigate = useNavigate()
    const [title, setTitle] = useState('')
    const [description, setDescription] = useState('')
    const [priority, setPriority] = useState<Priority>('MEDIUM')
    const [error, setError] = useState<string | null>(null)
    const [busy, setBusy] = useState(false)

    async function handleSubmit(event: FormEvent) {
        event.preventDefault()
        setError(null)
        setBusy(true)
        try {
            await apiFetch<Incident>('/api/incidents', {
                method: 'POST',
                body: { title: title.trim(), description: description.trim(), priority },
            })
            navigate('/')
        } catch (e) {
            setError(e instanceof ApiError ? e.message : 'Something went wrong')
        } finally {
            setBusy(false)
        }
    }

    return (
        <section className="form-page">
            <h1>Report an incident</h1>
            <form onSubmit={handleSubmit}>
                <label>
                    Title
                    <input value={title} onChange={(e) => setTitle(e.target.value)} required maxLength={200} />
                </label>
                <label>
                    Description
                    <textarea
                        value={description}
                        onChange={(e) => setDescription(e.target.value)}
                        required
                        maxLength={5000}
                        rows={6}
                    />
                </label>
                <label>
                    Priority
                    <select value={priority} onChange={(e) => setPriority(e.target.value as Priority)}>
                        {PRIORITIES.map((p) => (
                            <option key={p} value={p}>{p}</option>
                        ))}
                    </select>
                </label>
                {error && <p className="error" role="alert">{error}</p>}
                <button type="submit" disabled={busy}>{busy ? 'Sending...' : 'Report incident'}</button>
            </form>
        </section>
    )
}