import { configureStore } from '@reduxjs/toolkit';
import { API } from '@shared/api';
import { useDispatch, useSelector, type TypedUseSelectorHook } from 'react-redux';




export const store = configureStore({
    reducer: {
        [API.reducerPath]: API.reducer,
    },


    middleware: (getDefaultMiddleware) =>
        getDefaultMiddleware().concat(
            API.middleware,
        ),
});



export type RootState = ReturnType<typeof store.getState>;
export type AppDispatch = typeof store.dispatch;


export const useAppDispatch: () => AppDispatch = useDispatch;
export const useAppSelector: TypedUseSelectorHook<RootState> = useSelector;

