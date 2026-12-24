import { memo } from 'react';
import { Environment, Lightformer } from '@react-three/drei';

// Generate the reflections locally so a missing remote HDR cannot take down the dashboard.
export const CardLighting = memo(function CardLighting() {
  return (
    <>
      <Environment resolution={128} frames={1} environmentIntensity={0.6}>
        <Lightformer position={[0, 4, 2]} scale={[6, 3, 1]} intensity={3} target={[0, 0, 0]} />
        <Lightformer position={[-4, 0, 1]} scale={[2, 6, 1]} intensity={2} target={[0, 0, 0]} />
        <Lightformer position={[4, 0, -2]} scale={[2, 6, 1]} intensity={2} target={[0, 0, 0]} />
      </Environment>
      <directionalLight position={[0, 6, 2]} intensity={1.6} />
      <directionalLight position={[-0.8, 2.5, -3]} intensity={0.55} />
      {[-1.4, 1.4].map(x => [-1.9, 1.9].map(y => (
        <pointLight
          key={`${x},${y}`}
          position={[x, y, 1.2]}
          intensity={y > 0 ? 0.55 : 0.45}
          color="#ffe2a8"
          distance={5}
          decay={2}
        />
      )))}
      <ambientLight intensity={0.45} />
    </>
  );
});
