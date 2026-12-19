import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { ApiError, apiFetch } from '../api/client'
import type { Incident, IncidentStatus, PageResponse, Priority } from '../api/types'

const STATUSES: IncidentStatus[] = ['OPEN', 'IN_PROGRESS', 'RESOLVED', 'CLOSED']
const PRIORITIES: Priority[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']
const PAGE_SIZE = 10

interface Result {
    url: string
    data?: PageResponse<Incident>
    error?: string
}

export function IncidentsPage() {
    const [params, setParams] = useSearchParams()
    const status = params.get('status') ?? ''
    const priority = params.get('priority') ?? ''
    const keyword = params.get('keyword') ?? ''
    const page = Math.max(Number(params.get('page') ?? '0') || 0, 0)

    const [keywordInput, setKeywordInput] = useState(keyword)
    const [result, setResult] = useState<Result | null>(null)

    const query = new URLSearchParams()
    if (status) query.set('status', status)
    if (priority) query.set('priority', priority)
    if (keyword) query.set('keyword', keyword)
    query.set('page', String(page))
    query.set('size', String(PAGE_SIZE))
    const url = `/api/incidents?${query.toString()}`

    useEffect(() => {
        let cancelled = false
        apiFetch<PageResponse<Incident>>(url)
            .then((data) => {
                if (!cancelled) setResult({ url, data })
            })
            .catch((e) => {
                if (!cancelled) {
                    setResult({ url, error: e instanceof ApiError ? e.message : 'Something went wrong' })
                }
            })
        return () => {
            cancelled = true
        }
    }, [url])

    const loading = result?.url !== url
    const data = result?.data
    const totalPages = Math.max(data?.totalPages ?? 1, 1)

    function updateParam(name: string, value: string) {
        const next = new URLSearchParams(params)
        if (value) next.set(name, value)
        else next.delete(name)
        if (name !== 'page') next.delete('page')
        setParams(next)
    }

    function handleSearch(event: FormEvent) {
        event.preventDefault()
        updateParam('keyword', keywordInput.trim())
    }

    function clearFilters() {
        setKeywordInput('')
        setParams(new URLSearchParams())
    }

    const hasFilters = Boolean(status || priority || keyword)

    return (
        <section>
            <h1>Incidents</h1>

            <div className="toolbar">
                <label>
                    Status
                    <select value={status} onChange={(e) => updateParam('status', e.target.value)}>
                        <option value="">All</option>
                        {STATUSES.map((s) => (
                            <option key={s} value={s}>{s}</option>
                        ))}
                    </select>
                </label>
                <label>
                    Priority
                    <select value={priority} onChange={(e) => updateParam('priority', e.target.value)}>
                        <option value="">All</option>
                        {PRIORITIES.map((p) => (
                            <option key={p} value={p}>{p}</option>
                        ))}
                    </select>
                </label>
                <form onSubmit={handleSearch} className="inline-form">
                    <label>
                        Keyword
                        <input
                            value={keywordInput}
                            onChange={(e) => setKeywordInput(e.target.value)}
                            placeholder="title or description"
                        />
                    </label>
                    <button type="submit">Search</button>
                </form>
                {hasFilters && (
                    <button type="button" className="secondary" onClick={clearFilters}>
                        Clear filters
                    </button>
                )}
            </div>

            {result?.error && <p className="error" role="alert">{result.error}</p>}
            {loading && <p>Loading...</p>}

            {!loading && data && data.content.length === 0 && <p>No incidents match.</p>}

            {!loading && data && data.content.length > 0 && (
                <table className="table">
                    <thead>
                    <tr>
                        <th>ID</th>
                        <th>Title</th>
                        <th>Priority</th>
                        <th>Status</th>
                        <th>Reporter</th>
                        <th>Assignee</th>
                        <th>Created</th>
                    </tr>
                    </thead>
                    <tbody>
                    {data.content.map((incident) => (
                        <tr key={incident.id}>
                            <td>{incident.id}</td>
                            <td><Link to={`/incidents/${incident.id}`}>{incident.title}</Link></td>
                            <td><span className={`badge priority-${incident.priority}`}>{incident.priority}</span></td>
                            <td><span className={`badge status-${incident.status}`}>{incident.status}</span></td>
                            <td>{incident.reporter.fullName}</td>
                            <td>{incident.assignee ? incident.assignee.fullName : 'Unassigned'}</td>
                            <td>{new Date(incident.createdAt).toLocaleString()}</td>
                        </tr>
                    ))}
                    </tbody>
                </table>
            )}

            <div className="pager">
                <button disabled={page <= 0} onClick={() => updateParam('page', String(page - 1))}>
                    Previous
                </button>
                <span>
          Page {page + 1} of {totalPages}
                    {data ? ` (${data.totalElements} incidents)` : ''}
        </span>
                <button
                    disabled={page + 1 >= totalPages}
                    onClick={() => updateParam('page', String(page + 1))}
                >
                    Next
                </button>
            </div>
        </section>
    )
}