import { forwardRef, Suspense, useImperativeHandle, useRef, useState, useEffect } from 'react';
import { Canvas } from '@react-three/fiber';
import { OrbitControls } from '@react-three/drei';
import { EffectComposer, Bloom } from '@react-three/postprocessing';
import type { Player } from '../../../types';
import { CardMesh, type CardMeshHandle } from './CardMesh';
import { TIERS, type CardTier } from './tierConfig';

export interface PlayerCard3DHandle {
  mesh: CardMeshHandle | null;
  canvas: HTMLCanvasElement | null;
}

export interface PlayerCard3DProps {
  player: Player;
  tier?: CardTier;
  interactive?: boolean;
  /** Disable orbit controls explicitly — used during share animation */
  controlsEnabled?: boolean;
  /** Compact mode used by tier preview cards */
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

export const PlayerCard3D = forwardRef<PlayerCard3DHandle, PlayerCard3DProps>(
  function PlayerCard3D({ player, tier = 1, interactive = true, controlsEnabled = true, compact = false }, ref) {
    const meshRef = useRef<CardMeshHandle>(null);
    const canvasElRef = useRef<HTMLCanvasElement | null>(null);
    const [supported, setSupported] = useState<boolean | null>(null);

    useEffect(() => {
      setSupported(webglAvailable());
    }, []);

    useImperativeHandle(ref, () => ({
      get mesh() {
        return meshRef.current;
      },
      get canvas() {
        return canvasElRef.current;
      },
    }), []);

    const tierEntry = TIERS[tier];

    if (supported === false) {
      // Minimal static fallback — keeps name / tier visible without WebGL
      const first = player.firstName || player.name?.split(' ')[0] || '';
      const last = player.lastName || player.name?.split(' ').slice(1).join(' ') || '';
      return (
        <div
          className="relative w-full overflow-hidden rounded-[20px] border border-zinc-800/60 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black shadow-2xl"
          style={{ aspectRatio: '2 / 2.78' }}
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
        className="relative w-full overflow-hidden rounded-[20px]"
        style={{ aspectRatio: '2 / 2.78' }}
      >
        <Canvas
          frameloop="demand"
          dpr={compact ? [1, 1.5] : [1, 2]}
          camera={{ position: [0, 0, 5.3], fov: 28 }}
          gl={{
            antialias: true,
            preserveDrawingBuffer: true,
            alpha: true,
          }}
          onCreated={({ gl }) => {
            canvasElRef.current = gl.domElement;
          }}
        >
          <color attach="background" args={['#05060c']} />
          <ambientLight intensity={0.6} />
          <directionalLight position={[2, 3, 4]} intensity={1.0} />
          <directionalLight position={[-2, -1, 2]} intensity={0.4} />
          <Suspense fallback={null}>
            <CardMesh ref={meshRef} player={player} tier={tier} />
          </Suspense>
          {interactive && controlsEnabled && (
            <OrbitControls
              enablePan={false}
              enableZoom={false}
              minPolarAngle={Math.PI / 3}
              maxPolarAngle={(2 * Math.PI) / 3}
              minAzimuthAngle={-Math.PI / 4}
              maxAzimuthAngle={Math.PI / 4}
              enableDamping
              dampingFactor={0.08}
              rotateSpeed={0.7}
            />
          )}
          {!compact && (
            <EffectComposer>
              <Bloom
                luminanceThreshold={0.55}
                luminanceSmoothing={0.9}
                intensity={0.55}
                mipmapBlur
              />
            </EffectComposer>
          )}
        </Canvas>
      </div>
    );
  },
);
