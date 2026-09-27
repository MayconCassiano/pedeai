import { Link } from "react-router-dom";

export default function StepBack({ to }: { to: string }) {
  return (
    <Link to={to} className="step-back">
      ← Voltar
    </Link>
  );
}
