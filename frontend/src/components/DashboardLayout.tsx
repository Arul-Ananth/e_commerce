import type { PropsWithChildren } from "react";
import { Box, Button, Container, Grid, Paper, Typography } from "@mui/material";

export interface DashboardAction {
    label: string;
    onClick: () => void;
}

interface DashboardLayoutProps extends PropsWithChildren {
    title: string;
    subtitle: string;
    actions: DashboardAction[];
    maxWidth?: "md" | "lg";
}

export default function DashboardLayout({
    title,
    subtitle,
    actions,
    maxWidth = "lg",
    children,
}: DashboardLayoutProps) {
    return (
        <Container maxWidth={maxWidth} sx={{ py: 4 }}>
            <Paper elevation={3} sx={{ p: { xs: 3, sm: 4 } }}>
                <Typography component="h1" variant="h4" fontWeight="bold" gutterBottom>
                    {title}
                </Typography>
                <Typography variant="body1" color="text.secondary" sx={{ mb: 3 }}>
                    {subtitle}
                </Typography>

                <Grid container spacing={2}>
                    {actions.map((action) => (
                        <Grid key={action.label} size={{ xs: 12, sm: 6, md: 4 }}>
                            <Button fullWidth variant="contained" onClick={action.onClick}>
                                {action.label}
                            </Button>
                        </Grid>
                    ))}
                </Grid>

                {children && <Box sx={{ mt: 4 }}>{children}</Box>}
            </Paper>
        </Container>
    );
}
