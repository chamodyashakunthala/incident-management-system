import type { User } from './types'

const TOKEN_KEY = 'ims.token'
const USER_KEY = 'ims.user'

export class ApiError extends Error {
    status: number

    constructor(status: number, message: string) {
        super(message)
        this.status = status
    }
}

let unauthorizedHandler: (() => void) | null = null

export function setUnauthorizedHandler(handler: (() => void) | null) {
    unauthorizedHandler = handler
}

export function getStoredToken(): string | null {
    return sessionStorage.getItem(TOKEN_KEY)
}

export function getStoredUser(): User | null {
    const raw = sessionStorage.getItem(USER_KEY)
    if (!raw) return null
    try {
        return JSON.parse(raw) as User
    } catch {
        return null
    }
}
export function updateStoredUser(user: User) {
    sessionStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function storeSession(token: string, user: User) {
    sessionStorage.setItem(TOKEN_KEY, token)
    sessionStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearSession() {
    sessionStorage.removeItem(TOKEN_KEY)
    sessionStorage.removeItem(USER_KEY)
}

interface RequestOptions {
    method?: string
    body?: unknown
    auth?: boolean
}

export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
    const headers: Record<string, string> = {}
    if (options.body !== undefined) {
        headers['Content-Type'] = 'application/json'
    }
    const token = getStoredToken()
    const useAuth = options.auth !== false
    if (useAuth && token) {
        headers['Authorization'] = `Bearer ${token}`
    }

    let response: Response
    try {
        response = await fetch(path, {
            method: options.method ?? 'GET',
            headers,
            body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
        })
    } catch {
        throw new ApiError(0, 'Cannot reach the server')
    }

    if (response.status === 401 && useAuth && token) {
        unauthorizedHandler?.()
    }

    if (!response.ok) {
        let message = `Request failed (${response.status})`
        try {
            const data = await response.json()
            if (data && typeof data.message === 'string') {
                message = data.message
            }
        } catch {
            // the error had no JSON body, keep the default message
        }
        throw new ApiError(response.status, message)
    }

    if (response.status === 204) {
        return undefined as T
    }
    return (await response.json()) as T
}