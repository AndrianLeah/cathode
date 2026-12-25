// A browser that can't run the page gets it as one without scripts does: the words, two pictures and the downloads.
// main.js imports this before anything else, so that what is thrown here stops the rest.
const runs = CSS.supports('width', '1cqw') && 'roundRect' in CanvasRenderingContext2D.prototype && 'findLast' in [];

if (!runs) {
  for (const element of document.querySelectorAll('noscript')) element.outerHTML = element.textContent;
  throw new Error('This browser is too old for the room: the page shows what it shows without scripts.');
}
