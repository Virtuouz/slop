import type { Island } from '../../contracts/features.ts';

export const mount: Island['mount'] = (root, _scope, signal) => {
  for (const img of root.querySelectorAll<HTMLImageElement>('.slop-media img,.slop-footage img')) {
    const fail = () => {
      img.hidden = true;
      const label = img.closest('.slop-media')?.querySelector('span');
      if (label && img.alt) label.hidden = false;
    };
    img.addEventListener('error',fail,{signal});
    if (img.complete && !img.naturalWidth) fail();
  }
  const observer = new IntersectionObserver(entries => {
    for (const e of entries) if (!e.isIntersecting) (e.target as HTMLVideoElement).pause();
  });
  for (const video of root.querySelectorAll<HTMLVideoElement>('.slop-footage video')) {
    const fail = () => {
      if (!video.isConnected) return;
      const img = new Image(video.width,video.height);
      img.alt = video.getAttribute('aria-label') ?? '';
      img.addEventListener('error',() => img.remove(),{signal});
      img.src = video.poster;
      video.replaceWith(img);
    };
    video.addEventListener('error',fail,{signal});
    video.querySelector('source:last-child')?.addEventListener('error',fail,{signal});
    if (video.error || video.networkState === video.NETWORK_NO_SOURCE) fail();
    else observer.observe(video);
  }
  return () => observer.disconnect();
};
