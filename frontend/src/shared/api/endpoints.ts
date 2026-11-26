import type { ID } from "./types";


export const HEALTH_API = {
    CHECK: "/health",
} as const;


export const USER_API = {
    GET_ME: "/api/me",
} as const;