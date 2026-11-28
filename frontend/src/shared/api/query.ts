import { fetchBaseQuery, type BaseQueryFn } from '@reduxjs/toolkit/query/react';
import { clearAccessToken, getAccessToken, setAccessToken } from '@shared/utils/localStorage';
import { USER_API } from './endpoints';

const rawBaseQuery = fetchBaseQuery({
    baseUrl: '/',
    prepareHeaders: (headers) => {
        const token = getAccessToken();
        if (token) headers.set('Authorization', `Bearer ${token}`);
        return headers;
    },
});


let refreshPromise: Promise<any> | null = null;

export const apiBaseQuery: BaseQueryFn = async (args, api, extraOptions) => {
    const url = typeof args === 'string' ? args : args.url;
    const isRefreshRequest = url === USER_API.REFRESH_SESSION;

    let result = await rawBaseQuery(args, api, extraOptions);

    if (result.error?.status === 401 && !isRefreshRequest) {
        if (!refreshPromise) {
            refreshPromise = (async () => {
                try {
                    return await rawBaseQuery(
                        { url: USER_API.REFRESH_SESSION, method: 'POST' },
                        api,
                        extraOptions
                    );
                } finally {
                    refreshPromise = null;
                }
            })();
        }


        const refresh = await refreshPromise;

        if (!refresh.error) {
            const token = (refresh.data as { token?: string } | undefined)?.token;
            if (token) setAccessToken(token);

            result = await rawBaseQuery(args, api, extraOptions);
        } else {
            clearAccessToken();
        }
    }

    return result;
};