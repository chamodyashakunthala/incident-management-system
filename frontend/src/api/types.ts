export type Role = 'ADMIN' | 'EMPLOYEE' | 'SUPPORT_ENGINEER'

export interface User {
    id: number
    fullName: string
    email: string
    role: Role
    createdAt: string
}

export interface LoginResponse {
    token: string
    tokenType: string
    expiresInSeconds: number
    user: User
}