import { Outlet, useLocation } from "react-router-dom";
import { isCartMorphState } from "../cartMorph";

export default function PageTransition() {
  const location = useLocation();
  const morphing = isCartMorphState(location.state);
  return (
    <div key={location.pathname} className={morphing ? undefined : "page-enter"}>
      <Outlet />
    </div>
  );
}
