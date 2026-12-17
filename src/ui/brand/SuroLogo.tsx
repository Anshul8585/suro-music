import React from 'react';

export interface SuroPoint {
  x: number;
  y: number;
}

export type SuroBezierSegment = [SuroPoint, SuroPoint, SuroPoint, SuroPoint];

/**
 * Exact 6-segment G1-continuous Bezier spine centered in [-100, +100].
 * Shared across web brand mark, cold-boot canvas intro, and Android VectorDrawables.
 */
export const SURO_S_SEGMENTS: readonly SuroBezierSegment[] = [
  [{ x: 61, y: -59 }, { x: 51, y: -43 }, { x: 37, y: -45 }, { x: 19, y: -55 }],
  [{ x: 19, y: -55 }, { x: -7, y: -70 }, { x: -47, y: -69 }, { x: -53, y: -37 }],
  [{ x: -53, y: -37 }, { x: -57, y: -15 }, { x: -25, y: -8 }, { x: 3, y: 2 }],
  [{ x: 3, y: 2 }, { x: 31, y: 12 }, { x: 63, y: 20 }, { x: 55, y: 47 }],
  [{ x: 55, y: 47 }, { x: 48, y: 70.5 }, { x: 11, y: 73 }, { x: -15, y: 53 }],
  [{ x: -15, y: 53 }, { x: -31, y: 41 }, { x: -47, y: 41 }, { x: -61, y: 59 }],
] as const;

export const SURO_STROKE_WIDTH = 31.6;

/** SVG path string for the exact Suro spine in [-100, +100] coordinates. */
export const SURO_S_PATH_D = [
  `M ${SURO_S_SEGMENTS[0][0].x} ${SURO_S_SEGMENTS[0][0].y}`,
  ...SURO_S_SEGMENTS.map(
    ([, c1, c2, end]) => `C ${c1.x} ${c1.y}, ${c2.x} ${c2.y}, ${end.x} ${end.y}`,
  ),
].join(' ');

/** Generates SVG path data for a mathematical superellipse squircle (n = 4.6). */
export function buildSuperellipsePath(cx: number, cy: number, size: number, n = 4.6): string {
  const r = size / 2;
  const exp = 2 / n;
  const steps = 120;
  const pts: string[] = [];
  for (let i = 0; i <= steps; i++) {
    const theta = (i / steps) * Math.PI * 2;
    const cosT = Math.cos(theta);
    const sinT = Math.sin(theta);
    const x = cx + r * Math.sign(cosT) * Math.pow(Math.abs(cosT), exp);
    const y = cy + r * Math.sign(sinT) * Math.pow(Math.abs(sinT), exp);
    pts.push(`${i === 0 ? 'M' : 'L'} ${x.toFixed(2)} ${y.toFixed(2)}`);
  }
  return `${pts.join(' ')} Z`;
}

const SQUIRCLE_PATH_D = buildSuperellipsePath(0, 0, 200, 4.6);

export interface SuroLogoProps {
  /** Logo presentation variant. */
  variant?: 'squircle' | 'mark' | 'monochrome';
  /** Rendered width and height in pixels. */
  size?: number;
  /** Optional className for wrapper styling. */
  className?: string;
  /** Accessible label. */
  title?: string;
}

export const SuroLogo: React.FC<SuroLogoProps> = ({
  variant = 'squircle',
  size = 64,
  className,
  title = 'Suro',
}) => {
  const reactId = React.useId().replace(/:/g, '');
  const gradId = `suro-emerald-${reactId}`;
  const coreId = `suro-core-${reactId}`;
  const rimId = `suro-rim-${reactId}`;

  const markScale = variant === 'squircle' ? 0.95 : 1.12;
  const strokeColor = variant === 'monochrome' ? 'currentColor' : `url(#${gradId})`;

  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="-110 -110 220 220"
      width={size}
      height={size}
      className={className}
      role="img"
      aria-label={title}
    >
      <title>{title}</title>
      <defs>
        <linearGradient id={gradId} x1="65%" y1="0%" x2="35%" y2="100%">
          <stop offset="0%" stopColor="#3BFF88" />
          <stop offset="28%" stopColor="#26E86E" />
          <stop offset="66%" stopColor="#1CD15D" />
          <stop offset="100%" stopColor="#13B34C" />
        </linearGradient>

        {variant === 'squircle' && (
          <>
            <radialGradient id={coreId} cx="50%" cy="50%" r="62%">
              <stop offset="0%" stopColor="rgba(34, 214, 100, 0.30)" />
              <stop offset="42%" stopColor="rgba(14, 78, 38, 0.44)" />
              <stop offset="80%" stopColor="#070D09" />
              <stop offset="100%" stopColor="#040605" />
            </radialGradient>
            <linearGradient id={rimId} x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stopColor="rgba(115, 255, 170, 0.34)" />
              <stop offset="35%" stopColor="rgba(34, 168, 84, 0.08)" />
              <stop offset="70%" stopColor="rgba(20, 90, 44, 0.05)" />
              <stop offset="100%" stopColor="rgba(74, 245, 138, 0.22)" />
            </linearGradient>
          </>
        )}
      </defs>

      {variant === 'squircle' && (
        <g>
          <path d={SQUIRCLE_PATH_D} fill={`url(#${coreId})`} />
          <path d={SQUIRCLE_PATH_D} fill="none" stroke={`url(#${rimId})`} strokeWidth="2.2" />
        </g>
      )}

      <g transform={`scale(${markScale})`}>
        {variant !== 'monochrome' && (
          <path
            d={SURO_S_PATH_D}
            fill="none"
            stroke="rgba(4, 58, 22, 0.32)"
            strokeWidth={SURO_STROKE_WIDTH + 3.2}
            strokeLinecap="round"
            strokeLinejoin="round"
            transform="translate(1.5, 2.2)"
          />
        )}

        <path
          d={SURO_S_PATH_D}
          fill="none"
          stroke={strokeColor}
          strokeWidth={SURO_STROKE_WIDTH}
          strokeLinecap="round"
          strokeLinejoin="round"
        />

        {variant !== 'monochrome' && (
          <path
            d={SURO_S_PATH_D}
            fill="none"
            stroke="rgba(205, 255, 224, 0.22)"
            strokeWidth={SURO_STROKE_WIDTH * 0.22}
            strokeLinecap="round"
            strokeLinejoin="round"
            transform="translate(-2.4, -2.4)"
          />
        )}
      </g>
    </svg>
  );
};

export default SuroLogo;
