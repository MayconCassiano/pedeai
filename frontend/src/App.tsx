import { Navigate, Route, Routes } from "react-router-dom";
import AdminLayout from "./pages/admin/AdminLayout";
import AdminCategories from "./pages/admin/AdminCategories";
import AdminExtras from "./pages/admin/AdminExtras";
import AdminLogin from "./pages/admin/AdminLogin";
import AdminOrders from "./pages/admin/AdminOrders";
import AdminAvailability from "./pages/admin/AdminAvailability";
import AdminDashboard from "./pages/admin/AdminDashboard";
import AdminProducts from "./pages/admin/AdminProducts";
import AdminSettings from "./pages/admin/AdminSettings";
import CartPage from "./pages/CartPage";
import CheckoutPage from "./pages/CheckoutPage";
import HomePage from "./pages/HomePage";
import OrderPage from "./pages/OrderPage";

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<HomePage />} />
      <Route path="/carrinho" element={<CartPage />} />
      <Route path="/checkout" element={<CheckoutPage />} />
      <Route path="/pedido/:orderDate/:code" element={<OrderPage />} />
      <Route path="/admin/login" element={<AdminLogin />} />
      <Route path="/admin" element={<AdminLayout />}>
        <Route index element={<AdminOrders />} />
        <Route path="dashboard" element={<AdminDashboard />} />
        <Route path="categorias" element={<AdminCategories />} />
        <Route path="produtos" element={<AdminProducts />} />
        <Route path="disponibilidade" element={<AdminAvailability />} />
        <Route path="adicionais" element={<AdminExtras />} />
        <Route path="configuracoes" element={<AdminSettings />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
