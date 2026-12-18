export type Role = 'ADMIN' | 'EMPLOYEE' | 'SUPPORT_ENGINEER'
export type Priority = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW'
export type IncidentStatus = 'OPEN' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED'

export interface User {
    id: number
    fullName: string
    email: string
    role: Role
    createdAt: string
}

export interface UserSummary {
    id: number
    fullName: string
    email: string
}

export interface LoginResponse {
    token: string
    tokenType: string
    expiresInSeconds: number
    user: User
}

export interface Incident {
    id: number
    title: string
    description: string
    priority: Priority
    status: IncidentStatus
    reporter: UserSummary
    assignee: UserSummary | null
    createdAt: string
    updatedAt: string
    resolvedAt: string | null
}

export interface PageResponse<T> {
    content: T[]
    page: number
    size: number
    totalElements: number
    totalPages: number
}