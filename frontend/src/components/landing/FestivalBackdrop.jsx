import { Component, lazy, Suspense, useEffect, useRef, useState } from 'react';

// Keep the shader and WebGL setup out of the first render.
const Gradient = lazy(() => import('@paper-design/shaders-react').then(m => ({ default: m.MeshGradient })));
const colors = ['#4221a3', '#4838f0', '#742af8', '#f035ab', '#ff834a'];

class ShaderFallback extends Component {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() { return this.state.failed ? null : this.props.children; }
}

export default function FestivalBackdrop() {
  const host = useRef(null);
  const [ready, setReady] = useState(false);
  const [playing, setPlaying] = useState(false);
  useEffect(() => {
    const el = host.current;
    const motion = matchMedia('(prefers-reduced-motion: reduce)');
    const compact = matchMedia('(max-width: 740px)');
    const device = /** @type {Navigator & {deviceMemory?: number, connection?: {saveData?: boolean}}} */ (navigator);
    if (device.connection?.saveData || device.deviceMemory <= 4 || device.hardwareConcurrency <= 4 ||
      !window.WebGL2RenderingContext || !window.IntersectionObserver) return;
    let visible = false;
    let supported;
    const update = () => {
      const enabled = !motion.matches && !compact.matches;
      const run = visible && enabled && !document.hidden;
      if (run && supported === undefined) {
        const gl = document.createElement('canvas').getContext('webgl2', { failIfMajorPerformanceCaveat: true });
        supported = Boolean(gl);
        gl?.getExtension('WEBGL_lose_context')?.loseContext();
      }
      setReady(enabled && Boolean(supported));
      setPlaying(run);
    };
    const observer = new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; update(); });
    const lost = () => { supported = false; update(); };
    const timer = window.setTimeout(() => observer.observe(el), 900);
    motion.addEventListener('change', update);
    compact.addEventListener('change', update);
    document.addEventListener('visibilitychange', update);
    el.addEventListener('webglcontextlost', lost, true);
    return () => {
      clearTimeout(timer);
      observer.disconnect();
      motion.removeEventListener('change', update);
      compact.removeEventListener('change', update);
      document.removeEventListener('visibilitychange', update);
      el.removeEventListener('webglcontextlost', lost, true);
    };
  }, []);

  return <div className="fest-shader" ref={host} aria-hidden="true">
    {ready && <ShaderFallback><Suspense fallback={null}>
      <Gradient width="100%" height="100%" colors={colors} speed={playing ? 0.28 : 0}
        distortion={0.65} swirl={0.38} minPixelRatio={1} maxPixelCount={560000} />
    </Suspense></ShaderFallback>}
  </div>;
}
