import { useEffect, useMemo, useRef, useState, forwardRef, useImperativeHandle } from 'react';
import * as THREE from 'three';
import { useFrame, useThree } from '@react-three/fiber';
import type { Player } from '../../../types';
import { CARD_FRAG, CARD_VERT } from './cardShaders';
import { buildBackArt, buildFrontArt } from './cardCanvas';
import { getFinishSettings, TIERS, type CardTier } from './tierConfig';

const CARD_W = 2.0;
const CARD_H = 2.78;
const CARD_D = 0.05;
const CORNER_R = 0.065;
const ZINC = new THREE.Color(0x2d2f36);
const EDGE_MULT = 0.24;

function makeRoundedRectShape(w: number, h: number, r: number) {
  const s = new THREE.Shape();
  const x = -w / 2;
  const y = -h / 2;
  s.moveTo(x + r, y);
  s.lineTo(x + w - r, y);
  s.quadraticCurveTo(x + w, y, x + w, y + r);
  s.lineTo(x + w, y + h - r);
  s.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  s.lineTo(x + r, y + h);
  s.quadraticCurveTo(x, y + h, x, y + h - r);
  s.lineTo(x, y + r);
  s.quadraticCurveTo(x, y, x + r, y);
  return s;
}

function remapShapeUV(geom: THREE.ShapeGeometry, w: number, h: number, flipX = false) {
  const pos = geom.attributes.position;
  const uv = new Float32Array(pos.count * 2);
  for (let i = 0; i < pos.count; i++) {
    let u = (pos.getX(i) + w / 2) / w;
    const v = (pos.getY(i) + h / 2) / h;
    if (flipX) u = 1 - u;
    uv[i * 2] = u;
    uv[i * 2 + 1] = v;
  }
  geom.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
}

export interface CardMeshHandle {
  group: THREE.Group | null;
  shader: THREE.ShaderMaterial | null;
}

interface CardMeshProps {
  player: Player;
  tier: CardTier;
}

export const CardMesh = forwardRef<CardMeshHandle, CardMeshProps>(function CardMesh(
  { player, tier },
  ref,
) {
  const { invalidate } = useThree();
  const groupRef = useRef<THREE.Group>(null);
  const shaderRef = useRef<THREE.ShaderMaterial>(null);
  const [frontTex, setFrontTex] = useState<THREE.CanvasTexture | null>(null);

  const tierEntry = TIERS[tier];
  const finishSettings = useMemo(
    () => getFinishSettings(tierEntry.finish),
    [tierEntry.finish],
  );

  useImperativeHandle(ref, () => ({
    get group() {
      return groupRef.current;
    },
    get shader() {
      return shaderRef.current;
    },
  }), []);

  const imageSrc = player.playerPhotoUrl || player.photoUrl || player.photo;

  useEffect(() => {
    let disposed = false;
    const buildTexture = (img?: HTMLImageElement) => {
      if (disposed) return;
      const canvas = buildFrontArt({ player, tier: tierEntry, artImage: img });
      const tex = new THREE.CanvasTexture(canvas);
      tex.colorSpace = THREE.SRGBColorSpace;
      tex.minFilter = THREE.LinearMipmapLinearFilter;
      tex.generateMipmaps = true;
      setFrontTex((prev) => {
        prev?.dispose();
        return tex;
      });
      invalidate();
    };

    if (imageSrc) {
      const img = new Image();
      img.crossOrigin = 'anonymous';
      img.onload = () => buildTexture(img);
      img.onerror = () => buildTexture();
      img.src = imageSrc;
    } else {
      buildTexture();
    }

    return () => {
      disposed = true;
    };
  }, [player, tierEntry, imageSrc, invalidate]);

  const backTex = useMemo(() => {
    const tex = new THREE.CanvasTexture(buildBackArt(tierEntry));
    tex.colorSpace = THREE.SRGBColorSpace;
    return tex;
  }, [tierEntry]);

  useEffect(() => {
    return () => {
      backTex.dispose();
    };
  }, [backTex]);

  const uniforms = useMemo(
    () => ({
      uBaseArt: { value: null as THREE.Texture | null },
      uTime: { value: 0 },
      uFoilRest: { value: finishSettings.foilRest },
      uFoilMax: { value: finishSettings.foilMax },
      uHueSat: { value: finishSettings.hueSat },
      uBandFreq: { value: 2.0 },
      uShinePulse: { value: 0 },
    }),
    [finishSettings],
  );

  useEffect(() => {
    if (frontTex && shaderRef.current) {
      shaderRef.current.uniforms.uBaseArt.value = frontTex;
      invalidate();
    }
  }, [frontTex, invalidate]);

  useFrame((_, delta) => {
    if (shaderRef.current) {
      shaderRef.current.uniforms.uTime.value += delta;
    }
  });

  const shape = useMemo(() => makeRoundedRectShape(CARD_W, CARD_H, CORNER_R), []);
  const frontGeom = useMemo(() => {
    const geom = new THREE.ShapeGeometry(shape, 24);
    remapShapeUV(geom, CARD_W, CARD_H, false);
    geom.computeVertexNormals();
    return geom;
  }, [shape]);
  const backGeom = useMemo(() => {
    const geom = new THREE.ShapeGeometry(shape, 24);
    remapShapeUV(geom, CARD_W, CARD_H, true);
    geom.computeVertexNormals();
    return geom;
  }, [shape]);
  const extrudeGeom = useMemo(() => {
    const geom = new THREE.ExtrudeGeometry(shape, {
      depth: CARD_D,
      bevelEnabled: false,
      steps: 1,
      curveSegments: 24,
    });
    geom.translate(0, 0, -CARD_D / 2);
    return geom;
  }, [shape]);

  const hiddenCapMat = useMemo(() => new THREE.MeshBasicMaterial({ visible: false }), []);
  const edgeMat = useMemo(
    () => new THREE.MeshBasicMaterial({ color: ZINC.clone().multiplyScalar(EDGE_MULT) }),
    [],
  );

  if (!frontTex) return null;

  return (
    <group ref={groupRef}>
      <mesh geometry={frontGeom} position={[0, 0, CARD_D / 2 + 0.0008]}>
        <shaderMaterial
          ref={shaderRef}
          uniforms={uniforms}
          vertexShader={CARD_VERT}
          fragmentShader={CARD_FRAG}
        />
      </mesh>
      <mesh geometry={backGeom} position={[0, 0, -CARD_D / 2 - 0.0008]} rotation={[0, Math.PI, 0]}>
        <meshBasicMaterial map={backTex} />
      </mesh>
      <mesh geometry={extrudeGeom} material={[hiddenCapMat, edgeMat]} />
    </group>
  );
});

export { CARD_W, CARD_H };
