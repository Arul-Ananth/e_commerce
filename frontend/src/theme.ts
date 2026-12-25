import { createTheme } from "@mui/material/styles";

const theme = createTheme({
    palette: {
        mode: "dark",
        primary: { main: "#1976d2" },
        background: {
            default: "#121212",
            paper: "#1e1e1e",
        },
    },
    shape: {
        borderRadius: 8,
    },
    components: {
        MuiLink: {
            defaultProps: {
                underline: "hover",
            },
        },
        MuiPaper: {
            defaultProps: {
                elevation: 2,
            },
        },
    },
});

export default theme;
