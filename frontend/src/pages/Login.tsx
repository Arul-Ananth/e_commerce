import { useState } from "react";
import type { ChangeEvent, FormEvent } from "react";
import { useNavigate, useLocation, Link as RouterLink } from "react-router-dom";
import { Box, Button, Link as MuiLink, TextField } from "@mui/material";
import { useAuth } from "../context/auth-context";
import ApiService, { extractApiErrorMessage } from "../api/ApiService";
import FormCard from "../components/FormCard";
import type { LoginRequest } from "../types/models";

function resolveSafeRedirect(rawTarget: string | null): string {
    if (!rawTarget) {
        return "/";
    }
    try {
        const decoded = decodeURIComponent(rawTarget);
        if (decoded.startsWith("/") && !decoded.startsWith("//")) {
            return decoded;
        }
    } catch {
        return "/";
    }
    return "/";
}

export default function Login() {
    const navigate = useNavigate();
    const location = useLocation();
    const { login } = useAuth();

    const [formData, setFormData] = useState<LoginRequest>({ email: "", password: "" });
    const [error, setError] = useState("");
    const [loading, setLoading] = useState(false);

    const from = new URLSearchParams(location.search).get("redirect") || "/";

    const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
        const { name, value } = e.target;
        setFormData((prev) => ({ ...prev, [name]: value }));
    };

    const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        setError("");
        setLoading(true);

        try {
            const response = await ApiService.login(formData);
            if (!response.token || !response.user) {
                setError("Invalid server response: Missing token or user data.");
                return;
            }

            login(response.token, response.user);
            navigate(resolveSafeRedirect(from), { replace: true });
        } catch (err) {
            console.error("Login Error:", err);
            setError(extractApiErrorMessage(err, "Invalid email or password"));
        } finally {
            setLoading(false);
        }
    };

    return (
        <FormCard title="Sign In" error={error}>
            <Box component="form" onSubmit={handleSubmit}>
                <TextField
                    margin="normal"
                    required
                    fullWidth
                    id="email"
                    label="Email Address"
                    name="email"
                    autoComplete="email"
                    autoFocus
                    value={formData.email}
                    onChange={handleChange}
                />
                <TextField
                    margin="normal"
                    required
                    fullWidth
                    name="password"
                    label="Password"
                    type="password"
                    id="password"
                    autoComplete="current-password"
                    value={formData.password}
                    onChange={handleChange}
                />

                <Button type="submit" fullWidth variant="contained" sx={{ mt: 3, mb: 2 }} disabled={loading}>
                    {loading ? "Signing in..." : "Sign In"}
                </Button>

                <Box display="flex" justifyContent="center">
                    <MuiLink component={RouterLink} to="/signup" variant="body2">
                        Don&apos;t have an account? Sign Up
                    </MuiLink>
                </Box>
            </Box>
        </FormCard>
    );
}
