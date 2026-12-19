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
export interface Comment {
    id: number
    incidentId: number
    author: UserSummary
    content: string
    createdAt: string
}

export type ActivityType =
    | 'INCIDENT_CREATED'
    | 'ASSIGNED'
    | 'STATUS_CHANGED'
    | 'COMMENT_ADDED'

export interface Activity {
    id: number
    type: ActivityType
    actor: UserSummary
    oldValue: string | null
    newValue: string | null
    createdAt: string
}

export interface AdminUser {
    id: number
    fullName: string
    email: string
    role: Role
    active: boolean
    createdAt: string
}