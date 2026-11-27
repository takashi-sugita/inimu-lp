'use strict';

const motionPreference = window.matchMedia('(prefers-reduced-motion: reduce)');
if ('IntersectionObserver' in window && Element.prototype.animate && !motionPreference.matches) {
  const observer = new IntersectionObserver((entries) => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue;
      observer.unobserve(entry.target);
      if (motionPreference.matches) continue;

      for (const child of entry.target.children) {
        if (entry.target.id === 'reservation' && child.tagName === 'H2') continue;
        child.animate(
          [{ opacity: 0, transform: 'translateY(20px)' }, { opacity: 1, transform: 'translateY(0)' }],
          { duration: 600, easing: 'ease-out' }
        );
      }
    }
  }, { threshold: 0, rootMargin: '0px 0px -40px 0px' });

  document.querySelectorAll('main section.section').forEach((section) => observer.observe(section));

  const heading = document.querySelector('#reservation h2');
  if (heading) {
    const subtitle = heading.nextElementSibling;
    const text = heading.textContent;
    const animatedText = document.createElement('span');
    animatedText.setAttribute('aria-hidden', 'true');
    heading.setAttribute('aria-label', text);
    for (const node of heading.childNodes) {
      if (node.nodeType === Node.TEXT_NODE) {
        for (const character of node.textContent) {
          const span = document.createElement('span');
          span.textContent = character;
          animatedText.appendChild(span);
        }
      } else if (node.nodeName === 'BR') {
        animatedText.appendChild(node.cloneNode());
      }
    }
    heading.replaceChildren(animatedText);
    let headingAnimations = [];
    const headingObserver = new IntersectionObserver((entries) => {
      headingAnimations.forEach((animation) => animation.cancel());
      headingAnimations = [];
      if (!entries[0].isIntersecting) return;
      if (motionPreference.matches) return;
      headingAnimations = [...animatedText.querySelectorAll('span')].map((character, index) =>
        character.animate([{ opacity: 0 }, { opacity: 1 }], {
          duration: 800,
          delay: index * 120,
          easing: 'ease-out',
          fill: 'backwards'
        })
      );
      Promise.all(headingAnimations.map((animation) => animation.finished)).then(() => {
        if (!subtitle || motionPreference.matches) return;
        const glow = subtitle.animate(
          [
            { textShadow: '0 0 0 transparent' },
            { textShadow: '0 0 8px rgba(255,255,255,.95), 0 0 20px rgba(255,255,255,.55)', offset: 0.45 },
            { textShadow: '0 0 0 transparent' }
          ],
          { duration: 1000, easing: 'ease-in-out' }
        );
        headingAnimations.push(glow);
        return glow.finished.then(() => {
          const button = heading.parentElement.querySelector('.cta');
          if (!button || motionPreference.matches) return;
          headingAnimations.push(button.animate(
            [
              { boxShadow: '0 0 0 rgba(255,255,255,0)' },
              { boxShadow: '0 0 18px 5px rgba(255,255,255,.7)', offset: 0.45 },
              { boxShadow: '0 0 0 rgba(255,255,255,0)' }
            ],
            { duration: 1000, easing: 'ease-in-out' }
          ));
        });
      }).catch(() => {});
    }, { threshold: 0 });
    headingObserver.observe(heading);
  }
}
