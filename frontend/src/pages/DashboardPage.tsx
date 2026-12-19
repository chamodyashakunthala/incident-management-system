import { useEffect, useState } from 'react'
import { ApiError, apiFetch } from '../api/client'
import type { DashboardStats } from '../api/types'

const REFRESH_MS = 30_000

function Bars({ title, counts, total }: { title: string; counts: Record<string, number>; total: number }) {
    return (
        <div className="panel">
            <h2>{title}</h2>
            {Object.entries(counts).map(([name, value]) => (
                <div key={name} className="bar-row">
                    <span className="bar-label">{name}</span>
                    <div className="bar-track">
                        <div className="bar-fill" style={{ width: `${(value / Math.max(total, 1)) * 100}%` }} />
                    </div>
                    <span className="bar-value">{value}</span>
                </div>
            ))}
        </div>
    )
}

export function DashboardPage() {
    const [stats, setStats] = useState<DashboardStats | null>(null)
    const [error, setError] = useState<string | null>(null)

    useEffect(() => {
        let cancelled = false

        function load() {
            apiFetch<DashboardStats>('/api/dashboard/stats')
                .then((data) => {
                    if (!cancelled) {
                        setStats(data)
                        setError(null)
                    }
                })
                .catch((e) => {
                    if (!cancelled) setError(e instanceof ApiError ? e.message : 'Something went wrong')
                })
        }

        load()
        const timer = setInterval(load, REFRESH_MS)
        return () => {
            cancelled = true
            clearInterval(timer)
        }
    }, [])

    return (
        <section>
            <h1>Dashboard</h1>
            {error && <p className="error" role="alert">{error}</p>}
            {!stats && !error && <p>Loading...</p>}
            {stats && (
                <>
                    <div className="cards">
                        <div className="stat"><span>{stats.totalIncidents}</span>Total incidents</div>
                        <div className="stat"><span>{stats.createdToday}</span>Created today</div>
                        <div className="stat warn"><span>{stats.unassignedOpen}</span>Open and unassigned</div>
                    </div>
                    <div className="columns">
                        <Bars title="By status" counts={stats.byStatus} total={stats.totalIncidents} />
                        <Bars title="By priority" counts={stats.byPriority} total={stats.totalIncidents} />
                    </div>
                    <p className="meta">
                        Computed {new Date(stats.generatedAt).toLocaleTimeString()} (cached for up to 60 seconds,
                        refreshed here every 30 seconds)
                    </p>
                </>
            )}
        </section>
    )
}