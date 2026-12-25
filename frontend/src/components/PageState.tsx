import type { ReactNode } from "react";
import { Alert, Box, CircularProgress, Container, Stack, Typography } from "@mui/material";
import type { AlertProps } from "@mui/material";

interface LoadingStateProps {
    label?: string;
    fullHeight?: boolean;
}

export function LoadingState({ label, fullHeight = false }: LoadingStateProps) {
    return (
        <Stack
            role="status"
            aria-live="polite"
            alignItems="center"
            justifyContent="center"
            spacing={2}
            sx={{
                py: 6,
                minHeight: fullHeight ? "60vh" : undefined,
                width: "100%",
            }}
        >
            <CircularProgress />
            {label && (
                <Typography variant="body2" color="text.secondary">
                    {label}
                </Typography>
            )}
        </Stack>
    );
}

interface StatusMessageProps {
    severity?: AlertProps["severity"];
    message: string;
    action?: ReactNode;
}

export function StatusMessage({ severity = "info", message, action }: StatusMessageProps) {
    return (
        <Container maxWidth="md" sx={{ py: 4 }}>
            <Alert severity={severity} action={action}>
                {message}
            </Alert>
        </Container>
    );
}

interface KeyValueRowProps {
    label: ReactNode;
    value: ReactNode;
}

export function KeyValueRow({ label, value }: KeyValueRowProps) {
    return (
        <Stack direction="row" alignItems="center" justifyContent="space-between" spacing={2}>
            {typeof label === "string" || typeof label === "number" ? (
                <Typography variant="body2" color="text.secondary">
                    {label}
                </Typography>
            ) : (
                label
            )}
            {typeof value === "string" || typeof value === "number" ? (
                <Box component="span">
                    <Typography variant="body2" sx={{ wordBreak: "break-word", textAlign: "right" }}>
                        {value}
                    </Typography>
                </Box>
            ) : (
                value
            )}
        </Stack>
    );
}
