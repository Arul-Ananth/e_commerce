import { Button, Card, CardContent, Container, Stack, Typography } from "@mui/material";
import { useMemo } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { KeyValueRow } from "../components/PageState";

export default function LoadTestCheckout() {
    const navigate = useNavigate();
    const [params] = useSearchParams();

    const sessionId = params.get("sessionId") || "";
    const paymentId = params.get("paymentId") || "";
    const orderId = params.get("orderId") || "";

    const details = useMemo(
        () =>
            [
                ["Order", orderId],
                ["Session", sessionId],
                ["Payment", paymentId],
            ].filter(([, value]) => Boolean(value)),
        [orderId, paymentId, sessionId],
    );

    return (
        <Container maxWidth="sm" sx={{ py: 4 }}>
            <Card>
                <CardContent>
                    <Stack spacing={2}>
                        <Typography variant="h5">Load-Test Checkout</Typography>
                        <Typography variant="body2" color="text.secondary">
                            This local checkout page is used when the backend runs with APP_PAYMENT_GATEWAY=loadtest.
                            No Stripe or Razorpay API call is made.
                        </Typography>

                        {details.map(([label, value]) => (
                            <KeyValueRow key={label} label={label} value={value} />
                        ))}

                        <Button variant="contained" onClick={() => navigate("/")}>
                            Return to Store
                        </Button>
                    </Stack>
                </CardContent>
            </Card>
        </Container>
    );
}
