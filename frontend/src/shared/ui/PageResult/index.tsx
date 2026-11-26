import type { ReactNode } from "react";

import { cn } from "@shared/lib/cn";



type Tone = 'default' | 'danger' | 'warning' | 'info';

export interface PageResultProps {
    visual?: ReactNode;
    title: ReactNode;
    description?: ReactNode;
    actions?: ReactNode;
    tone?: Tone;
    compact?: boolean;
    className?: string;
}

export const PageResult = ({
    visual,
    title,
    description,
    actions,
}: PageResultProps) => {
    return (
        <div>
            {visual && (
                <div>
                    {visual}
                </div>
            )}

            <h1>{title}</h1>

            {description && (
                <div>{description}</div>
            )}

            {actions && <div>{actions}</div>}
        </div>
    );
};