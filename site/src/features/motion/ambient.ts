import type { Island } from '../../contracts/features.ts';
import { changed, sequence } from './sequence.ts';

type Device = Navigator & { connection?: { saveData?: boolean; effectiveType?: string } };

function quality(width: number) {
  const { connection, hardwareConcurrency } = navigator as Device;
  if (connection?.saveData || connection?.effectiveType?.includes('2g')) return 0;
  return width < 600 || innerWidth < 600 || hardwareConcurrency <= 4 || connection?.effectiveType === '3g' ? 1 : 2;
}

// Use stable offsets so resizing or lowering the count never reshuffles the sky.
function paint(ctx: CanvasRenderingContext2D, effect: string, count: number, seconds: number, ratio: number) {
  const { width, height } = ctx.canvas;
  const fire = effect === 'embers', stars = effect === 'stars';
  ctx.clearRect(0, 0, width, height);
  ctx.fillStyle = fire ? '#ffad58' : stars ? '#dfdeff' : '#cdc4b3';
  ctx.shadowColor = fire ? '#ff622b' : '#ada2ff';
  ctx.shadowBlur = stars || fire ? 4 * ratio : 0;
  for (let i = 1; i <= count; i++) {
    const phase = (i * .381966 + seconds / ((stars ? 24 : 12) + i % 7)) % 1;
    const x = (i * .754878 + .018 * Math.sin(phase * Math.PI * 2 + i)) % 1;
    const y = stars ? i * .56984 % 1 : fire ? 1 - phase : phase;
    const size = ratio * (1 + i % 4 * .45);
    ctx.globalAlpha = .18 + .72 * Math.sin(phase * Math.PI);
    ctx.fillRect(x * width, y * height, size, size * (fire ? 1.6 : .8));
  }
}

export const mount: Island['mount'] = (root, scope, signal) => {
  const scene = root.closest<HTMLElement>('[data-scene]');
  const canvas = root.querySelector<HTMLCanvasElement>('canvas[data-particles]');
  const art = scene?.querySelector<HTMLImageElement>('img[data-art]');
  if (!scene || !canvas || !art || scope.record.startsWith('veil:') || scene.closest('table')) return;
  const video = scene.querySelector<HTMLVideoElement>('video[data-ambient]');
  const ctx = canvas.getContext('2d'), effect = canvas.dataset.particles!;
  let visible = false, level = 2, frame = 0, last = 0, missed = 0, elapsed = 0;
  let introduced = document.hidden || document.documentElement.dataset.effects !== 'on', finish: (() => void) | undefined;
  let ratio = 1, count = 0;

  function draw() {
    if (ctx) paint(ctx, effect, count, elapsed, ratio);
  }
  function tick(now: number) {
    const delay = last ? now - last : 0;
    last = now;
    elapsed += Math.min(delay, 64) / 1000;
    missed = delay > 45 ? missed + 1 : 0;
    if (missed >= 5) {
      level--;
      update();
      return;
    }
    draw();
    frame = requestAnimationFrame(tick);
  }
  function update() {
    cancelAnimationFrame(frame);
    last = missed = 0;
    const active = visible && !document.hidden && !signal.aborted &&
      document.documentElement.dataset.effects === 'on';
    const ready = art!.complete && art!.naturalWidth;
    const width = canvas!.clientWidth, height = canvas!.clientHeight;
    const tier = Math.min(level, quality(width));
    if (!active || !ready || !tier) {
      finish?.();
      // Never call play on behalf of a reader who may have paused the clip.
      video?.pause();
    }
    if (!active || !ready || !width || !height) {
      canvas!.width = 0;
      return;
    }
    if (tier && !introduced && scene!.hasAttribute('data-intro')) {
      introduced = true;
      finish = sequence({ root: scene!, signal, enabled: true });
    }
    if (!ctx || effect === 'still') return;
    ratio = Math.min(devicePixelRatio, tier === 2 ? 1.5 : 1, 2048 / Math.max(width, height));
    canvas!.width = Math.round(width * ratio);
    canvas!.height = Math.round(height * ratio);
    count = Math.min([6, 16, 64][tier], Math.ceil(width * height / (tier === 2 ? 8500 : 18000)));
    draw();
    if (tier) frame = requestAnimationFrame(tick);
  }
  const observer = new IntersectionObserver(entries => {
    visible = entries[entries.length - 1].isIntersecting;
    update();
  });
  observer.observe(scene);
  const resize = new ResizeObserver(update);
  resize.observe(canvas);
  document.addEventListener('visibilitychange', update, { signal });
  document.addEventListener(changed, update, { signal });
  art.addEventListener('load', update, { signal });
  art.addEventListener('error', update, { signal });
  video?.addEventListener('play', update, { signal });
  return () => {
    observer.disconnect();
    resize.disconnect();
    visible = false;
    update();
  };
};
