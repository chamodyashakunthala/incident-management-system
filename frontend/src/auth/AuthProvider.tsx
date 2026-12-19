import { useCallback, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import {
    apiFetch,
    clearSession,
    getStoredUser,
    setUnauthorizedHandler,
    storeSession,
    updateStoredUser,
} from '../api/client'
import type { LoginResponse, User } from '../api/types'
import { AuthContext } from './AuthContext'

export function AuthProvider({ children }: { children: ReactNode }) {
    const [user, setUser] = useState<User | null>(() => getStoredUser())

    const logout = useCallback(() => {
        clearSession()
        setUser(null)
    }, [])

    useEffect(() => {
        setUnauthorizedHandler(logout)
        return () => setUnauthorizedHandler(null)
    }, [logout])

    useEffect(() => {
        if (!getStoredUser()) return
        apiFetch<User>('/api/users/me')
            .then((fresh) => {
                updateStoredUser(fresh)
                setUser(fresh)
            })
            .catch(() => {
                // a 401 already logs the user out through the handler above
            })
    }, [])

    const login = useCallback(async (email: string, password: string) => {
        const result = await apiFetch<LoginResponse>('/api/auth/login', {
            method: 'POST',
            body: { email, password },
            auth: false,
        })
        storeSession(result.token, result.user)
        setUser(result.user)
    }, [])

    const register = useCallback(
        async (fullName: string, email: string, password: string) => {
            await apiFetch<User>('/api/auth/register', {
                method: 'POST',
                body: { fullName, email, password },
                auth: false,
            })
            await login(email, password)
        },
        [login],
    )

    const value = useMemo(
        () => ({ user, login, register, logout }),
        [user, login, register, logout],
    )

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}