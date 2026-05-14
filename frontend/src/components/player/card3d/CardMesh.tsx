import { useEffect, useMemo, useRef, useState, forwardRef, useImperativeHandle } from 'react';
import * as THREE from 'three';
import { useFrame, useThree } from '@react-three/fiber';
import type { Player } from '../../../types/player';
import { CARD_VERT, FRAME_FRAG } from './cardShaders';
import { buildBackArt, buildFrontArt, preloadDtachedLogo, preloadDtachedSticker } from './cardCanvas';
import { TIERS, type CardTier } from './tierConfig';

// Card dimensions — ported from demo (CARD_W × CARD_H × CARD_D).
const CARD_W = 2.0;
const CARD_H = 2.82;
const CARD_D = 0.05;
const CORNER_R = 0.115;

// Frame ring — matches demo `FRAME_T` + inner rounded-rect radius.
const FRAME_T = 0.072;
const INNER_W = CARD_W - 2 * FRAME_T;
const INNER_H = CARD_H - 2 * FRAME_T;
const INNER_R = 0.045;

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

/** Clockwise-wound hole path — ShapeGeometry cuts it from the CCW outer shape. */
function makeRoundedRectHolePath(w: number, h: number, r: number) {
  const p = new THREE.Path();
  const x = -w / 2;
  const y = -h / 2;
  p.moveTo(x + r, y);
  p.quadraticCurveTo(x, y, x, y + r);
  p.lineTo(x, y + h - r);
  p.quadraticCurveTo(x, y + h, x + r, y + h);
  p.lineTo(x + w - r, y + h);
  p.quadraticCurveTo(x + w, y + h, x + w, y + h - r);
  p.lineTo(x + w, y + r);
  p.quadraticCurveTo(x + w, y, x + w - r, y);
  p.lineTo(x + r, y);
  return p;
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

/**
 * UV remap for the inner art mesh: sample only the 768×1080 canvas's inner
 * rectangle (inset by FT=28 on each side) so rounded-corner rendering of the
 * ring doesn't pull from the frame area. Matches demo `remapArtUV`.
 */
function remapArtUV(geom: THREE.ShapeGeometry) {
  const pos = geom.attributes.position;
  const uv = new Float32Array(pos.count * 2);
  const CW = 768;
  const CH = 1080;
  const FT_PX = 28;
  const IX = FT_PX;
  const IY = FT_PX;
  const IW_PX = CW - FT_PX * 2;
  const IH_PX = CH - FT_PX * 2;
  for (let i = 0; i < pos.count; i++) {
    const lx = pos.getX(i);
    const ly = pos.getY(i);
    const u = IX / CW + ((lx + INNER_W / 2) / INNER_W) * (IW_PX / CW);
    const v = (CH - IY - IH_PX) / CH + ((ly + INNER_H / 2) / INNER_H) * (IH_PX / CH);
    uv[i * 2] = u;
    uv[i * 2 + 1] = v;
  }
  geom.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
}

export interface CardMeshHandle {
  group: THREE.Group | null;
  frameShader: THREE.ShaderMaterial | null;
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
  const frameShaderRef = useRef<THREE.ShaderMaterial>(null);
  const [frontTex, setFrontTex] = useState<THREE.CanvasTexture | null>(null);

  const tierEntry = TIERS[tier];

  // Kick off the Dtached-logo preload the first time any card mounts. Once the
  // PNG resolves we flip `logoReady`, which is in the `backTex` dep list so
  // the back texture rebuilds with the real logo (replacing the "D" fallback).
  const [logoReady, setLogoReady] = useState(false);
  useEffect(() => {
    let alive = true;
    preloadDtachedLogo()
      .then(() => {
        if (alive) setLogoReady(true);
      })
      .catch(() => {
        // Leave `logoReady` false — back card keeps the "D" fallback forever.
      });
    return () => {
      alive = false;
    };
  }, []);

  // Holographic DTACHED sticker for the front face. Same pattern as the logo:
  // module-scope cache + Promise; flip `stickerReady` so the front texture
  // rebuilds once the PNG decodes (badge is omitted until then).
  const [stickerReady, setStickerReady] = useState(false);
  useEffect(() => {
    let alive = true;
    preloadDtachedSticker()
      .then(() => {
        if (alive) setStickerReady(true);
      })
      .catch(() => {
        // Asset missing — front card renders without the badge.
      });
    return () => {
      alive = false;
    };
  }, []);

  useImperativeHandle(
    ref,
    () => ({
      get group() {
        return groupRef.current;
      },
      get frameShader() {
        return frameShaderRef.current;
      },
    }),
    [],
  );

  // Action-shot card photo wins over the 1:1 profile headshot when both
  // exist (issue #933 — the two slots serve different crops). Falls back
  // to `photoUrl` so single-photo users still get a card.
  const imageSrc = player.cardPhotoUrl || player.photoUrl;

  // Build front texture when photo loads (or immediately if no photo).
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
      // CORS-clean load. If the host doesn't send `Access-Control-Allow-Origin`,
      // we must render WITHOUT the photo — drawing a non-CORS image taints the
      // 768×1080 canvas, and WebGL then refuses to upload the texture
      // (`SecurityError: The canvas has been tainted by cross-origin data`),
      // leaving the whole front face blank. Better to lose the photo than the
      // entire front. The photo reappears automatically once the host sends
      // CORS headers.
      //
      // The `?_cors=1` cache-bust prevents the browser from reusing a previously
      // cached non-CORS response (e.g. from an <img> elsewhere on the page) —
      // a common reason `crossOrigin="anonymous"` silently fails on repeat visits.
      const corsUrl = imageSrc.includes('?') ? `${imageSrc}&_cors=1` : `${imageSrc}?_cors=1`;
      const img = new Image();
      img.crossOrigin = 'anonymous';
      img.onload = () => buildTexture(img);
      img.onerror = (e) => {
        // Surface the URL we tried, so we can distinguish CORS failures (host
        // didn't send `Access-Control-Allow-Origin`) from 403/404 (presigned
        // URL expired / wrong path) from an unset `photoUrl` in the DTO.
        console.warn(
          '[card3d] photo failed to load (rendering card without it):',
          {
            src: corsUrl,
            cardPhotoUrl: player.cardPhotoUrl,
            photoUrl: player.photoUrl,
          },
          e,
        );
        buildTexture();
      };
      img.src = corsUrl;
    } else {
      buildTexture();
    }

    return () => {
      disposed = true;
    };
  }, [player, tierEntry, imageSrc, stickerReady, invalidate]);

  const backTex = useMemo(() => {
    const tex = new THREE.CanvasTexture(buildBackArt(player, tierEntry));
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.generateMipmaps = true;
    return tex;
    // `logoReady` is included so the back texture rebuilds once the Dtached
    // logo PNG has decoded and the module-scope cache is populated.
  }, [player, tierEntry, logoReady]);

  useEffect(() => {
    return () => {
      backTex.dispose();
    };
  }, [backTex]);

  // Frame shader uniforms — repopulated per tier.
  const frameUniforms = useMemo(
    () => ({
      uTime: { value: 0 },
      uPattern: { value: tierEntry.pattern },
      uColorA: { value: new THREE.Color(tierEntry.colorA) },
      uColorB: { value: new THREE.Color(tierEntry.colorB) },
    }),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  // Push tier updates into existing uniform objects (so the ShaderMaterial
  // stays alive and GSAP share animation can still drive it).
  useEffect(() => {
    frameUniforms.uPattern.value = tierEntry.pattern;
    frameUniforms.uColorA.value.set(tierEntry.colorA);
    frameUniforms.uColorB.value.set(tierEntry.colorB);
    invalidate();
  }, [tierEntry, frameUniforms, invalidate]);

  // Animate frame uTime.
  useFrame((_, delta) => {
    frameUniforms.uTime.value += delta;
    invalidate();
  });

  // Geometries.
  const frameShape = useMemo(() => {
    const outer = makeRoundedRectShape(CARD_W, CARD_H, CORNER_R);
    outer.holes.push(makeRoundedRectHolePath(INNER_W, INNER_H, INNER_R));
    return outer;
  }, []);
  const innerShape = useMemo(() => makeRoundedRectShape(INNER_W, INNER_H, INNER_R), []);
  const outerShape = useMemo(() => makeRoundedRectShape(CARD_W, CARD_H, CORNER_R), []);

  const frontArtGeom = useMemo(() => {
    const g = new THREE.ShapeGeometry(innerShape, 24);
    remapArtUV(g);
    g.computeVertexNormals();
    return g;
  }, [innerShape]);

  const frameGeom = useMemo(() => {
    const g = new THREE.ShapeGeometry(frameShape, 24);
    remapShapeUV(g, CARD_W, CARD_H, false);
    g.computeVertexNormals();
    return g;
  }, [frameShape]);

  const backGeom = useMemo(() => {
    const g = new THREE.ShapeGeometry(outerShape, 24);
    remapShapeUV(g, CARD_W, CARD_H, false);
    g.computeVertexNormals();
    return g;
  }, [outerShape]);

  const edgeGeom = useMemo(() => {
    const g = new THREE.ExtrudeGeometry(outerShape, {
      depth: CARD_D,
      bevelEnabled: false,
      steps: 1,
      curveSegments: 24,
    });
    g.translate(0, 0, -CARD_D / 2);
    return g;
  }, [outerShape]);

  // Dispose geometries on unmount.
  useEffect(() => {
    return () => {
      frontArtGeom.dispose();
      frameGeom.dispose();
      backGeom.dispose();
      edgeGeom.dispose();
    };
  }, [frontArtGeom, frameGeom, backGeom, edgeGeom]);

  // Materials (memoised so references stay stable across renders).
  const frontArtMat = useMemo(
    () =>
      new THREE.MeshPhysicalMaterial({
        metalness: 0.04,
        roughness: 0.75,
        clearcoat: 0.25,
        clearcoatRoughness: 0.35,
        envMapIntensity: 0.25,
      }),
    [],
  );

  const backMat = useMemo(
    () =>
      new THREE.MeshPhysicalMaterial({
        metalness: 0.35,
        roughness: 0.55,
        clearcoat: 0.15,
        clearcoatRoughness: 0.45,
        envMapIntensity: 0.35,
      }),
    [],
  );

  const hiddenCapMat = useMemo(() => new THREE.MeshBasicMaterial({ visible: false }), []);
  const edgeMat = useMemo(
    () =>
      new THREE.MeshStandardMaterial({
        color: 0x0d0e12,
        metalness: 1.0,
        roughness: 0.22,
        envMapIntensity: 1.2,
      }),
    [],
  );

  // Wire textures onto materials when they arrive / change.
  useEffect(() => {
    if (!frontTex) return;
    frontArtMat.map = frontTex;
    frontArtMat.needsUpdate = true;
    invalidate();
  }, [frontTex, frontArtMat, invalidate]);

  useEffect(() => {
    backMat.map = backTex;
    backMat.needsUpdate = true;
    invalidate();
  }, [backTex, backMat, invalidate]);

  useEffect(() => {
    return () => {
      frontArtMat.dispose();
      backMat.dispose();
      hiddenCapMat.dispose();
      edgeMat.dispose();
    };
  }, [frontArtMat, backMat, hiddenCapMat, edgeMat]);

  if (!frontTex) return null;

  return (
    <group ref={groupRef}>
      {/* Inner printed art (MeshPhysicalMaterial — no tint bleed). */}
      <mesh geometry={frontArtGeom} material={frontArtMat} position={[0, 0, CARD_D / 2 + 0.0008]} />

      {/* Animated frame ring (ShaderMaterial). */}
      <mesh geometry={frameGeom} position={[0, 0, CARD_D / 2 + 0.0012]}>
        <shaderMaterial
          ref={frameShaderRef}
          uniforms={frameUniforms}
          vertexShader={CARD_VERT}
          fragmentShader={FRAME_FRAG}
        />
      </mesh>

      {/* Back face (platinum laminate). */}
      <mesh
        geometry={backGeom}
        material={backMat}
        position={[0, 0, -CARD_D / 2 - 0.0008]}
        rotation={[0, Math.PI, 0]}
      />

      {/* Side walls — dark metal. */}
      <mesh geometry={edgeGeom} material={[hiddenCapMat, edgeMat]} />
    </group>
  );
});

export { CARD_W, CARD_H };
