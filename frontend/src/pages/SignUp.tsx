import { useState } from "react";
import type { ChangeEvent, FormEvent } from "react";
import { Box, Button, Link as MuiLink, TextField } from "@mui/material";
import { Link as RouterLink, useNavigate } from "react-router-dom";
import apiService, { extractApiErrorMessage } from "../api/ApiService";
import FormCard from "../components/FormCard";

interface SignUpForm {
    username: string;
    email: string;
    password: string;
    confirmPassword: string;
    captcha: string;
}

function SignUp() {
    const [formData, setFormData] = useState<SignUpForm>({
        username: "",
        email: "",
        password: "",
        confirmPassword: "",
        captcha: "",
    });

    const [error, setError] = useState("");
    const [submitting, setSubmitting] = useState(false);
    const navigate = useNavigate();

    const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
        const { name, value } = e.target;
        setFormData((prev) => ({ ...prev, [name]: value }));
    };

    const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        setError("");

        if (formData.password !== formData.confirmPassword) {
            setError("Passwords do not match.");
            return;
        }
        if (formData.captcha !== "1234") {
            setError("Invalid captcha. Please enter 1234 for demo.");
            return;
        }

        try {
            setSubmitting(true);
            await apiService.signup({
                username: formData.username,
                email: formData.email,
                password: formData.password,
            });

            navigate("/login");
        } catch (err) {
            console.error("Signup failed:", err);
            setError(extractApiErrorMessage(err, "Signup failed. Please try again."));
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <FormCard title="Sign Up" error={error}>
            <Box component="form" onSubmit={handleSubmit}>
                <TextField label="Username" name="username" fullWidth margin="normal" required value={formData.username} onChange={handleChange} />
                <TextField label="Email" name="email" type="email" fullWidth margin="normal" required value={formData.email} onChange={handleChange} />
                <TextField label="Password" name="password" type="password" fullWidth margin="normal" required value={formData.password} onChange={handleChange} />
                <TextField label="Confirm Password" name="confirmPassword" type="password" fullWidth margin="normal" required value={formData.confirmPassword} onChange={handleChange} />
                <TextField
                    label="Captcha"
                    name="captcha"
                    fullWidth
                    margin="normal"
                    required
                    value={formData.captcha}
                    onChange={handleChange}
                    helperText='Enter "1234" for demo'
                />

                <Button type="submit" fullWidth variant="contained" sx={{ mt: 3, mb: 2 }} disabled={submitting}>
                    {submitting ? "Signing up..." : "Sign Up"}
                </Button>

                <Box display="flex" justifyContent="center">
                    <MuiLink component={RouterLink} to="/login" variant="body2">
                        Already have an account? Sign In
                    </MuiLink>
                </Box>
            </Box>
        </FormCard>
    );
}

export default SignUp;
