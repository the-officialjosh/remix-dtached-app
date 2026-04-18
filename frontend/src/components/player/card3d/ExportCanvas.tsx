/**
 * ExportCanvas — hidden 1080×1522 sibling canvas used only during share-video
 * export. Never visible to the user; mounted off-screen (fixed, opacity: 0,
 * pointer-events: none) so the browser actually rasterizes it.
 *
 * Scene composition mirrors PlayerCard3D but adds:
 *   - Fireworks (progress-driven, gated by `enabled`)
 *   - `frameloop="always"` for deterministic frame capture at every tick
 *   - A fixed camera (no pointer physics) so the share animation is 100%
 *     GSAP-driven and reproducible across runs.
 *
 * The component exposes an imperative handle so ShareButton can:
 *   - grab the raw `<canvas>` for the encoder
 *   - grab the `CardMeshHandle` for `playShareAnimation(mesh)`
 *   - nudge the fireworks progress bar (0..1) as the timeline advances
 */

import {
  forwardRef,
  Suspense,
  useCallback,
  useImperativeHandle,
  useMemo,
  useRef,
  useState,
} from 'react';
import { Canvas } from '@react-three/fiber';
import { Environment } from '@react-three/drei';
import * as THREE from 'three';
import type { Player } from '../../../types/player';
import { CardMesh, type CardMeshHandle } from './CardMesh';
import { Fireworks } from './Fireworks';
import type { CardTier } from './tierConfig';

// 1080×1522 ≈ 2:2.82 card aspect. The source card geometry is CARD_W=2, CARD_H=2.82,
// so the canvas maps 1:1 onto the card at a fixed camera distance.
export const EXPORT_WIDTH = 1080;
export const EXPORT_HEIGHT = 1522;

export interface ExportCanvasHandle {
  canvas: HTMLCanvasElement | null;
  mesh: CardMeshHandle | null;
  /** Drive fireworks emission 0..1 across the timeline. */
  setFireworksProgress: (p: number) => void;
}

export interface ExportCanvasProps {
  player: Player;
  tier?: CardTier;
  /**
   * When false, the Canvas is fully unmounted (no WebGL context, no GPU cost).
   * ShareButton flips this true only for the duration of the export.
   */
  enabled: boolean;
  /** Optional deterministic RNG seed for fireworks burst positions. */
  seed?: number;
}

export const ExportCanvas = forwardRef<ExportCanvasHandle, ExportCanvasProps>(
  function ExportCanvas({ player, tier = 1, enabled, seed }, ref) {
    const meshRef = useRef<CardMeshHandle>(null);
    const canvasElRef = useRef<HTMLCanvasElement | null>(null);
    const [progress, setProgress] = useState(0);

    const setFireworksProgress = useCallback((p: number) => {
      setProgress(Math.max(0, Math.min(1, p)));
    }, []);

    useImperativeHandle(
      ref,
      () => ({
        get canvas() {
          return canvasElRef.current;
        },
        get mesh() {
          return meshRef.current;
        },
        setFireworksProgress,
      }),
      [setFireworksProgress],
    );

    // Corner lights — identical to the live card (kept here so the export
    // matches what the user sees, not a stripped-down scene).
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

    if (!enabled) return null;

    return (
      <div
        aria-hidden="true"
        style={{
          position: 'fixed',
          left: 0,
          top: 0,
          width: `${EXPORT_WIDTH}px`,
          height: `${EXPORT_HEIGHT}px`,
          // Stay in the layout so the browser allocates a backing store,
          // but invisible and non-interactive.
          opacity: 0,
          pointerEvents: 'none',
          zIndex: -1,
        }}
      >
        <Canvas
          frameloop="always"
          dpr={1}
          gl={{
            antialias: true,
            preserveDrawingBuffer: true,
            alpha: true,
            toneMapping: THREE.ACESFilmicToneMapping,
            toneMappingExposure: 1.2,
            outputColorSpace: THREE.SRGBColorSpace,
          }}
          camera={{ position: [0, 0, 5.2], fov: 38 }}
          style={{ width: `${EXPORT_WIDTH}px`, height: `${EXPORT_HEIGHT}px` }}
          onCreated={({ gl, size }) => {
            canvasElRef.current = gl.domElement;
            // Force the backing store to the export dimensions regardless of
            // CSS — R3F normally matches the DOM, but we want pixel-perfect
            // 1080×1522 for the encoder.
            gl.setPixelRatio(1);
            gl.setSize(EXPORT_WIDTH, EXPORT_HEIGHT, false);
            // Make sure the reported size matches.
            if (size.width !== EXPORT_WIDTH || size.height !== EXPORT_HEIGHT) {
              // R3F will reconcile on next frame via resize observer.
            }
          }}
        >
          <Environment preset="apartment" environmentIntensity={0.6} />

          {/* Key + fill lights — same as live card. */}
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

          {/* Fireworks sit behind the card (z = -1.2 in Fireworks.tsx). */}
          <Fireworks enabled={enabled} progress={progress} seed={seed} />

          <Suspense fallback={null}>
            <CardMesh ref={meshRef} player={player} tier={tier} />
          </Suspense>
        </Canvas>
      </div>
    );
  },
);
