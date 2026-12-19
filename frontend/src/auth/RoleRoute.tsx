import { Navigate, Outlet } from 'react-router-dom'
import type { Role } from '../api/types'
import { useAuth } from './useAuth'

export function RoleRoute({ roles }: { roles: Role[] }) {
    const { user } = useAuth()
    return user && roles.includes(user.role) ? <Outlet /> : <Navigate to="/" replace />
}