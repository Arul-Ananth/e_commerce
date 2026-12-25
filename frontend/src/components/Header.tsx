import { AppBar, Toolbar, Typography, Button, IconButton, Badge, Box, Link as MuiLink, Tooltip } from "@mui/material";
import { useColorScheme } from "@mui/material/styles";
import ShoppingCartIcon from "@mui/icons-material/ShoppingCart";
import MenuIcon from "@mui/icons-material/Menu";
import LightModeIcon from "@mui/icons-material/LightMode";
import DarkModeIcon from "@mui/icons-material/DarkMode";
import SettingsBrightnessIcon from "@mui/icons-material/SettingsBrightness";
import { useNavigate } from "react-router-dom";
import { useCart } from "../global_component/cart-context";
import { useAuth } from "../global_component/auth-context";

interface HeaderProps {
    onMenuClick: (nextState?: boolean) => void;
}

const MODE_ORDER = ["system", "light", "dark"] as const;

export default function Header({ onMenuClick }: HeaderProps) {
    const navigate = useNavigate();
    const { cartCount } = useCart();
    const { isAuthenticated, logout, user } = useAuth();
    const { mode, setMode } = useColorScheme();

    const currentMode = mode ?? "system";

    const handleCycleColorMode = () => {
        const nextIndex = (MODE_ORDER.indexOf(currentMode) + 1) % MODE_ORDER.length;
        setMode(MODE_ORDER[nextIndex]);
    };

    const modeLabel =
        currentMode === "light"
            ? "Theme: Light (switch to Dark)"
            : currentMode === "dark"
              ? "Theme: Dark (switch to System)"
              : "Theme: System (switch to Light)";

    const modeIcon =
        currentMode === "light" ? (
            <LightModeIcon />
        ) : currentMode === "dark" ? (
            <DarkModeIcon />
        ) : (
            <SettingsBrightnessIcon />
        );

    const handleLoginLogout = () => {
        if (isAuthenticated) {
            logout();
            navigate("/");
            return;
        }
        navigate("/login");
    };

    return (
        <AppBar position="static">
            <Toolbar>
                <IconButton
                    color="inherit"
                    edge="start"
                    aria-label="Toggle category menu"
                    sx={{ mr: 1 }}
                    onClick={() => onMenuClick()}
                >
                    <MenuIcon />
                </IconButton>

                <Box sx={{ flexGrow: 1 }}>
                    <MuiLink href="/" color="inherit" underline="none" variant="h6">
                        E-Commerce
                    </MuiLink>
                </Box>

                <Box sx={{ display: "flex", alignItems: "center", gap: 1 }}>
                    {isAuthenticated && user && (
                        <Typography variant="body2" sx={{ mr: 1, display: { xs: "none", sm: "block" } }}>
                            Hello, {user.username || user.email}
                        </Typography>
                    )}

                    <Tooltip title={modeLabel}>
                        <IconButton color="inherit" aria-label={modeLabel} onClick={handleCycleColorMode}>
                            {modeIcon}
                        </IconButton>
                    </Tooltip>

                    <IconButton
                        color="inherit"
                        aria-label="View shopping cart"
                        onClick={() => navigate("/checkout")}
                    >
                        <Badge badgeContent={cartCount} color="error">
                            <ShoppingCartIcon />
                        </Badge>
                    </IconButton>

                    <Button color="inherit" onClick={handleLoginLogout}>
                        {isAuthenticated ? "Logout" : "Login"}
                    </Button>
                </Box>
            </Toolbar>
        </AppBar>
    );
}
