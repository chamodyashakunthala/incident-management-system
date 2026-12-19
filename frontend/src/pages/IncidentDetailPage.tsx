import { useCallback, useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ApiError, apiFetch } from '../api/client'
import type {
    Activity,
    AdminUser,
    Comment,
    Incident,
    IncidentStatus,
    PageResponse,
} from '../api/types'
import { useAuth } from '../auth/useAuth'

const NEXT_STATUSES: Record<IncidentStatus, IncidentStatus[]> = {
    OPEN: ['IN_PROGRESS'],
    IN_PROGRESS: ['RESOLVED', 'OPEN'],
    RESOLVED: ['CLOSED', 'IN_PROGRESS'],
    CLOSED: [],
}

interface Loaded {
    incident: Incident
    comments: Comment[]
    activity: Activity[]
}

function describe(activity: Activity): string {
    switch (activity.type) {
        case 'INCIDENT_CREATED':
            return `reported the incident (priority ${activity.newValue})`
        case 'ASSIGNED':
            return activity.oldValue
                ? `reassigned it from ${activity.oldValue} to ${activity.newValue}`
                : `assigned it to ${activity.newValue}`
        case 'STATUS_CHANGED':
            return `changed the status from ${activity.oldValue} to ${activity.newValue}`
        case 'COMMENT_ADDED':
            return 'added a comment'
    }
}

export function IncidentDetailPage() {
    const { id } = useParams()
    const { user } = useAuth()
    const [data, setData] = useState<Loaded | null>(null)
    const [error, setError] = useState<string | null>(null)
    const [actionError, setActionError] = useState<string | null>(null)
    const [commentText, setCommentText] = useState('')
    const [engineers, setEngineers] = useState<AdminUser[]>([])
    const [assigneeId, setAssigneeId] = useState('')
    const [busy, setBusy] = useState(false)

    const load = useCallback(async () => {
        try {
            const [incident, comments, activity] = await Promise.all([
                apiFetch<Incident>(`/api/incidents/${id}`),
                apiFetch<Comment[]>(`/api/incidents/${id}/comments`),
                apiFetch<Activity[]>(`/api/incidents/${id}/activity`),
            ])
            setData({ incident, comments, activity })
            setError(null)
        } catch (e) {
            setError(e instanceof ApiError ? e.message : 'Something went wrong')
        }
    }, [id])

    useEffect(() => {
        void load()
    }, [load])

    useEffect(() => {
        if (user?.role !== 'ADMIN') return
        apiFetch<PageResponse<AdminUser>>('/api/admin/users?role=SUPPORT_ENGINEER&size=100')
            .then((page) => setEngineers(page.content.filter((u) => u.active)))
            .catch(() => setEngineers([]))
    }, [user?.role])

    async function run(action: () => Promise<unknown>) {
        setActionError(null)
        setBusy(true)
        try {
            await action()
            await load()
        } catch (e) {
            setActionError(e instanceof ApiError ? e.message : 'Something went wrong')
        } finally {
            setBusy(false)
        }
    }

    function changeStatus(status: IncidentStatus) {
        return run(() =>
            apiFetch(`/api/incidents/${id}/status`, { method: 'PATCH', body: { status } }),
        )
    }

    function assign(event: FormEvent) {
        event.preventDefault()
        if (!assigneeId) return
        return run(() =>
            apiFetch(`/api/incidents/${id}/assignee`, {
                method: 'PUT',
                body: { assigneeId: Number(assigneeId) },
            }),
        )
    }

    function addComment(event: FormEvent) {
        event.preventDefault()
        const text = commentText.trim()
        if (!text) return
        return run(async () => {
            await apiFetch(`/api/incidents/${id}/comments`, {
                method: 'POST',
                body: { content: text },
            })
            setCommentText('')
        })
    }

    if (!data) {
        return (
            <section>
                <p><Link to="/">Back to incidents</Link></p>
                {error ? <p className="error" role="alert">{error}</p> : <p>Loading...</p>}
            </section>
        )
    }

    const { incident, comments, activity } = data
    const canChangeStatus =
        user?.role === 'ADMIN' ||
        (user?.role === 'SUPPORT_ENGINEER' && incident.assignee?.id === user.id)
    const isClosed = incident.status === 'CLOSED'

    return (
        <section>
            <p><Link to="/">Back to incidents</Link></p>

            <div className="detail-head">
                <h1>#{incident.id} {incident.title}</h1>
                <div>
                    <span className={`badge priority-${incident.priority}`}>{incident.priority}</span>{' '}
                    <span className={`badge status-${incident.status}`}>{incident.status}</span>
                </div>
            </div>

            <p className="description">{incident.description}</p>
            <p className="meta">
                Reported by {incident.reporter.fullName} on {new Date(incident.createdAt).toLocaleString()}
                {' | '}
                Assignee: {incident.assignee ? incident.assignee.fullName : 'Unassigned'}
                {incident.resolvedAt && ` | Resolved ${new Date(incident.resolvedAt).toLocaleString()}`}
            </p>

            {actionError && <p className="error" role="alert">{actionError}</p>}

            {canChangeStatus && NEXT_STATUSES[incident.status].length > 0 && (
                <div className="actions">
                    <span>Move to:</span>
                    {NEXT_STATUSES[incident.status].map((next) => (
                        <button key={next} disabled={busy} onClick={() => changeStatus(next)}>
                            {next}
                        </button>
                    ))}
                </div>
            )}

            {user?.role === 'ADMIN' && !isClosed && (
                <form className="actions" onSubmit={assign}>
                    <label>
                        Assign to
                        <select value={assigneeId} onChange={(e) => setAssigneeId(e.target.value)}>
                            <option value="">Choose an engineer</option>
                            {engineers.map((engineer) => (
                                <option key={engineer.id} value={engineer.id}>
                                    {engineer.fullName} ({engineer.email})
                                </option>
                            ))}
                        </select>
                    </label>
                    <button type="submit" disabled={busy || !assigneeId}>Assign</button>
                </form>
            )}

            <div className="columns">
                <div>
                    <h2>Comments ({comments.length})</h2>
                    {comments.length === 0 && <p>No comments yet.</p>}
                    {comments.map((comment) => (
                        <div key={comment.id} className="comment">
                            <strong>{comment.author.fullName}</strong>
                            <span className="meta"> {new Date(comment.createdAt).toLocaleString()}</span>
                            <p>{comment.content}</p>
                        </div>
                    ))}
                    {isClosed ? (
                        <p className="meta">This incident is closed. No new comments.</p>
                    ) : (
                        <form onSubmit={addComment}>
                            <label>
                                Add a comment
                                <textarea
                                    value={commentText}
                                    onChange={(e) => setCommentText(e.target.value)}
                                    maxLength={2000}
                                    rows={3}
                                />
                            </label>
                            <button type="submit" disabled={busy || !commentText.trim()}>Post comment</button>
                        </form>
                    )}
                </div>

                <div>
                    <h2>Timeline</h2>
                    <ul className="timeline">
                        {activity.map((entry) => (
                            <li key={entry.id}>
                                <strong>{entry.actor.fullName}</strong> {describe(entry)}
                                <div className="meta">{new Date(entry.createdAt).toLocaleString()}</div>
                            </li>
                        ))}
                    </ul>
                </div>
            </div>
        </section>
    )
}