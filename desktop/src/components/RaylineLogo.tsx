import React from "react";

export const RaylineLogo: React.FC<{ size?: number; radius?: number }> = ({
  size = 34,
  radius = 9,
}) => (
  <svg
    viewBox="18 18 72 72"
    width={size}
    height={size}
    style={{ borderRadius: radius, display: "block", flexShrink: 0 }}
    aria-label="折光归序 Rayline"
  >
    <rect x="18" y="18" width="72" height="72" fill="#121724" />
    <path d="M27.5 72 L43.5 36 L52.5 36 L36.5 72 Z" fill="#FFFFFF" />
    <path
      d="M56.5 36 L78 36 Q80 36 80 38 L80 43.6 Q80 45.6 78 45.6 L52.23 45.6 Z"
      fill="#0EA5E9"
    />
    <path
      d="M50.63 49.2 L78 49.2 Q80 49.2 80 51.2 L80 56.8 Q80 58.8 78 58.8 L46.37 58.8 Z"
      fill="#6366F1"
    />
    <path
      d="M44.77 62.4 L78 62.4 Q80 62.4 80 64.4 L80 70 Q80 72 78 72 L40.5 72 Z"
      fill="#F43F5E"
    />
    <path d="M68.02 38.15 L72.97 40.8 L68.02 43.45 Z" fill="#FFFFFF" />
    <rect x="61.85" y="51.60" width="4.8" height="4.8" rx="0.95" fill="#FFFFFF" />
    <circle cx="58.38" cy="67.20" r="2.65" fill="#FFFFFF" />
  </svg>
);
