import { Outlet } from "react-router-dom";


import { BookingFilterProvider } from "@widgets/booking-filter";

export const BookingLayout = () => {
    return (<>
        <BookingFilterProvider>
            <Outlet />
        </BookingFilterProvider>
    </>);
};