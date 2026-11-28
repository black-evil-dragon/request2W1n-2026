export const ROLES = {
    ADMIN: 'admin',
    MANAGER: 'manager',
    USER: 'user',
} as const;

export type Role = (typeof ROLES)[keyof typeof ROLES];

export interface User {
    id: string;
    email: string;
    name: string;
    role: Role;
}

export interface AuthResponse {
    user: User
    token: string
    role: Role
}

export interface SignInRequest {
    email: string
    password: string
}

export interface SignUpRequest {
    email: string
    password: string
}

export const hasRole = (user: User | null, allowed?: readonly Role[]): boolean =>
    !!user && (!allowed || allowed.length === 0 || allowed.includes(user.role));