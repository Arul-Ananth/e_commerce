import { useState } from "react";
import type { FormEvent, ChangeEvent } from "react";
import { Box, Button, TextField } from "@mui/material";
import { registerManager, extractApiErrorMessage } from "../../api/ApiService";
import FormCard from "../../components/FormCard";

interface ManagerForm {
    email: string;
    password: string;
    username: string;
}

type MessageState = { type: "success" | "error"; text: string } | null;

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export default function AddManager() {
    const [formData, setFormData] = useState<ManagerForm>({ email: "", password: "", username: "" });
    const [msg, setMsg] = useState<MessageState>(null);
    const [submitting, setSubmitting] = useState(false);

    const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
        const { name, value } = e.target;
        setFormData((prev) => ({ ...prev, [name]: value }));
    };

    const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        setMsg(null);

        const trimmedUsername = formData.username.trim();
        const trimmedEmail = formData.email.trim();

        if (!trimmedUsername) {
            setMsg({ type: "error", text: "Username is required." });
            return;
        }
        if (trimmedUsername.length > 50) {
            setMsg({ type: "error", text: "Username must be at most 50 characters." });
            return;
        }
        if (!EMAIL_PATTERN.test(trimmedEmail)) {
            setMsg({ type: "error", text: "Please enter a valid email address." });
            return;
        }
        if (formData.password.length < 8 || formData.password.length > 72) {
            setMsg({ type: "error", text: "Password must be between 8 and 72 characters." });
            return;
        }

        setSubmitting(true);
        try {
            await registerManager({
                username: trimmedUsername,
                email: trimmedEmail,
                password: formData.password,
            });
            setMsg({ type: "success", text: "Manager account created successfully!" });
            setFormData({ email: "", password: "", username: "" });
        } catch (error) {
            console.error("Manager creation failed", error);
            setMsg({ type: "error", text: extractApiErrorMessage(error, "Failed to create manager.") });
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <FormCard
            title="Create Manager Account"
            error={msg?.type === "error" ? msg.text : undefined}
            success={msg?.type === "success" ? msg.text : undefined}
        >
            <Box component="form" onSubmit={handleSubmit}>
                <TextField
                    fullWidth
                    required
                    label="Username"
                    margin="normal"
                    name="username"
                    value={formData.username}
                    onChange={handleChange}
                    slotProps={{ htmlInput: { maxLength: 50 } }}
                />
                <TextField
                    fullWidth
                    required
                    label="Email"
                    type="email"
                    margin="normal"
                    name="email"
                    value={formData.email}
                    onChange={handleChange}
                />
                <TextField
                    fullWidth
                    required
                    label="Password"
                    type="password"
                    margin="normal"
                    name="password"
                    value={formData.password}
                    onChange={handleChange}
                    helperText="8 to 72 characters"
                    slotProps={{ htmlInput: { minLength: 8, maxLength: 72 } }}
                />
                <Button type="submit" variant="contained" fullWidth sx={{ mt: 2 }} disabled={submitting}>
                    {submitting ? "Creating..." : "Create Manager"}
                </Button>
            </Box>
        </FormCard>
    );
}
