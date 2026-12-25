import { createTheme } from "@mui/material/styles";
import type { LinkProps } from "@mui/material/Link";
import LinkBehavior from "../components/LinkBehavior";

const theme = createTheme({
    cssVariables: {
        colorSchemeSelector: "data",
    },
    colorSchemes: {
        light: true,
        dark: true,
    },
    shape: {
        borderRadius: 8,
    },
    components: {
        MuiLink: {
            defaultProps: {
                component: LinkBehavior,
                underline: "hover",
            } as LinkProps,
        },
        MuiButtonBase: {
            defaultProps: {
                LinkComponent: LinkBehavior,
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
