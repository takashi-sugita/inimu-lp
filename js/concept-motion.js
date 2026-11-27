'use strict';

(() => {
  if (!Element.prototype.animate) return;
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

  document.querySelectorAll('#about .concept-cards li, #scene .scenes article').forEach((card) => {
    const image = card.querySelector('img');
    const title = card.querySelector('h3, p');
    if (!image || !title) return;

    const description = card.querySelector('h3 + p');
    const textElements = [title, ...(description ? [description] : [])];
    const originalColors = textElements.map((element) => getComputedStyle(element).color);
    let animations = [];
    const animate = (active) => {
      const imageTransform = getComputedStyle(image).transform;
      const textStyles = textElements.map((element) => {
        const style = getComputedStyle(element);
        return { transform: style.transform, color: style.color };
      });
      animations.forEach((animation) => animation.cancel());
      animations = [
        image.animate(
          [{ transform: imageTransform }, { transform: active ? 'scale(1.035)' : 'none' }],
          { duration: 300, easing: 'ease-out', fill: 'forwards' }
        ),
        ...textElements.map((element, index) => element.animate(
          [textStyles[index], { transform: active ? 'translateY(-4px)' : 'none', color: active ? '#111' : originalColors[index] }],
          { duration: 300, easing: 'ease-out', fill: 'forwards' }
        ))
      ];
    };

    card.addEventListener('pointerenter', (event) => {
      if (event.pointerType === 'mouse' && !reducedMotion.matches) animate(true);
    });
    card.addEventListener('pointerleave', (event) => {
      if (event.pointerType === 'mouse' && !reducedMotion.matches) animate(false);
    });
    reducedMotion.addEventListener('change', () => {
      if (reducedMotion.matches) animations.forEach((animation) => animation.cancel());
    });
  });
})();
