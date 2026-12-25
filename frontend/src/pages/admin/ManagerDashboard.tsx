import { useNavigate } from "react-router-dom";
import DashboardLayout from "../../components/DashboardLayout";

export default function ManagerDashboard() {
    const navigate = useNavigate();

    const actions = [
        { label: "Add Product", onClick: () => navigate("/manager/add-product") },
        { label: "Manage Users", onClick: () => navigate("/manager/users") },
    ];

    return (
        <DashboardLayout
            title="Manager Dashboard"
            subtitle="Manage products and review users."
            actions={actions}
            maxWidth="md"
        />
    );
}
