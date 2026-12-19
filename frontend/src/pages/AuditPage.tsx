import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { ApiError, apiFetch } from '../api/client'
import type { AuditLogEntry, PageResponse } from '../api/types'

const PAGE_SIZE = 20

interface Result {
    url: string
    data?: PageResponse<AuditLogEntry>
    error?: string
}

export function AuditPage() {
    const [params, setParams] = useSearchParams()
    const page = Math.max(Number(params.get('page') ?? '0') || 0, 0)
    const [result, setResult] = useState<Result | null>(null)

    const url = `/api/admin/audit-logs?page=${page}&size=${PAGE_SIZE}`

    useEffect(() => {
        let cancelled = false
        apiFetch<PageResponse<AuditLogEntry>>(url)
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

    function goToPage(next: number) {
        setParams(next > 0 ? { page: String(next) } : {})
    }

    return (
        <section>
            <h1>Audit log</h1>
            <p className="meta">Newest first. Entries cannot be edited or deleted.</p>

            {result?.error && <p className="error" role="alert">{result.error}</p>}
            {loading && <p>Loading...</p>}

            {!loading && data && (
                <table className="table">
                    <thead>
                    <tr>
                        <th>Time</th>
                        <th>Action</th>
                        <th>Actor</th>
                        <th>Entity</th>
                        <th>Details</th>
                        <th>IP</th>
                    </tr>
                    </thead>
                    <tbody>
                    {data.content.map((entry) => (
                        <tr key={entry.id}>
                            <td>{new Date(entry.createdAt).toLocaleString()}</td>
                            <td><span className="badge">{entry.action}</span></td>
                            <td>{entry.actor ? entry.actor.fullName : 'System / not signed in'}</td>
                            <td>{entry.entityType ? `${entry.entityType} ${entry.entityId ?? ''}` : ''}</td>
                            <td>{entry.details}</td>
                            <td>{entry.ipAddress}</td>
                        </tr>
                    ))}
                    </tbody>
                </table>
            )}

            <div className="pager">
                <button disabled={page <= 0} onClick={() => goToPage(page - 1)}>Previous</button>
                <span>
          Page {page + 1} of {totalPages}
                    {data ? ` (${data.totalElements} entries)` : ''}
        </span>
                <button disabled={page + 1 >= totalPages} onClick={() => goToPage(page + 1)}>Next</button>
            </div>
        </section>
    )
}