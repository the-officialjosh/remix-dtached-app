import {
  forwardRef,
  Suspense,
  useCallback,
  useEffect,
  useImperativeHandle,
  useMemo,
  useRef,
  useState,
} from 'react';
import { Canvas, useFrame, useThree } from '@react-three/fiber';
import { Environment } from '@react-three/drei';
import * as THREE from 'three';
import type { Player } from '../../../types/player';
import { CardMesh, type CardMeshHandle } from './CardMesh';
import { TIERS, type CardTier } from './tierConfig';

export interface PlayerCard3DHandle {
  mesh: CardMeshHandle | null;
  canvas: HTMLCanvasElement | null;
}

export interface PlayerCard3DProps {
  player: Player;
  tier?: CardTier;
  /** When false, pointer physics (drag + parallax) are disabled. */
  interactive?: boolean;
  /** Back-compat shim — previously wrapped OrbitControls. Treated like `interactive`. */
  controlsEnabled?: boolean;
  /** Compact mode for tier preview cards — lower DPR, no environment load. */
  compact?: boolean;
}

function webglAvailable(): boolean {
  if (typeof window === 'undefined') return false;
  try {
    const c = document.createElement('canvas');
    return !!(c.getContext('webgl2') || c.getContext('webgl'));
  } catch {
    return false;
  }
}

// ═══════════════════════════════════════════════════════════════════
// Phase machine — mirrors demo `animate()` loop (demo.html lines 1013–1197).
// ═══════════════════════════════════════════════════════════════════
type Phase = 'idle' | 'drag' | 'coast' | 'return';

interface PointerState {
  phase: Phase;
  phaseStart: number;
  pointerInside: boolean;

  // Parallax targets and applied values (rad).
  parallaxTargetX: number;
  parallaxTargetY: number;
  parallaxX: number;
  parallaxY: number;

  // Rotation render / target / velocity (rad, rad/s).
  renderRotX: number;
  renderRotY: number;
  targetRotX: number;
  targetRotY: number;
  velRotX: number;
  velRotY: number;

  // Drag session.
  dragging: boolean;
  pendingDrag: boolean;
  pointerType: string;
  dragStartClientX: number;
  dragStartClientY: number;
  dragBaseRotX: number;
  dragBaseRotY: number;
  dragXSign: number;

  lastActivityAt: number;
}

function makePointerState(): PointerState {
  return {
    phase: 'idle',
    phaseStart: 0,
    pointerInside: false,
    parallaxTargetX: 0,
    parallaxTargetY: 0,
    parallaxX: 0,
    parallaxY: 0,
    renderRotX: 0,
    renderRotY: 0,
    targetRotX: 0,
    targetRotY: 0,
    velRotX: 0,
    velRotY: 0,
    dragging: false,
    pendingDrag: false,
    pointerType: 'mouse',
    dragStartClientX: 0,
    dragStartClientY: 0,
    dragBaseRotX: 0,
    dragBaseRotY: 0,
    dragXSign: 1,
    lastActivityAt: 0,
  };
}

const COAST_MS = 2000;
const COAST_DAMP = 1.1;
const RETURN_K = 0.44;
const RETURN_D = 2 * Math.sqrt(RETURN_K);
const DRAG_SENS = 0.01;
const MAX_X_TILT = Math.PI / 3;
// Touch gesture classifier threshold — commit to drag only after this much
// movement, so a tap / vertical scroll on the card doesn't snap-rotate.
const DRAG_COMMIT_PX = 8;

interface CardPhaseDriverProps {
  meshRef: React.RefObject<CardMeshHandle | null>;
  stateRef: React.RefObject<PointerState>;
}

function CardPhaseDriver({ meshRef, stateRef }: CardPhaseDriverProps) {
  const { invalidate } = useThree();

  useFrame((_, delta) => {
    const group = meshRef.current?.group;
    const s = stateRef.current;
    if (!group || !s) return;

    const dt = Math.min(delta, 0.033);
    const now = performance.now();
    const inPhaseFor = now - s.phaseStart;

    if (s.phase === 'coast') {
      s.renderRotX += s.velRotX * dt;
      s.renderRotY += s.velRotY * dt;
      const decay = Math.exp(-COAST_DAMP * dt);
      s.velRotX *= decay;
      s.velRotY *= decay;
      if (s.renderRotX > MAX_X_TILT) {
        s.renderRotX = MAX_X_TILT;
        s.velRotX = 0;
      }
      if (s.renderRotX < -MAX_X_TILT) {
        s.renderRotX = -MAX_X_TILT;
        s.velRotX = 0;
      }
      if (inPhaseFor >= COAST_MS) {
        s.targetRotX = 0;
        s.targetRotY = Math.round(s.renderRotY / (2 * Math.PI)) * 2 * Math.PI;
        s.phase = 'return';
        s.phaseStart = now;
      }
    } else if (s.phase === 'return') {
      const aX = (s.targetRotX - s.renderRotX) * RETURN_K - s.velRotX * RETURN_D;
      const aY = (s.targetRotY - s.renderRotY) * RETURN_K - s.velRotY * RETURN_D;
      s.velRotX += aX * dt;
      s.renderRotX += s.velRotX * dt;
      s.velRotY += aY * dt;
      s.renderRotY += s.velRotY * dt;
      if (
        Math.abs(s.targetRotX - s.renderRotX) < 0.0015 &&
        Math.abs(s.velRotX) < 0.003 &&
        Math.abs(s.targetRotY - s.renderRotY) < 0.0015 &&
        Math.abs(s.velRotY) < 0.003
      ) {
        s.renderRotX = s.targetRotX;
        s.renderRotY = s.targetRotY;
        s.velRotX = 0;
        s.velRotY = 0;
        s.phase = 'idle';
        s.phaseStart = now;
      }
    } else if (s.phase === 'drag') {
      // Soft catch-up — gives the card weight instead of 1:1 tracking.
      const alpha = 1 - Math.exp(-dt * 8.5);
      const prevX = s.renderRotX;
      const prevY = s.renderRotY;
      s.renderRotX += (s.targetRotX - s.renderRotX) * alpha;
      s.renderRotY += (s.targetRotY - s.renderRotY) * alpha;
      s.velRotX = (s.renderRotX - prevX) / Math.max(dt, 0.001);
      s.velRotY = (s.renderRotY - prevY) / Math.max(dt, 0.001);
    }

    if (s.phase === 'idle') {
      s.parallaxX = THREE.MathUtils.lerp(s.parallaxX, s.parallaxTargetX, 0.08);
      s.parallaxY = THREE.MathUtils.lerp(s.parallaxY, s.parallaxTargetY, 0.08);
    } else {
      s.parallaxX = THREE.MathUtils.lerp(s.parallaxX, 0, 0.15);
      s.parallaxY = THREE.MathUtils.lerp(s.parallaxY, 0, 0.15);
    }

    group.rotation.x = s.renderRotX + s.parallaxX;
    group.rotation.y = s.renderRotY + s.parallaxY;

    // Keep the frame shader ticking while we're animating.
    if (s.phase !== 'idle' || s.pointerInside || now - s.lastActivityAt < 1500) {
      invalidate();
    }
  });

  return null;
}

// ═══════════════════════════════════════════════════════════════════
// Main component
// ═══════════════════════════════════════════════════════════════════
export const PlayerCard3D = forwardRef<PlayerCard3DHandle, PlayerCard3DProps>(
  function PlayerCard3D(
    { player, tier = 1, interactive = true, controlsEnabled = true, compact = false },
    ref,
  ) {
    const meshRef = useRef<CardMeshHandle>(null);
    const canvasElRef = useRef<HTMLCanvasElement | null>(null);
    const stageRef = useRef<HTMLDivElement>(null);
    const pointerState = useRef<PointerState>(makePointerState());
    const [supported, setSupported] = useState<boolean | null>(null);

    const canInteract = interactive && controlsEnabled && !compact;

    useEffect(() => {
      setSupported(webglAvailable());
    }, []);

    useImperativeHandle(
      ref,
      () => ({
        get mesh() {
          return meshRef.current;
        },
        get canvas() {
          return canvasElRef.current;
        },
      }),
      [],
    );

    const tierEntry = TIERS[tier];

    // ── Pointer handlers ─────────────────────────────────────────────
    const handlePointerEnter = useCallback(() => {
      if (!canInteract) return;
      pointerState.current.pointerInside = true;
      pointerState.current.lastActivityAt = performance.now();
    }, [canInteract]);

    const handlePointerLeave = useCallback(() => {
      if (!canInteract) return;
      const s = pointerState.current;
      s.pointerInside = false;
      s.parallaxTargetX = 0;
      s.parallaxTargetY = 0;
      s.lastActivityAt = performance.now();
    }, [canInteract]);

    const handlePointerMove = useCallback((e: React.PointerEvent<HTMLDivElement>) => {
      if (!canInteract) return;
      const s = pointerState.current;

      // Pending gesture: classify as horizontal scrub vs vertical scroll.
      // Under `touch-action: pan-y` the browser steals the gesture on vertical
      // intent — we must not enter the 'drag' phase (and thus coast→return)
      // for gestures that turn out to be scrolls.
      if (s.pendingDrag) {
        const dx = e.clientX - s.dragStartClientX;
        const dy = e.clientY - s.dragStartClientY;
        const adx = Math.abs(dx);
        const ady = Math.abs(dy);
        if (adx >= DRAG_COMMIT_PX && adx > ady) {
          s.pendingDrag = false;
          s.dragging = true;
          s.phase = 'drag';
          s.phaseStart = performance.now();
          try {
            (e.currentTarget as HTMLDivElement).setPointerCapture(e.pointerId);
          } catch {
            /* ignore */
          }
          // fall through to the drag-move branch below with current deltas.
        } else if (ady >= DRAG_COMMIT_PX) {
          // Vertical intent — release gesture; browser's pan-y scrolls.
          s.pendingDrag = false;
          return;
        } else {
          // Still inside the dead-zone; wait for more movement.
          return;
        }
      }

      if (s.dragging) {
        const dx = e.clientX - s.dragStartClientX;
        const dy = e.clientY - s.dragStartClientY;
        // Even after committing to a drag, a clear vertical swipe should
        // hand control back to the browser's native scroll. Release pointer
        // capture so `touch-action: pan-y` can take over.
        if (
          s.pointerType !== 'mouse' &&
          Math.abs(dy) > 16 &&
          Math.abs(dy) > Math.abs(dx) * 1.75
        ) {
          s.dragging = false;
          s.phase = 'coast';
          s.phaseStart = performance.now();
          try {
            (e.currentTarget as HTMLDivElement).releasePointerCapture(e.pointerId);
          } catch {
            /* ignore */
          }
          return;
        }
        const ny = s.dragBaseRotY + dx * DRAG_SENS;
        const nx = THREE.MathUtils.clamp(
          s.dragBaseRotX + s.dragXSign * dy * DRAG_SENS,
          -MAX_X_TILT,
          MAX_X_TILT,
        );
        s.targetRotX = nx;
        s.targetRotY = ny;
        s.lastActivityAt = performance.now();
        return;
      }

      // Parallax only for mouse — a touch that's already released shouldn't
      // leave parallax targets hanging.
      if (s.pointerType !== 'mouse') return;
      const r = (e.currentTarget as HTMLDivElement).getBoundingClientRect();
      const nx = ((e.clientX - r.left) / r.width - 0.5) * 2;
      const ny = ((e.clientY - r.top) / r.height - 0.5) * 2;
      s.parallaxTargetY = nx * 0.06;
      s.parallaxTargetX = -ny * 0.04;
      s.lastActivityAt = performance.now();
    }, [canInteract]);

    const handlePointerDown = useCallback((e: React.PointerEvent<HTMLDivElement>) => {
      if (!canInteract) return;
      const s = pointerState.current;
      s.pointerType = e.pointerType;
      s.dragStartClientX = e.clientX;
      s.dragStartClientY = e.clientY;
      s.dragBaseRotX = s.renderRotX;
      s.dragBaseRotY = s.renderRotY;
      s.velRotX = 0;
      s.velRotY = 0;
      const r = (e.currentTarget as HTMLDivElement).getBoundingClientRect();
      s.dragXSign = e.clientY < r.top + r.height / 2 ? -1 : 1;
      s.lastActivityAt = performance.now();

      if (e.pointerType === 'mouse') {
        // Mouse: commit immediately — no pan-y conflict on desktop.
        s.dragging = true;
        s.phase = 'drag';
        s.phaseStart = performance.now();
        try {
          (e.currentTarget as HTMLDivElement).setPointerCapture(e.pointerId);
        } catch {
          /* ignore — some environments block pointer capture. */
        }
      } else {
        // Touch / pen: defer. Wait for move deltas to classify the gesture.
        s.pendingDrag = true;
      }
    }, [canInteract]);

    const handlePointerUp = useCallback((e: React.PointerEvent<HTMLDivElement>) => {
      const s = pointerState.current;
      if (s.pendingDrag) {
        // Tap or aborted classification — don't touch the phase machine.
        s.pendingDrag = false;
        return;
      }
      if (!s.dragging) return;
      s.dragging = false;
      s.phase = 'coast';
      s.phaseStart = performance.now();
      try {
        (e.currentTarget as HTMLDivElement).releasePointerCapture(e.pointerId);
      } catch {
        /* ignore */
      }
      s.lastActivityAt = performance.now();
    }, []);

    // Corner light positions — warm accents at card corners (demo lines 983–990).
    const cornerLights = useMemo(
      () =>
        [
          { pos: [1.4, 1.9, 1.2] as const, intensity: 0.55 },
          { pos: [-1.4, 1.9, 1.2] as const, intensity: 0.55 },
          { pos: [1.4, -1.9, 1.2] as const, intensity: 0.45 },
          { pos: [-1.4, -1.9, 1.2] as const, intensity: 0.45 },
        ],
      [],
    );

    // ── WebGL fallback ──────────────────────────────────────────────
    if (supported === false) {
      const first = player.firstName || player.name?.split(' ')[0] || '';
      const last = player.lastName || player.name?.split(' ').slice(1).join(' ') || '';
      return (
        <div
          className="relative w-full overflow-hidden rounded-[20px] border border-zinc-800/60 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black shadow-2xl"
          style={{ aspectRatio: '2 / 2.82' }}
        >
          {(player.playerPhotoUrl || player.photoUrl || player.photo) && (
            <img
              src={player.playerPhotoUrl || player.photoUrl || player.photo}
              alt=""
              className="absolute inset-0 h-full w-full object-cover opacity-70"
              referrerPolicy="no-referrer"
            />
          )}
          <div className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-black via-black/60 to-transparent p-5">
            <p className="text-[10px] font-black uppercase tracking-widest text-yellow-500">
              {tierEntry.label}
            </p>
            <p className="mt-1 text-2xl font-black italic uppercase leading-none tracking-tighter text-white">
              {first}
            </p>
            <p className="text-2xl font-black italic uppercase leading-none tracking-tighter text-yellow-500">
              {last}
            </p>
          </div>
        </div>
      );
    }

    return (
      <div
        ref={stageRef}
        className="relative w-full overflow-hidden rounded-[20px]"
        // `pan-y` on the interactive card lets the user scroll the page
        // vertically by swiping up/down on the card — horizontal drags are
        // still captured for rotation. Non-interactive previews set `auto`
        // so the parent snap-carousel and page scroll both work.
        style={{ aspectRatio: '2 / 2.82', touchAction: canInteract ? 'pan-y' : 'auto' }}
        onPointerEnter={handlePointerEnter}
        onPointerLeave={handlePointerLeave}
        onPointerMove={handlePointerMove}
        onPointerDown={handlePointerDown}
        onPointerUp={handlePointerUp}
        onPointerCancel={handlePointerUp}
      >
        <Canvas
          frameloop="demand"
          dpr={compact ? [1, 1.5] : [1, 2]}
          camera={{ position: [0, 0, 5.2], fov: 38 }}
          gl={{
            antialias: true,
            preserveDrawingBuffer: true,
            alpha: true,
            toneMapping: THREE.ACESFilmicToneMapping,
            toneMappingExposure: 1.2,
            outputColorSpace: THREE.SRGBColorSpace,
          }}
          onCreated={({ gl }) => {
            canvasElRef.current = gl.domElement;
          }}
        >
          {!compact && <Environment preset="apartment" environmentIntensity={0.6} />}

          {/* Key + fill lights (demo lines 969–980). */}
          <directionalLight position={[0, 6, 2]} intensity={1.6} />
          <directionalLight position={[-0.8, 2.5, -3]} intensity={0.55} />
          {cornerLights.map((l, i) => (
            <pointLight
              key={i}
              position={l.pos}
              intensity={l.intensity}
              color={'#ffe2a8'}
              distance={5}
              decay={2}
            />
          ))}
          <ambientLight intensity={0.45} />

          <Suspense fallback={null}>
            <CardMesh ref={meshRef} player={player} tier={tier} />
          </Suspense>

          {canInteract && <CardPhaseDriver meshRef={meshRef} stateRef={pointerState} />}
        </Canvas>
      </div>
    );
  },
);
