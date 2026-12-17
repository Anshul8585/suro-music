import React, { useEffect, useRef, useState } from 'react';
import { SURO_S_SEGMENTS, SURO_STROKE_WIDTH, type SuroPoint } from './SuroLogo';

export type SuroIntroMode = 'cinematic' | 'quick' | 'alive';

export interface SuroIntroSplashProps {
  /** Playback mode. Defaults to cinematic cold-boot. */
  mode?: SuroIntroMode;
  /** Called after the exit transition finishes. */
  onComplete?: () => void;
  /** Optional className override for the container. */
  className?: string;
}

interface SampledPoint {
  x: number;
  y: number;
  dist: number;
  tx: number;
  ty: number;
  nx: number;
  ny: number;
}

interface DepthDust {
  x: number;
  y: number;
  z: number;
  size: number;
  alpha: number;
  phase: number;
}

interface VortexMote {
  angle: number;
  r: number;
  baseR: number;
  angSpeed: number;
  size: number;
  alpha: number;
  phase: number;
}

interface Spark {
  x: number;
  y: number;
  vx: number;
  vy: number;
  life: number;
  decay: number;
  size: number;
}

interface BurstDust {
  x: number;
  y: number;
  vx: number;
  vy: number;
  life: number;
  decay: number;
  size: number;
  bright: boolean;
}

const S_BUF = 600;

const clamp = (v: number, min = 0, max = 1) => Math.max(min, Math.min(max, v));
const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
const invLerp = (a: number, b: number, v: number) => clamp((v - a) / (b - a));
const easeOutCubic = (t: number) => 1 - Math.pow(1 - t, 3);
const easeOutQuart = (t: number) => 1 - Math.pow(1 - t, 4);
const easeOutQuint = (t: number) => 1 - Math.pow(1 - t, 5);
const easeInCubic = (t: number) => t * t * t;
const easeInOutQuint = (t: number) =>
  t < 0.5 ? 16 * t * t * t * t * t : 1 - Math.pow(-2 * t + 2, 5) / 2;
const easeInOutQuart = (t: number) =>
  t < 0.5 ? 8 * t * t * t * t : 1 - Math.pow(-2 * t + 2, 4) / 2;
const springPunch = (t: number) => {
  if (t <= 0) return 0;
  if (t >= 1) return 1;
  return 1 - Math.exp(-8.5 * t) * Math.cos(13.5 * t);
};

function cubicPoint(p0: SuroPoint, p1: SuroPoint, p2: SuroPoint, p3: SuroPoint, t: number): SuroPoint {
  const m = 1 - t;
  return {
    x: m * m * m * p0.x + 3 * m * m * t * p1.x + 3 * m * t * t * p2.x + t * t * t * p3.x,
    y: m * m * m * p0.y + 3 * m * m * t * p1.y + 3 * m * t * t * p2.y + t * t * t * p3.y,
  };
}

// Precompute dense arc-length lookup table once at module load (540 samples)
const S_POINTS: SampledPoint[] = [];
let TOTAL_LEN = 0;

(() => {
  const stepsPerSeg = 90;
  let prev: SuroPoint | null = null;
  SURO_S_SEGMENTS.forEach((seg, sIdx) => {
    for (let i = sIdx === 0 ? 0 : 1; i <= stepsPerSeg; i++) {
      const pt = cubicPoint(seg[0], seg[1], seg[2], seg[3], i / stepsPerSeg);
      if (prev) TOTAL_LEN += Math.hypot(pt.x - prev.x, pt.y - prev.y);
      S_POINTS.push({ x: pt.x, y: pt.y, dist: TOTAL_LEN, tx: 0, ty: 0, nx: 0, ny: 0 });
      prev = pt;
    }
  });
  for (let i = 0; i < S_POINTS.length; i++) {
    const a = S_POINTS[Math.max(0, i - 2)];
    const b = S_POINTS[Math.min(S_POINTS.length - 1, i + 2)];
    const dx = b.x - a.x;
    const dy = b.y - a.y;
    const len = Math.hypot(dx, dy) || 1;
    S_POINTS[i].tx = dx / len;
    S_POINTS[i].ty = dy / len;
    S_POINTS[i].nx = -dy / len;
    S_POINTS[i].ny = dx / len;
  }
})();

function samplePointAt(progress: number): SampledPoint {
  const target = TOTAL_LEN * clamp(progress);
  if (target <= 0) return S_POINTS[0];
  if (target >= TOTAL_LEN) return S_POINTS[S_POINTS.length - 1];
  let lo = 0;
  let hi = S_POINTS.length - 1;
  while (lo + 1 < hi) {
    const mid = (lo + hi) >> 1;
    if (S_POINTS[mid].dist < target) lo = mid;
    else hi = mid;
  }
  const pA = S_POINTS[lo];
  const pB = S_POINTS[hi];
  const r = (target - pA.dist) / Math.max(0.0001, pB.dist - pA.dist);
  return {
    x: lerp(pA.x, pB.x, r),
    y: lerp(pA.y, pB.y, r),
    dist: target,
    tx: lerp(pA.tx, pB.tx, r),
    ty: lerp(pA.ty, pB.ty, r),
    nx: lerp(pA.nx, pB.nx, r),
    ny: lerp(pA.ny, pB.ny, r),
  };
}

function drawSuperellipse(
  c: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  size: number,
  n = 4.6,
) {
  const r = size / 2;
  const exp = 2 / n;
  const steps = 144;
  c.beginPath();
  for (let i = 0; i <= steps; i++) {
    const theta = (i / steps) * Math.PI * 2;
    const cosT = Math.cos(theta);
    const sinT = Math.sin(theta);
    const x = cx + r * Math.sign(cosT) * Math.pow(Math.abs(cosT), exp);
    const y = cy + r * Math.sign(sinT) * Math.pow(Math.abs(sinT), exp);
    if (i === 0) c.moveTo(x, y);
    else c.lineTo(x, y);
  }
  c.closePath();
}

function tracePartialS(
  c: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  scale: number,
  startP: number,
  endP: number,
  normalOffset = 0,
): { x: number; y: number; tx: number; ty: number } | null {
  const dStart = TOTAL_LEN * clamp(startP);
  const dEnd = TOTAL_LEN * clamp(endP);
  if (dEnd - dStart <= 0.35) return null;

  const p0 = samplePointAt(startP);
  c.beginPath();
  c.moveTo(
    cx + (p0.x + p0.nx * normalOffset) * scale,
    cy + (p0.y + p0.ny * normalOffset) * scale,
  );
  for (let i = 1; i < S_POINTS.length; i++) {
    const pt = S_POINTS[i];
    if (pt.dist <= dStart) continue;
    if (pt.dist < dEnd) {
      c.lineTo(
        cx + (pt.x + pt.nx * normalOffset) * scale,
        cy + (pt.y + pt.ny * normalOffset) * scale,
      );
    } else {
      break;
    }
  }
  const pEnd = samplePointAt(endP);
  c.lineTo(
    cx + (pEnd.x + pEnd.nx * normalOffset) * scale,
    cy + (pEnd.y + pEnd.ny * normalOffset) * scale,
  );
  return {
    x: cx + pEnd.x * scale,
    y: cy + pEnd.y * scale,
    tx: pEnd.tx,
    ty: pEnd.ty,
  };
}

/**
 * Production cold-boot cinematic splash for Suro (adapted from Better.html).
 * - Zero AudioContext instantiation (safe on iOS/Android WebView).
 * - Zero visibilitychange trapping (never blocks background playback resume).
 * - GPU-only exit transition (opacity + transform).
 * - Full teardown of requestAnimationFrame, timers, listeners, and offscreen canvases.
 */
export const SuroIntroSplash: React.FC<SuroIntroSplashProps> = ({
  mode = 'cinematic',
  onComplete,
  className,
}) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const [isExiting, setIsExiting] = useState(false);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d', { alpha: false });
    if (!ctx) return;

    setIsExiting(false);

    // Offscreen 600x600 sculpted logo buffer
    const sCanvas = document.createElement('canvas');
    sCanvas.width = S_BUF;
    sCanvas.height = S_BUF;
    const sCtx = sCanvas.getContext('2d');

    // Offscreen chromatic dispersion buffer
    const cCanvas = document.createElement('canvas');
    cCanvas.width = S_BUF;
    cCanvas.height = S_BUF;
    const cCtx = cCanvas.getContext('2d');

    // Pre-baked OLED anti-banding micro-grain tile (created once)
    const grainCanvas = document.createElement('canvas');
    grainCanvas.width = 192;
    grainCanvas.height = 192;
    let grainPattern: CanvasPattern | null = null;
    const gCtx = grainCanvas.getContext('2d');
    if (gCtx) {
      const img = gCtx.createImageData(192, 192);
      const data = img.data;
      for (let i = 0; i < data.length; i += 4) {
        const v = (Math.random() * 255) | 0;
        data[i] = v;
        data[i + 1] = v;
        data[i + 2] = v;
        data[i + 3] = 7;
      }
      gCtx.putImageData(img, 0, 0);
      grainPattern = ctx.createPattern(grainCanvas, 'repeat');
    }

    let W = window.innerWidth || 390;
    let H = window.innerHeight || 844;
    let dpr = Math.min(window.devicePixelRatio || 1, 3);

    const resizeCanvas = () => {
      W = window.innerWidth || 390;
      H = window.innerHeight || 844;
      dpr = Math.min(window.devicePixelRatio || 1, 3);
      canvas.width = Math.floor(W * dpr);
      canvas.height = Math.floor(H * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };
    resizeCanvas();
    window.addEventListener('resize', resizeCanvas);

    // Particle state
    const depthDust: DepthDust[] = Array.from({ length: 42 }, () => ({
      x: (Math.random() - 0.5) * 2.2,
      y: (Math.random() - 0.5) * 2.2,
      z: 0.35 + Math.random() * 1.4,
      size: 0.7 + Math.random() * 1.6,
      alpha: 0.14 + Math.random() * 0.36,
      phase: Math.random() * Math.PI * 2,
    }));

    const vortexMotes: VortexMote[] = Array.from({ length: 48 }, (_, i) => {
      const r = 115 + Math.random() * 240;
      return {
        angle: Math.random() * Math.PI * 2,
        r,
        baseR: r,
        angSpeed: (0.45 + Math.random() * 0.95) * (i % 2 === 0 ? 1 : -1),
        size: 0.9 + Math.random() * 2.1,
        alpha: 0.25 + Math.random() * 0.58,
        phase: Math.random() * Math.PI * 2,
      };
    });

    const sparks: Spark[] = [];
    const burstDust: BurstDust[] = [];
    let burstFired = false;

    const spawnPlasmaSparks = (x: number, y: number, tx: number, ty: number, count = 2) => {
      for (let i = 0; i < count; i++) {
        const cone = (Math.random() - 0.5) * 1.25;
        const speed = 38 + Math.random() * 105;
        const vx = (-tx * Math.cos(cone) + ty * Math.sin(cone)) * speed;
        const vy = (-tx * Math.sin(cone) - ty * Math.cos(cone)) * speed;
        sparks.push({ x, y, vx, vy, life: 1, decay: 1.9 + Math.random() * 1.6, size: 1.0 + Math.random() * 1.8 });
      }
    };

    const triggerClimaxBurst = (cx: number, cy: number, sqSize: number) => {
      if (burstFired) return;
      burstFired = true;
      for (let i = 0; i < 58; i++) {
        const angle = (i / 58) * Math.PI * 2 + (Math.random() - 0.5) * 0.18;
        const speed = 135 + Math.random() * 320;
        const startR = sqSize * (0.28 + Math.random() * 0.24);
        burstDust.push({
          x: cx + Math.cos(angle) * startR,
          y: cy + Math.sin(angle) * startR,
          vx: Math.cos(angle) * speed,
          vy: Math.sin(angle) * speed,
          life: 1,
          decay: 0.65 + Math.random() * 0.65,
          size: 0.9 + Math.random() * 2.6,
          bright: Math.random() > 0.65,
        });
      }
    };

    const renderSculptedLogoBuffer = (drawProg: number, sheenT: number, impactGlow: number) => {
      if (!sCtx || drawProg <= 0.003) return null;
      sCtx.clearRect(0, 0, S_BUF, S_BUF);

      const mid = S_BUF / 2;
      const scale = (S_BUF * 0.475) / 100;
      const strokeW = SURO_STROKE_WIDTH * scale;

      sCtx.save();
      sCtx.globalCompositeOperation = 'source-over';
      sCtx.lineCap = 'butt';
      sCtx.lineJoin = 'round';
      sCtx.strokeStyle = '#ffffff';
      sCtx.fillStyle = '#ffffff';
      sCtx.lineWidth = strokeW;

      const tip = tracePartialS(sCtx, mid, mid, scale, 0, drawProg);
      sCtx.stroke();

      const p0 = S_POINTS[0];
      sCtx.beginPath();
      sCtx.arc(mid + p0.x * scale, mid + p0.y * scale, strokeW * 0.5, 0, Math.PI * 2);
      sCtx.fill();

      if (tip) {
        const capBlend = 1 - easeOutQuart(invLerp(0.91, 1.0, drawProg));
        if (capBlend > 0.01) {
          sCtx.beginPath();
          sCtx.arc(tip.x, tip.y, strokeW * 0.5 * capBlend, 0, Math.PI * 2);
          sCtx.fill();
        }
      }
      sCtx.restore();

      sCtx.save();
      sCtx.globalCompositeOperation = 'source-in';
      const bodyGrad = sCtx.createLinearGradient(mid + 145, mid - 210, mid - 145, mid + 220);
      bodyGrad.addColorStop(0.0, '#3BFF88');
      bodyGrad.addColorStop(0.28, '#26E86E');
      bodyGrad.addColorStop(0.66, '#1CD15D');
      bodyGrad.addColorStop(1.0, '#13B34C');
      sCtx.fillStyle = bodyGrad;
      sCtx.fillRect(0, 0, S_BUF, S_BUF);

      sCtx.globalCompositeOperation = 'source-atop';
      sCtx.lineCap = 'round';
      sCtx.lineJoin = 'round';
      tracePartialS(sCtx, mid, mid, scale, 0.01, drawProg, -6.5);
      sCtx.strokeStyle = 'rgba(205, 255, 224, 0.23)';
      sCtx.lineWidth = strokeW * 0.24;
      sCtx.stroke();

      tracePartialS(sCtx, mid, mid, scale, 0.01, drawProg, 7.2);
      sCtx.strokeStyle = 'rgba(4, 58, 22, 0.24)';
      sCtx.lineWidth = strokeW * 0.22;
      sCtx.stroke();

      if (impactGlow > 0.01) {
        sCtx.fillStyle = `rgba(215, 255, 232, ${impactGlow * 0.42})`;
        sCtx.fillRect(0, 0, S_BUF, S_BUF);
      }

      if (sheenT > 0 && sheenT < 1) {
        const sx = lerp(-150, S_BUF + 150, sheenT);
        const sweep = sCtx.createLinearGradient(sx - 92, 0, sx + 92, S_BUF);
        sweep.addColorStop(0.0, 'rgba(255, 255, 255, 0)');
        sweep.addColorStop(0.42, 'rgba(198, 255, 222, 0.36)');
        sweep.addColorStop(0.5, 'rgba(255, 255, 255, 0.62)');
        sweep.addColorStop(0.58, 'rgba(198, 255, 222, 0.36)');
        sweep.addColorStop(1.0, 'rgba(255, 255, 255, 0)');
        sCtx.fillStyle = sweep;
        sCtx.fillRect(0, 0, S_BUF, S_BUF);
      }
      sCtx.restore();

      return tip;
    };

    const buildChromaticTint = (color: string) => {
      if (!cCtx) return;
      cCtx.clearRect(0, 0, S_BUF, S_BUF);
      cCtx.globalCompositeOperation = 'source-over';
      cCtx.drawImage(sCanvas, 0, 0);
      cCtx.globalCompositeOperation = 'source-in';
      cCtx.fillStyle = color;
      cCtx.fillRect(0, 0, S_BUF, S_BUF);
      cCtx.globalCompositeOperation = 'source-over';
    };

    const drawAcousticSilkWaves = (
      cx: number,
      cy: number,
      sqSize: number,
      p: number,
      timeSec: number,
    ) => {
      const waveIn = easeOutCubic(invLerp(0.03, 0.18, p));
      const collapse = easeInOutQuint(invLerp(0.22, 0.44, p));
      const alpha = waveIn * (1 - collapse);
      if (alpha <= 0.005) return;

      const span = Math.min(W * 0.46, sqSize * 1.95) * (1 - collapse * 0.72);
      const startPt = S_POINTS[0];
      const sScale = (sqSize * 0.475) / 100;
      const targetX = lerp(cx, cx + startPt.x * sScale, collapse);
      const targetY = lerp(cy, cy + startPt.y * sScale, collapse);

      ctx.save();
      ctx.globalCompositeOperation = 'lighter';
      const configs = [
        { amp: 26, freq: 2.6, speed: 6.2, width: 1.6, color: `rgba(62, 255, 138, ${alpha * 0.52})` },
        { amp: 18, freq: 4.1, speed: -4.8, width: 1.1, color: `rgba(34, 224, 108, ${alpha * 0.36})` },
        { amp: 12, freq: 5.8, speed: 8.5, width: 0.9, color: `rgba(170, 255, 206, ${alpha * 0.28})` },
      ];
      for (const cfg of configs) {
        ctx.beginPath();
        const steps = 64;
        for (let i = 0; i <= steps; i++) {
          const xNorm = (i / steps - 0.5) * 2;
          const envelope = Math.pow(Math.cos(xNorm * Math.PI * 0.5), 1.8);
          const x = targetX + xNorm * span;
          const y =
            targetY +
            Math.sin(xNorm * Math.PI * cfg.freq + timeSec * cfg.speed) *
              cfg.amp *
              envelope *
              (1 - collapse * 0.85);
          if (i === 0) ctx.moveTo(x, y);
          else ctx.lineTo(x, y);
        }
        ctx.strokeStyle = cfg.color;
        ctx.lineWidth = cfg.width;
        ctx.stroke();
      }
      ctx.restore();
    };

    const renderFrame = (p: number, dt: number, timeSec: number, idleBreath = 0) => {
      ctx.fillStyle = '#020303';
      ctx.fillRect(0, 0, W, H);

      const baseCx = W / 2;
      const baseCy = H / 2 - 16;
      const sqSize = clamp(Math.min(W, H) * 0.44, 158, 232);

      const inhale = Math.sin(invLerp(0.56, 0.66, p) * Math.PI);
      const impactP = invLerp(0.66, 0.9, p);
      const impactDecay = p >= 0.66 ? Math.exp(-invLerp(0.66, 0.92, p) * 6.5) : 0;
      const chromaticDecay = p >= 0.66 ? Math.exp(-invLerp(0.66, 0.82, p) * 7.5) : 0;

      if (p >= 0.66 && !burstFired) triggerClimaxBurst(baseCx, baseCy, sqSize);

      let shakeX = 0;
      let shakeY = 0;
      if (chromaticDecay > 0.02) {
        const mag = 3.2 * chromaticDecay;
        shakeX = Math.sin(timeSec * 92) * mag;
        shakeY = Math.cos(timeSec * 108) * mag * 0.85;
      }
      const cx = baseCx + shakeX;
      const cy = baseCy + shakeY;

      const springScale = p >= 0.66 ? lerp(0.935, 1.0, springPunch(impactP)) : lerp(0.95, 0.935, inhale);
      const breathScale = 1 + Math.sin(idleBreath * 1.9) * 0.012;
      const masterScale = springScale * breathScale;

      // Volumetric emerald nebula
      const atmoIn = easeOutCubic(invLerp(0.05, 0.56, p));
      const atmoPulse = impactDecay * 0.24 + Math.sin(idleBreath * 1.9) * 0.025;
      const atmoR = sqSize * (1.35 + impactDecay * 0.45);
      const atmoGrad = ctx.createRadialGradient(cx, cy, sqSize * 0.04, cx, cy, atmoR);
      atmoGrad.addColorStop(0.0, `rgba(32, 232, 108, ${clamp(atmoIn * 0.16 + atmoPulse, 0, 0.45)})`);
      atmoGrad.addColorStop(0.45, `rgba(14, 112, 50, ${clamp(atmoIn * 0.08 + impactDecay * 0.12, 0, 0.25)})`);
      atmoGrad.addColorStop(1.0, 'rgba(2, 3, 3, 0)');
      ctx.fillStyle = atmoGrad;
      ctx.fillRect(0, 0, W, H);

      // Dual anamorphic ignition flare
      const flareIn = easeOutCubic(invLerp(0.0, 0.1, p));
      const flareOut = 1 - easeInOutQuart(invLerp(0.1, 0.28, p));
      const flareA = flareIn * flareOut;
      if (flareA > 0.004) {
        ctx.save();
        ctx.globalCompositeOperation = 'lighter';
        const beamW = sqSize * (0.55 + flareIn * 2.4);
        const hGrad = ctx.createLinearGradient(cx - beamW, cy, cx + beamW, cy);
        hGrad.addColorStop(0, 'rgba(30, 215, 96, 0)');
        hGrad.addColorStop(0.45, `rgba(88, 255, 152, ${flareA * 0.45})`);
        hGrad.addColorStop(0.5, `rgba(225, 255, 236, ${flareA * 0.92})`);
        hGrad.addColorStop(0.55, `rgba(88, 255, 152, ${flareA * 0.45})`);
        hGrad.addColorStop(1, 'rgba(30, 215, 96, 0)');
        ctx.fillStyle = hGrad;
        ctx.fillRect(cx - beamW, cy - 1.3, beamW * 2, 2.6);
        ctx.restore();
      }

      drawAcousticSilkWaves(cx, cy, sqSize, p, timeSec);

      // Particles
      ctx.save();
      ctx.globalCompositeOperation = 'lighter';
      const dustAlpha = easeOutCubic(invLerp(0.0, 0.25, p));
      for (const d of depthDust) {
        d.z -= dt * 0.14;
        if (d.z < 0.22) d.z = 1.75;
        const proj = 0.85 / d.z;
        const px = cx + d.x * Math.min(W, H) * 0.52 * proj;
        const py = cy + d.y * Math.min(W, H) * 0.52 * proj;
        const twinkle = 0.55 + 0.45 * Math.sin(timeSec * 2.6 + d.phase);
        const a = d.alpha * dustAlpha * twinkle * clamp((1.75 - d.z) * 1.1);
        ctx.fillStyle = `rgba(92, 245, 152, ${a})`;
        ctx.beginPath();
        ctx.arc(px, py, d.size * proj * 0.85, 0, Math.PI * 2);
        ctx.fill();
      }

      const vortexAlpha = easeOutCubic(invLerp(0.06, 0.28, p)) * (1 - easeOutCubic(invLerp(0.65, 0.78, p)));
      if (vortexAlpha > 0.005) {
        const pull = easeInCubic(invLerp(0.14, 0.66, p));
        for (const m of vortexMotes) {
          m.angle += m.angSpeed * dt * (1 + pull * 2.8);
          const curR = lerp(m.baseR, sqSize * 0.14, pull);
          const mx = cx + Math.cos(m.angle) * curR;
          const my = cy + Math.sin(m.angle) * curR;
          const a = m.alpha * vortexAlpha * (0.6 + 0.4 * Math.sin(timeSec * 5 + m.phase));
          ctx.fillStyle = `rgba(74, 255, 146, ${a})`;
          ctx.beginPath();
          ctx.arc(mx, my, m.size * (1 - pull * 0.35), 0, Math.PI * 2);
          ctx.fill();
        }
      }

      for (let i = sparks.length - 1; i >= 0; i--) {
        const s = sparks[i];
        const prevX = s.x;
        const prevY = s.y;
        s.x += s.vx * dt;
        s.y += s.vy * dt;
        s.vx *= Math.pow(0.12, dt);
        s.vy *= Math.pow(0.12, dt);
        s.life -= s.decay * dt;
        if (s.life <= 0) {
          sparks.splice(i, 1);
          continue;
        }
        const a = clamp(s.life);
        ctx.strokeStyle = `rgba(186, 255, 214, ${a * 0.9})`;
        ctx.lineWidth = s.size * a;
        ctx.lineCap = 'round';
        ctx.beginPath();
        ctx.moveTo(prevX, prevY);
        ctx.lineTo(s.x, s.y);
        ctx.stroke();
      }

      for (let i = burstDust.length - 1; i >= 0; i--) {
        const b = burstDust[i];
        b.x += b.vx * dt;
        b.y += b.vy * dt;
        b.vx *= Math.pow(0.06, dt);
        b.vy *= Math.pow(0.06, dt);
        b.life -= b.decay * dt;
        if (b.life <= 0) {
          burstDust.splice(i, 1);
          continue;
        }
        const a = clamp(b.life);
        ctx.fillStyle = b.bright ? `rgba(215, 255, 232, ${a * 0.92})` : `rgba(48, 245, 128, ${a * 0.72})`;
        ctx.beginPath();
        ctx.arc(b.x, b.y, b.size * (0.45 + 0.55 * a), 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.restore();

      // Climax shockwaves
      if (p >= 0.66) {
        const sw1 = easeOutQuint(invLerp(0.66, 0.96, p));
        if (sw1 > 0 && sw1 < 1) {
          ctx.save();
          ctx.globalCompositeOperation = 'lighter';
          drawSuperellipse(ctx, cx, cy, sqSize * (1.0 + sw1 * 0.95), 4.6);
          ctx.strokeStyle = `rgba(82, 255, 148, ${(1 - sw1) * 0.52})`;
          ctx.lineWidth = lerp(2.6, 0.6, sw1);
          ctx.stroke();
          ctx.restore();
        }
        const sw2 = easeOutQuart(invLerp(0.66, 0.99, p));
        if (sw2 > 0 && sw2 < 1) {
          ctx.save();
          ctx.globalCompositeOperation = 'lighter';
          const baseR = sqSize * (0.54 + sw2 * 1.15);
          ctx.beginPath();
          const segs = 96;
          for (let i = 0; i <= segs; i++) {
            const th = (i / segs) * Math.PI * 2;
            const mod = Math.sin(th * 8 + timeSec * 12) * 3.5 * (1 - sw2);
            const r = baseR + mod;
            const x = cx + Math.cos(th) * r;
            const y = cy + Math.sin(th) * r;
            if (i === 0) ctx.moveTo(x, y);
            else ctx.lineTo(x, y);
          }
          ctx.closePath();
          ctx.strokeStyle = `rgba(42, 232, 114, ${(1 - sw2) * 0.28})`;
          ctx.lineWidth = 1.25;
          ctx.stroke();
          ctx.restore();
        }
      }

      // Master icon group transform
      ctx.save();
      ctx.translate(cx, cy);
      ctx.scale(masterScale, masterScale);
      ctx.translate(-cx, -cy);

      const sqAlpha = easeOutCubic(invLerp(0.46, 0.68, p));
      const sqGrow = lerp(0.84, 1.0, easeOutQuart(invLerp(0.46, 0.7, p)));
      if (sqAlpha > 0.004) {
        const curSq = sqSize * sqGrow;
        ctx.save();
        ctx.globalAlpha = sqAlpha;
        drawSuperellipse(ctx, cx, cy, curSq, 4.6);

        const coreGlow = 0.3 + impactDecay * 0.32 + Math.sin(idleBreath * 1.9) * 0.04;
        const sqBg = ctx.createRadialGradient(cx, cy, curSq * 0.02, cx, cy, curSq * 0.62);
        sqBg.addColorStop(0.0, `rgba(34, 214, 100, ${clamp(coreGlow, 0, 0.72)})`);
        sqBg.addColorStop(0.42, `rgba(14, 78, 38, ${0.44 + impactDecay * 0.22})`);
        sqBg.addColorStop(0.8, '#070d09');
        sqBg.addColorStop(1.0, '#040605');
        ctx.fillStyle = sqBg;
        ctx.fill();

        const rimAngle = timeSec * 1.35;
        const rx = Math.cos(rimAngle) * curSq * 0.62;
        const ry = Math.sin(rimAngle) * curSq * 0.62;
        const rimGrad = ctx.createLinearGradient(cx - rx, cy - ry, cx + rx, cy + ry);
        rimGrad.addColorStop(0.0, `rgba(115, 255, 170, ${0.28 + impactDecay * 0.55})`);
        rimGrad.addColorStop(0.35, 'rgba(34, 168, 84, 0.06)');
        rimGrad.addColorStop(0.7, 'rgba(20, 90, 44, 0.04)');
        rimGrad.addColorStop(1.0, `rgba(74, 245, 138, ${0.18 + impactDecay * 0.35})`);
        ctx.strokeStyle = rimGrad;
        ctx.lineWidth = 1.2 + impactDecay * 1.0;
        ctx.stroke();
        ctx.restore();
      }

      const leadProg = easeInOutQuart(invLerp(0.16, 0.56, p));
      const drawProg = easeInOutQuint(invLerp(0.21, 0.61, p));
      const sScale = (sqSize * 0.475) / 100;

      if (leadProg > 0.008 && drawProg < 0.992) {
        const tailStart = clamp(drawProg - 0.1, 0, leadProg);
        ctx.save();
        ctx.globalCompositeOperation = 'lighter';
        ctx.lineCap = 'round';
        tracePartialS(ctx, cx, cy, sScale, tailStart, leadProg);
        ctx.strokeStyle = 'rgba(165, 255, 202, 0.82)';
        ctx.lineWidth = Math.max(2.4, sqSize * 0.017);
        ctx.shadowColor = '#34ff82';
        ctx.shadowBlur = 18;
        ctx.stroke();
        ctx.restore();
      }

      const sheenT = invLerp(0.68, 0.9, p);
      const bufTip = renderSculptedLogoBuffer(drawProg, sheenT, impactDecay);

      if (drawProg > 0.003) {
        const dx = cx - sqSize / 2;
        const dy = cy - sqSize / 2;

        if (chromaticDecay > 0.03) {
          const shift = chromaticDecay * 6.5;
          ctx.save();
          ctx.globalCompositeOperation = 'lighter';
          ctx.globalAlpha = chromaticDecay * 0.42;
          buildChromaticTint('#00ffd5');
          ctx.drawImage(cCanvas, dx - shift, dy - shift * 0.3, sqSize, sqSize);
          buildChromaticTint('#88ff2a');
          ctx.drawImage(cCanvas, dx + shift, dy + shift * 0.3, sqSize, sqSize);
          ctx.restore();
        }

        ctx.save();
        ctx.shadowColor = `rgba(34, 240, 112, ${0.46 + impactDecay * 0.5})`;
        ctx.shadowBlur = sqSize * (0.15 + impactDecay * 0.16);
        ctx.drawImage(sCanvas, dx, dy, sqSize, sqSize);
        ctx.restore();

        ctx.drawImage(sCanvas, dx, dy, sqSize, sqSize);

        if (bufTip && drawProg < 0.985) {
          const tipX = dx + (bufTip.x / S_BUF) * sqSize;
          const tipY = dy + (bufTip.y / S_BUF) * sqSize;
          const energy = Math.sin(drawProg * Math.PI);
          ctx.save();
          ctx.globalCompositeOperation = 'lighter';
          const plasma = ctx.createRadialGradient(tipX, tipY, 0, tipX, tipY, sqSize * 0.19);
          plasma.addColorStop(0.0, `rgba(242, 255, 247, ${energy * 0.98})`);
          plasma.addColorStop(0.28, `rgba(68, 255, 142, ${energy * 0.72})`);
          plasma.addColorStop(0.65, `rgba(22, 188, 86, ${energy * 0.25})`);
          plasma.addColorStop(1.0, 'rgba(22, 188, 86, 0)');
          ctx.fillStyle = plasma;
          ctx.beginPath();
          ctx.arc(tipX, tipY, sqSize * 0.19, 0, Math.PI * 2);
          ctx.fill();
          ctx.restore();
          if (Math.random() < 0.85) spawnPlasmaSparks(tipX, tipY, bufTip.tx, bufTip.ty, 2);
        }
      }
      ctx.restore();

      // Wordmark ("S U R O" — wide-to-tight tracking 18px -> 10.5px) + 5-bar equalizer
      const textP = easeOutQuart(invLerp(0.7, 0.92, p));
      if (textP > 0.008) {
        const textY = baseCy + sqSize * 0.71;
        ctx.save();
        ctx.beginPath();
        ctx.rect(baseCx - 200, textY - 20, 400, 46);
        ctx.clip();

        ctx.globalAlpha = textP;
        ctx.fillStyle = '#effbf3';
        ctx.font = '600 16px "Plus Jakarta Sans", "Outfit", -apple-system, BlinkMacSystemFont, "SF Pro Display", sans-serif';
        ctx.textAlign = 'center';
        ctx.textBaseline = 'middle';

        const word = 'SURO';
        const tracking = lerp(18.0, 10.5, textP);
        const charW = 11;
        const totalW = (word.length - 1) * tracking + word.length * charW;
        let xCur = baseCx - totalW / 2 + charW / 2;
        const slideY = (1 - textP) * 22;

        for (let i = 0; i < word.length; i++) {
          ctx.fillText(word[i], xCur, textY + slideY);
          xCur += charW + tracking;
        }
        ctx.restore();

        const eqP = easeOutCubic(invLerp(0.75, 0.95, p));
        if (eqP > 0.01) {
          const eqY = textY + 21;
          ctx.save();
          ctx.globalAlpha = eqP * 0.85;
          const barOffsets = [-12, -6, 0, 6, 12];
          const barWeights = [0.45, 0.82, 1.0, 0.82, 0.45];
          barOffsets.forEach((ox, idx) => {
            const wave = 0.55 + 0.45 * Math.sin(timeSec * 6.5 + idx * 1.15);
            const bh = (2.5 + 7.5 * barWeights[idx] * wave) * eqP;
            ctx.fillStyle = idx === 2 ? '#44ff8d' : '#24d668';
            ctx.beginPath();
            if (typeof ctx.roundRect === 'function') {
              ctx.roundRect(baseCx + ox - 1.1, eqY - bh / 2, 2.2, bh, 2);
            } else {
              ctx.rect(baseCx + ox - 1.1, eqY - bh / 2, 2.2, bh);
            }
            ctx.fill();
          });
          ctx.restore();
        }
      }

      if (grainPattern) {
        ctx.save();
        ctx.fillStyle = grainPattern;
        ctx.fillRect(0, 0, W, H);
        ctx.restore();
      }
    };

    const duration = mode === 'quick' ? 1450 : 3150;
    let animId: number | null = null;
    let exitTimer: ReturnType<typeof setTimeout> | null = null;
    let doneTimer: ReturnType<typeof setTimeout> | null = null;
    let startTime: number | null = null;
    let lastTime: number | null = null;

    const tick = (now: number) => {
      if (startTime === null) {
        startTime = now;
        lastTime = now;
      }
      const dt = Math.min((now - (lastTime ?? now)) / 1000, 0.05);
      lastTime = now;
      const elapsed = now - startTime;
      const timeSec = elapsed / 1000;
      const progress = clamp(elapsed / duration);

      if (progress < 1) {
        renderFrame(progress, dt, timeSec, 0);
        animId = requestAnimationFrame(tick);
      } else if (mode === 'alive') {
        renderFrame(1, dt, timeSec, (elapsed - duration) / 1000);
        animId = requestAnimationFrame(tick);
      } else {
        renderFrame(1, dt, timeSec, 0);
        exitTimer = setTimeout(() => {
          setIsExiting(true);
          doneTimer = setTimeout(() => {
            onComplete?.();
          }, 620);
        }, mode === 'quick' ? 180 : 380);
      }
    };

    animId = requestAnimationFrame(tick);

    return () => {
      if (animId !== null) cancelAnimationFrame(animId);
      if (exitTimer !== null) clearTimeout(exitTimer);
      if (doneTimer !== null) clearTimeout(doneTimer);
      window.removeEventListener('resize', resizeCanvas);
      // Release offscreen canvas memory immediately on unmount
      sCanvas.width = 0;
      sCanvas.height = 0;
      cCanvas.width = 0;
      cCanvas.height = 0;
      grainCanvas.width = 0;
      grainCanvas.height = 0;
    };
  }, [mode, onComplete]);

  return (
    <div
      id="suro-splash"
      className={className}
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 999,
        background: '#020303',
        opacity: isExiting ? 0 : 1,
        transform: isExiting ? 'scale(1.09)' : 'scale(1)',
        pointerEvents: isExiting ? 'none' : 'auto',
        willChange: 'opacity, transform',
        transition:
          'opacity 0.58s cubic-bezier(0.16, 1, 0.3, 1), transform 0.62s cubic-bezier(0.16, 1, 0.3, 1)',
      }}
    >
      <canvas ref={canvasRef} style={{ display: 'block', width: '100%', height: '100%' }} />
    </div>
  );
};

export default SuroIntroSplash;
