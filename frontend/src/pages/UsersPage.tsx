import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { ApiError, apiFetch } from '../api/client'
import type { AdminUser, PageResponse, Role } from '../api/types'
import { useAuth } from '../auth/useAuth'

const ROLES: Role[] = ['ADMIN', 'EMPLOYEE', 'SUPPORT_ENGINEER']
const PAGE_SIZE = 10

interface Result {
    key: string
    data?: PageResponse<AdminUser>
    error?: string
}

export function UsersPage() {
    const { user: me } = useAuth()
    const [params, setParams] = useSearchParams()
    const page = Math.max(Number(params.get('page') ?? '0') || 0, 0)

    const [reloadCount, setReloadCount] = useState(0)
    const [result, setResult] = useState<Result | null>(null)
    const [actionError, setActionError] = useState<string | null>(null)
    const [busyId, setBusyId] = useState<number | null>(null)

    const url = `/api/admin/users?page=${page}&size=${PAGE_SIZE}`
    const key = `${url}#${reloadCount}`

    useEffect(() => {
        let cancelled = false
        apiFetch<PageResponse<AdminUser>>(url)
            .then((data) => {
                if (!cancelled) setResult({ key, data })
            })
            .catch((e) => {
                if (!cancelled) {
                    setResult({ key, error: e instanceof ApiError ? e.message : 'Something went wrong' })
                }
            })
        return () => {
            cancelled = true
        }
    }, [url, key])

    const loading = result?.key !== key
    const data = result?.data
    const totalPages = Math.max(data?.totalPages ?? 1, 1)

    async function change(userId: number, path: string, body: unknown) {
        setActionError(null)
        setBusyId(userId)
        try {
            await apiFetch(`/api/admin/users/${userId}/${path}`, { method: 'PATCH', body })
            setReloadCount((count) => count + 1)
        } catch (e) {
            setActionError(e instanceof ApiError ? e.message : 'Something went wrong')
        } finally {
            setBusyId(null)
        }
    }

    function goToPage(next: number) {
        setParams(next > 0 ? { page: String(next) } : {})
    }

    return (
        <section>
            <h1>Users</h1>
            <p className="meta">
                Role and account changes take effect immediately. You cannot change your own account.
            </p>

            {actionError && <p className="error" role="alert">{actionError}</p>}
            {result?.error && <p className="error" role="alert">{result.error}</p>}
            {loading && <p>Loading...</p>}

            {!loading && data && (
                <table className="table">
                    <thead>
                    <tr>
                        <th>ID</th>
                        <th>Name</th>
                        <th>Email</th>
                        <th>Role</th>
                        <th>Account</th>
                        <th>Created</th>
                    </tr>
                    </thead>
                    <tbody>
                    {data.content.map((u) => {
                        const isMe = u.id === me?.id
                        return (
                            <tr key={u.id}>
                                <td>{u.id}</td>
                                <td>{u.fullName}{isMe && ' (you)'}</td>
                                <td>{u.email}</td>
                                <td>
                                    <select
                                        value={u.role}
                                        disabled={isMe || busyId === u.id}
                                        onChange={(e) => change(u.id, 'role', { role: e.target.value })}
                                    >
                                        {ROLES.map((r) => (
                                            <option key={r} value={r}>{r}</option>
                                        ))}
                                    </select>
                                </td>
                                <td>
                    <span className={`badge ${u.active ? 'status-RESOLVED' : 'status-CLOSED'}`}>
                      {u.active ? 'Active' : 'Disabled'}
                    </span>{' '}
                                    <button
                                        className="secondary"
                                        disabled={isMe || busyId === u.id}
                                        onClick={() => change(u.id, 'active', { active: !u.active })}
                                    >
                                        {u.active ? 'Disable' : 'Enable'}
                                    </button>
                                </td>
                                <td>{new Date(u.createdAt).toLocaleDateString()}</td>
                            </tr>
                        )
                    })}
                    </tbody>
                </table>
            )}

            <div className="pager">
                <button disabled={page <= 0} onClick={() => goToPage(page - 1)}>Previous</button>
                <span>
          Page {page + 1} of {totalPages}
                    {data ? ` (${data.totalElements} users)` : ''}
        </span>
                <button disabled={page + 1 >= totalPages} onClick={() => goToPage(page + 1)}>Next</button>
            </div>
        </section>
    )
}