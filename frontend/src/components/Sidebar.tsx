import {
    Drawer,
    List,
    ListItem,
    ListItemButton,
    ListItemText,
    ListSubheader,
    Divider,
    IconButton,
    Toolbar,
    useMediaQuery,
} from "@mui/material";
import CloseIcon from "@mui/icons-material/Close";
import { useTheme } from "@mui/material/styles";
import { useLocation, useNavigate } from "react-router-dom";
import { DRAWER_WIDTH } from "../constants/layout";
import { useAuth } from "../context/auth-context";
import { hasRole } from "../utils/authUtils";

interface SidebarProps {
    drawerOpen: boolean;
    toggleDrawer: (nextState?: boolean) => void;
    categories?: string[];
    selectedCategory?: string;
    setSelectedCategory?: (value: string) => void;
    temporaryOnly?: boolean;
}

const ADMIN_LINKS = [
    { label: "Admin Dashboard", path: "/admin/dashboard" },
    { label: "Add Product", path: "/admin/add-product" },
    { label: "Add Manager", path: "/admin/add-manager" },
    { label: "Manage Users", path: "/admin/users" },
];

const MANAGER_LINKS = [
    { label: "Manager Dashboard", path: "/manager/dashboard" },
    { label: "Add Product", path: "/manager/add-product" },
    { label: "Manage Users", path: "/manager/users" },
];

const Sidebar = ({
    drawerOpen,
    toggleDrawer,
    categories,
    selectedCategory,
    setSelectedCategory,
    temporaryOnly = false,
}: SidebarProps) => {
    const theme = useTheme();
    const isSmall = useMediaQuery(theme.breakpoints.down("md"));
    const navigate = useNavigate();
    const location = useLocation();
    const { user } = useAuth();

    const isAdmin = hasRole(user, "ROLE_ADMIN");
    const isManagerOnly = hasRole(user, "ROLE_MANAGER") && !isAdmin;
    const useTemporary = temporaryOnly || isSmall;
    const showCategories = Boolean(categories && setSelectedCategory);

    const handleClose = () => toggleDrawer(false);

    const handleNavigate = (path: string) => {
        navigate(path);
        if (useTemporary) {
            handleClose();
        }
    };

    const roleLinks = isAdmin ? ADMIN_LINKS : isManagerOnly ? MANAGER_LINKS : [];
    const roleSectionTitle = isAdmin ? "Admin" : "Manager";

    return (
        <Drawer
            variant={useTemporary ? "temporary" : "persistent"}
            anchor="left"
            open={drawerOpen}
            onClose={handleClose}
            slotProps={{
                root: { keepMounted: true },
                paper: {
                    sx: {
                        width: DRAWER_WIDTH,
                        boxSizing: "border-box",
                        transition: "transform 225ms ease, width 0.3s ease",
                        overflowX: "hidden",
                    },
                },
            }}
            sx={{
                width: !useTemporary && drawerOpen ? DRAWER_WIDTH : 0,
                flexShrink: 0,
            }}
        >
            <Toolbar sx={{ justifyContent: "flex-end" }}>
                <IconButton aria-label="close sidebar" onClick={handleClose}>
                    <CloseIcon />
                </IconButton>
            </Toolbar>
            <Divider />

            <List>
                <ListItem disablePadding>
                    <ListItemButton selected={location.pathname === "/"} onClick={() => handleNavigate("/")}>
                        <ListItemText primary="Storefront" />
                    </ListItemButton>
                </ListItem>
            </List>

            {roleLinks.length > 0 && (
                <>
                    <Divider />
                    <List subheader={<ListSubheader component="div">{roleSectionTitle}</ListSubheader>}>
                        {roleLinks.map((item) => (
                            <ListItem key={item.path} disablePadding>
                                <ListItemButton
                                    selected={location.pathname === item.path}
                                    onClick={() => handleNavigate(item.path)}
                                >
                                    <ListItemText primary={item.label} />
                                </ListItemButton>
                            </ListItem>
                        ))}
                    </List>
                </>
            )}

            {showCategories && categories && setSelectedCategory && (
                <>
                    <Divider />
                    <List subheader={<ListSubheader component="div">Categories</ListSubheader>}>
                        <ListItem disablePadding>
                            <ListItemButton
                                onClick={() => {
                                    setSelectedCategory("All");
                                    if (useTemporary) {
                                        handleClose();
                                    }
                                }}
                                selected={selectedCategory === "All"}
                            >
                                <ListItemText primary="All Categories" />
                            </ListItemButton>
                        </ListItem>
                        {categories
                            .filter((category) => category !== "All")
                            .map((category) => (
                                <ListItem key={category} disablePadding>
                                    <ListItemButton
                                        onClick={() => {
                                            setSelectedCategory(category);
                                            if (useTemporary) {
                                                handleClose();
                                            }
                                        }}
                                        selected={selectedCategory === category}
                                    >
                                        <ListItemText primary={category} />
                                    </ListItemButton>
                                </ListItem>
                            ))}
                    </List>
                </>
            )}

            {!useTemporary && (
                <>
                    <Divider />
                    <List>
                        <ListItem disablePadding>
                            <ListItemButton onClick={handleClose}>
                                <ListItemText primary="Close" />
                            </ListItemButton>
                        </ListItem>
                    </List>
                </>
            )}
        </Drawer>
    );
};

export default Sidebar;
