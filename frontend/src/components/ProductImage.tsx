import { useEffect, useState } from "react";
import { productImageFallbackSrc } from "../productImage";

export default function ProductImage({
  src,
  alt,
  className,
  loading,
  fetchPriority,
}: {
  src: string;
  alt: string;
  className?: string;
  loading?: "lazy" | "eager";
  fetchPriority?: "high" | "low" | "auto";
}) {
  const [currentSrc, setCurrentSrc] = useState(src);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    setCurrentSrc(src);
    setFailed(false);
  }, [src]);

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

  return (
    <img
      src={currentSrc}
      alt={alt}
      className={className}
      loading={loading}
      decoding="async"
      fetchPriority={fetchPriority}
      onError={() => {
        const fallback = productImageFallbackSrc(currentSrc);
        if (fallback) {
          setCurrentSrc(fallback);
          return;
        }
        setFailed(true);
      }}
    />
  );
}
