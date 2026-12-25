// What a screenshot shows, read with the browser's own canvas.

/**
 * Runs `read(windows, extra)` in the page with pictures of its window, one canvas for each. It is sent as text, so it
 * can use nothing from outside.
 */
async function readPictures(page, pictures, read, extra) {
  return page.evaluate(`(async () => {
    const windows = await Promise.all(${JSON.stringify(pictures.map((picture) => picture.toString('base64')))}
      .map(async (picture) => {
        const answer = await fetch('data:image/png;base64,' + picture);
        const bitmap = await createImageBitmap(await answer.blob());
        const context = new OffscreenCanvas(bitmap.width, bitmap.height).getContext('2d', { willReadFrequently: true });
        context.drawImage(bitmap, 0, 0);
        return context;
      }));
    return (${read})(windows, ${JSON.stringify(extra)});
  })()`);
}

const picture = (page, options) => page.screenshot({ scale: 'css', ...options });

/** The mean colour of each box of the window, as red, green and blue from 0 to 1. */
export async function coloursOf(page, ...boxes) {
  return readPictures(page, [await picture(page)], ([shown], parts) => parts.map(({ x, y, width, height }) => {
    const pixels = shown.getImageData(x, y, width, height).data;
    const sum = [0, 0, 0];
    pixels.forEach((value, i) => { if (i % 4 < 3) sum[i % 4] += value; });
    return sum.map((value) => value / (pixels.length / 4) / 255);
  }), boxes);
}

/**
 * Every text that shows in the window: its words, its colour as the browser draws it, the boxes of its lines, and how
 * far it has to stand out: 3 to 1 for large letters, 4.5 to 1 for the rest.
 */
function visibleTexts() {
  const context = new OffscreenCanvas(1, 1).getContext('2d', { willReadFrequently: true });
  const bytesOf = (colour) => {
    context.clearRect(0, 0, 1, 1);
    context.fillStyle = colour;
    context.fillRect(0, 0, 1, 1);
    return [...context.getImageData(0, 0, 1, 1).data];
  };
  const texts = [];
  const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
  while (walker.nextNode()) {
    const node = walker.currentNode;
    const element = node.parentElement;
    if (!node.data.trim() || element.closest('.for-readers, script, noscript')) continue;
    if (!element.checkVisibility({ opacityProperty: true, visibilityProperty: true })) continue;
    const range = document.createRange();
    range.selectNodeContents(node);
    const lines = [...range.getClientRects()].flatMap((line) => {
      const [left, top] = [Math.max(0, line.left), Math.max(0, line.top)];
      const [right, bottom] = [Math.min(innerWidth, line.right), Math.min(innerHeight, line.bottom)];
      return right - left > 2 && bottom - top > 2 ? [{ x: left, y: top, width: right - left, height: bottom - top }] : [];
    });
    if (!lines.length) continue;
    const { color, fontSize, fontWeight } = getComputedStyle(element);
    const [red, green, blue, alpha] = bytesOf(color);
    let opacity = alpha / 255;
    for (let e = element; e; e = e.parentElement) opacity *= Number(getComputedStyle(e).opacity);
    const large = parseFloat(fontSize) >= (fontWeight >= 700 ? 18.66 : 24);
    texts.push({ text: node.data.trim(), colour: [red, green, blue], opacity, lines, needed: large ? 3 : 4.5 });
  }
  return texts;
}

/** How far each text stands out from what is behind it, once the twentieth where it does least is left out. */
function contrastOf([shown], texts) {
  const light = (value) => (value <= 10.31475 ? value / 3294.6 : ((value / 255 + 0.055) / 1.055) ** 2.4);
  const luminance = (r, g, b) => 0.2126 * light(r) + 0.7152 * light(g) + 0.0722 * light(b);
  return texts.map(({ text, colour, opacity, lines, needed }) => {
    const ratios = lines.flatMap((line) => {
      const pixels = shown.getImageData(line.x, line.y, line.width, line.height).data;
      const found = [];
      for (let i = 0; i < pixels.length; i += 4) {
        const back = [pixels[i], pixels[i + 1], pixels[i + 2]];
        const front = colour.map((value, c) => value * opacity + back[c] * (1 - opacity));
        const [a, b] = [luminance(...front), luminance(...back)];
        found.push((Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05));
      }
      return found;
    }).sort((a, b) => a - b);
    return { text, needed, contrast: Math.round(ratios[Math.floor(ratios.length * 0.05)] * 100) / 100 };
  });
}

/** The contrast of every text in the window with what is really behind it, and the one it needs. */
export async function contrasts(page) {
  const texts = await page.evaluate(visibleTexts);
  // the same window without its words
  const hidden = await page.addStyleTag({
    content: '* { -webkit-text-fill-color: transparent !important; text-decoration-color: transparent !important; }',
  });
  const found = await readPictures(page, [await picture(page)], contrastOf, texts);
  await hidden.evaluate((style) => style.remove());
  return found;
}

/** How many pixels in and round what has the focus look different without it. */
export async function pixelsOfFocus(page) {
  const element = await page.locator(':focus').elementHandle();
  const { x, y, width, height } = await element.boundingBox();
  const [left, top] = [Math.max(0, x - 12), Math.max(0, y - 12)];
  const clip = { x: left, y: top, width: x + width + 12 - left, height: y + height + 12 - top };
  const focused = await picture(page, { clip });
  await element.evaluate((e) => e.blur());
  const without = await picture(page, { clip });
  await element.evaluate((e) => e.focus());
  return readPictures(page, [focused, without], (windows) => {
    const [a, b] = windows.map((shown) => shown.getImageData(0, 0, shown.canvas.width, shown.canvas.height).data);
    let different = 0;
    for (let i = 0; i < a.length; i += 4) {
      if ([0, 1, 2].some((c) => Math.abs(a[i + c] - b[i + c]) > 60)) different++;
    }
    return different;
  });
}
