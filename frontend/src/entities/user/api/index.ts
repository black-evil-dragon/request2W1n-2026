import { API } from '@shared/api';
import { MOCK_USERS } from '../model/mock';
import type { Role, User } from '../model/types';

let mockRole: Role = 'admin'
export function setMockRole(role: Role) {
    mockRole = role
}

export const userApi = API.injectEndpoints({
    endpoints: (build) => ({
        getMe: build.query<User, void>({
            queryFn: () => ({ data: MOCK_USERS[mockRole] }),
            providesTags: ['User'],
        }),
    }),
    overrideExisting: false,
})

export const { useGetMeQuery, useLazyGetMeQuery } = userApi