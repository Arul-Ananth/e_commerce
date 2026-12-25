import type { PropsWithChildren } from "react";
import { Alert, Box, Container, Paper, Typography } from "@mui/material";
import type { Breakpoint, TypographyProps } from "@mui/material";

interface FormCardProps extends PropsWithChildren {
    title: string;
    maxWidth?: Breakpoint | false;
    titleAlign?: TypographyProps["align"];
    titleVariant?: TypographyProps["variant"];
    error?: string;
    success?: string;
}

export default function FormCard({
    title,
    maxWidth = "xs",
    titleAlign = "center",
    titleVariant = "h5",
    error,
    success,
    children,
}: FormCardProps) {
    return (
        <Container component="main" maxWidth={maxWidth}>
            <Box
                sx={{
                    my: { xs: 4, sm: 6 },
                    display: "flex",
                    flexDirection: "column",
                    alignItems: "center",
                }}
            >
                <Paper elevation={3} sx={{ p: { xs: 3, sm: 4 }, width: "100%" }}>
                    <Typography component="h1" variant={titleVariant} align={titleAlign} fontWeight="bold" gutterBottom sx={{ mb: 2.5 }}>
                        {title}
                    </Typography>

                    {error && (
                        <Alert severity="error" sx={{ mb: 2 }}>
                            {error}
                        </Alert>
                    )}
                    {success && (
                        <Alert severity="success" sx={{ mb: 2 }}>
                            {success}
                        </Alert>
                    )}

                    {children}
                </Paper>
            </Box>
        </Container>
    );
}
