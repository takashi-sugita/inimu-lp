'use strict';

(() => {
  if (!Element.prototype.animate) return;
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

  document.querySelectorAll('#flow .flow-steps li').forEach((step) => {
    const image = step.querySelector('img');
    const title = step.querySelector('h3');
    if (!image || !title) return;

    let animations = [];
    const animate = (active) => {
      const imageTransform = getComputedStyle(image).transform;
      const titleTransform = getComputedStyle(title).transform;
      animations.forEach((animation) => animation.cancel());
      animations = [
        image.animate(
          [{ transform: imageTransform }, { transform: active ? 'scale(1.035)' : 'none' }],
          { duration: 300, easing: 'ease-out', fill: 'forwards' }
        ),
        title.animate(
          [{ transform: titleTransform }, { transform: active ? 'translateY(-4px)' : 'none' }],
          { duration: 300, easing: 'ease-out', fill: 'forwards' }
        )
      ];
    };

    [image, title].forEach((element) => {
      element.addEventListener('pointerenter', (event) => {
        if (event.pointerType === 'mouse' && !reducedMotion.matches) animate(true);
      });
      element.addEventListener('pointerleave', (event) => {
        if (event.pointerType === 'mouse' && !reducedMotion.matches && event.relatedTarget !== image && event.relatedTarget !== title) animate(false);
      });
    });
    reducedMotion.addEventListener('change', () => {
      if (reducedMotion.matches) animations.forEach((animation) => animation.cancel());
    });
  });
})();
