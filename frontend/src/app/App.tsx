import { Provider } from "react-redux";
import { Toaster } from 'sonner'

import { Router } from "./router";
import { store } from "./store";


import "@styles/index.css";
import { ErrorBoundary } from "./providers/ErrorBoundery";



export function App() {
    return (
        <ErrorBoundary>
            <Provider store={store}>
                <Router />

                <Toaster position="top-right" richColors closeButton />
            </Provider>
        </ErrorBoundary>
    )
}