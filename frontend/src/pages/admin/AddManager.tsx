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

export default function AddManager() {
    const [formData, setFormData] = useState<ManagerForm>({ email: "", password: "", username: "" });
    const [msg, setMsg] = useState<MessageState>(null);

    const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
        const { name, value } = e.target;
        setFormData((prev) => ({ ...prev, [name]: value }));
    };

    const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        try {
            await registerManager(formData);
            setMsg({ type: "success", text: "Manager account created successfully!" });
            setFormData({ email: "", password: "", username: "" });
        } catch (error) {
            console.error("Manager creation failed", error);
            setMsg({ type: "error", text: extractApiErrorMessage(error, "Failed to create manager.") });
        }
    };

    return (
        <FormCard
            title="Create Manager Account"
            error={msg?.type === "error" ? msg.text : undefined}
            success={msg?.type === "success" ? msg.text : undefined}
        >
            <Box component="form" onSubmit={handleSubmit}>
                <TextField fullWidth label="Username" margin="normal" name="username" value={formData.username} onChange={handleChange} />
                <TextField fullWidth label="Email" margin="normal" name="email" value={formData.email} onChange={handleChange} />
                <TextField fullWidth label="Password" type="password" margin="normal" name="password" value={formData.password} onChange={handleChange} />
                <Button type="submit" variant="contained" fullWidth sx={{ mt: 2 }}>
                    Create Manager
                </Button>
            </Box>
        </FormCard>
    );
}
