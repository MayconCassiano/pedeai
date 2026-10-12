import { lazy, Suspense } from "react";
import { Navigate, Route, Routes } from "react-router-dom";
import { AdminScope } from "./adminScope";
import PageTransition from "./components/PageTransition";
import { CustomerScope } from "./customerScope";
import CheckoutPage from "./pages/CheckoutPage";
import HomePage from "./pages/HomePage";
import OrderPage from "./pages/OrderPage";

const AdminLayout = lazy(() => import("./pages/admin/AdminLayout"));
const AdminLogin = lazy(() => import("./pages/admin/AdminLogin"));
const AdminCategories = lazy(() => import("./pages/admin/AdminCategories"));
const AdminDiscounts = lazy(() => import("./pages/admin/AdminDiscounts"));
const AdminExtras = lazy(() => import("./pages/admin/AdminExtras"));
const AdminOrders = lazy(() => import("./pages/admin/AdminOrders"));
const AdminAvailability = lazy(() => import("./pages/admin/AdminAvailability"));
const AdminDashboard = lazy(() => import("./pages/admin/AdminDashboard"));
const AdminProducts = lazy(() => import("./pages/admin/AdminProducts"));
const AdminSettings = lazy(() => import("./pages/admin/AdminSettings"));
const AdminStorePicker = lazy(() => import("./pages/admin/AdminStorePicker"));
const PlatformLayout = lazy(() => import("./pages/platform/PlatformLayout"));
const PlatformHome = lazy(() => import("./pages/platform/PlatformHome"));
const PlatformStorePage = lazy(() => import("./pages/platform/PlatformStorePage"));
const InviteAcceptPage = lazy(() => import("./pages/invite/InviteAcceptPage"));

function RouteFallback() {
  return <p className="loading-pulse muted px-4 py-8">Carregando...</p>;
}

export default function App() {
  return (
    <Suspense fallback={<RouteFallback />}>
      <Routes>
        <Route element={<PageTransition />}>
          <Route element={<CustomerScope />}>
            <Route path="/" element={<HomePage />} />
            <Route path="/carrinho" element={<Navigate to="/checkout" replace />} />
            <Route path="/checkout" element={<CheckoutPage />} />
            <Route path="/pedido/:orderDate/:code" element={<OrderPage />} />
          </Route>
          <Route path="/loja/:slug" element={<CustomerScope />}>
            <Route index element={<HomePage />} />
            <Route path="checkout" element={<CheckoutPage />} />
            <Route path="pedido/:orderDate/:code" element={<OrderPage />} />
          </Route>
        </Route>
        <Route path="/convite/aceitar" element={<InviteAcceptPage />} />
        <Route path="/admin/login" element={<AdminLogin />} />
        <Route path="/admin/lojas" element={<AdminStorePicker />} />
        <Route path="/admin/plataforma/*" element={<PlatformLayout />}>
          <Route index element={<PlatformHome />} />
          <Route path="lojas/:id" element={<PlatformStorePage />} />
        </Route>
        <Route path="/admin" element={<AdminScope />}>
          <Route element={<AdminLayout />}>
            <Route index element={<AdminOrders />} />
            <Route path="dashboard" element={<AdminDashboard />} />
            <Route path="categorias" element={<AdminCategories />} />
            <Route path="produtos" element={<AdminProducts />} />
            <Route path="disponibilidade" element={<AdminAvailability />} />
            <Route path="adicionais" element={<AdminExtras />} />
            <Route path="descontos" element={<AdminDiscounts />} />
            <Route path="configuracoes" element={<AdminSettings />} />
          </Route>
        </Route>
        <Route path="/admin/loja/:slug" element={<AdminScope />}>
          <Route element={<AdminLayout />}>
            <Route index element={<AdminOrders />} />
            <Route path="dashboard" element={<AdminDashboard />} />
            <Route path="categorias" element={<AdminCategories />} />
            <Route path="produtos" element={<AdminProducts />} />
            <Route path="disponibilidade" element={<AdminAvailability />} />
            <Route path="adicionais" element={<AdminExtras />} />
            <Route path="descontos" element={<AdminDiscounts />} />
            <Route path="configuracoes" element={<AdminSettings />} />
          </Route>
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Suspense>
  );
}
