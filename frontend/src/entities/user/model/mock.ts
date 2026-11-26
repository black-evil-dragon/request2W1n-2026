import type { Role, User } from "./types";

export const MOCK_USER: User = {
    id: 'demo-1',
    email: 'demo@hackathon.dev',
    name: 'Demo User',
    role: 'admin',
}

export const MOCK_USERS: Record<Role, User> = {
    admin: { id: 'u-1', email: 'admin@hack.dev', name: 'Alice Admin', role: 'admin' },
    manager: { id: 'u-2', email: 'manager@hack.dev', name: 'Bob Manager', role: 'manager' },
    user: { id: 'u-3', email: 'user@hack.dev', name: 'Charlie User', role: 'user' },
}