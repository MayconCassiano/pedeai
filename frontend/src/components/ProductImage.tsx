import { useState } from "react";

export default function ProductImage({
  src,
  alt,
  className,
  loading,
}: {
  src: string;
  alt: string;
  className?: string;
  loading?: "lazy" | "eager";
}) {
  const [failed, setFailed] = useState(false);
  if (failed) {
    return (
      <div
        className={className ? `${className} product-post-placeholder` : "product-post-placeholder"}
        role="img"
        aria-label="Não foi possível carregar a imagem"
      >
        <span className="text-[10px] uppercase tracking-[0.18em]">Foto indisponível</span>
      </div>
    );
  }
  return <img src={src} alt={alt} className={className} loading={loading} onError={() => setFailed(true)} />;
}
