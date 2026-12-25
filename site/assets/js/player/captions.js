// The film's captions. Their words and times are in index.html; here each word comes in at its time, on one black shape
// that grows with them.
import { find, findAll } from '../kit.js';
import { outlineOf } from './outline.js';

const SVG = 'http://www.w3.org/2000/svg';

function createBox() {
  const svg = document.createElementNS(SVG, 'svg');
  svg.setAttribute('class', 'box');
  svg.setAttribute('aria-hidden', 'true');
  svg.append(document.createElementNS(SVG, 'path'));
  return svg;
}

const numbers = (list = '') => list.split(' ').filter(Boolean).map(Number);

/** One text of a caption: its lines, on a wide and on a tall screen, the times of its words, and its second sentence. */
function readText(element) {
  const { words, sub, narrow } = element.dataset;
  return {
    element,
    wide: findAll('.line', element).map((line) => line.textContent.trim()),
    narrow: narrow.split('|'),
    times: numbers(words),
    sub: find('.sub', element),
    subFrom: sub ? Number(sub) : Infinity,
    words: [],
    shown: -1,
  };
}

/** Writes a text's lines, each word in a box of its own so that it can move. */
function write(text, isTall) {
  const lines = (isTall ? text.narrow : text.wide).flatMap((line) => {
    const row = document.createElement('span');
    row.className = 'line';
    row.append(...line.split(' ').flatMap((word) => {
      const outer = document.createElement('span');
      outer.className = 'word';
      const inner = document.createElement('span');
      inner.textContent = word;
      outer.append(inner);
      return [outer, ' '];
    }));
    return [row, ' '];
  });
  findAll('.line', text.element).forEach((line) => line.remove());
  text.element.prepend(...lines);
  text.words = findAll('.word', text.element);
  text.shown = -1;
}

/** Reads once where every word stands, so that the outline of any number of them costs nothing later. */
function place(text) {
  const origin = text.element.getBoundingClientRect();
  const boxOf = (element) => {
    const { left, right, top, bottom } = element.getBoundingClientRect();
    return { left: left - origin.left, right: right - origin.left, top: top - origin.top, bottom: bottom - origin.top };
  };
  text.radius = parseFloat(getComputedStyle(text.element).fontSize) * 0.1;
  text.lines = findAll('.line', text.element).map((line) => ({
    ...boxOf(line),
    words: findAll('.word', line).map((word) => ({ word, ...boxOf(word) })),
  }));
  text.subBox = text.sub && tight(text.sub, boxOf(text.sub), origin);
}

/** A sentence's box, no wider than its longest line. */
function tight(element, box, origin) {
  const range = document.createRange();
  range.selectNodeContents(element);
  const lines = [...range.getClientRects()];
  if (!lines.length) return box;
  const { paddingLeft, paddingRight } = getComputedStyle(element);
  const left = Math.min(...lines.map((line) => line.left)) - origin.left - parseFloat(paddingLeft);
  const right = Math.max(...lines.map((line) => line.right)) - origin.left + parseFloat(paddingRight);
  return { ...box, left: Math.max(box.left, left), right: Math.min(box.right, right) };
}

/** The outline round the words that are said, and the second sentence when it is. */
function outline(text, withSub) {
  const boxes = text.lines.flatMap((line) => {
    const last = line.words.findLast(({ word }) => word.classList.contains('on'));
    return last ? [{ left: line.words[0].left, right: last.right, top: line.top, bottom: line.bottom }] : [];
  });
  if (withSub && text.subBox) boxes.push(text.subBox);
  return outlineOf(boxes, text.radius);
}

export function createCaptions(root) {
  const cues = findAll('.cue', root).map((element) => {
    const languages = findAll('.saying', element);
    const box = createBox();
    element.prepend(box);
    return {
      element,
      box,
      from: Number(element.dataset.from),
      to: Number(element.dataset.to),
      texts: (languages.length ? languages : [element]).map(readText),
      starts: languages.map((language) => Number(language.dataset.from)),
      language: -1,
      on: false,
    };
  });
  let written = null;

  function measure(isTall) {
    if (written !== isTall) {
      written = isTall;
      for (const cue of cues) {
        cue.texts.forEach((text) => write(text, isTall));
        // the box stays under the words
        cue.element.prepend(cue.box);
      }
    }
    for (const cue of cues) {
      cue.texts.forEach(place);
      cue.texts.forEach((text) => { text.shown = -1; });
      cue.language = -1;
    }
  }

  function hush(cue) {
    cue.language = -1;
    for (const text of cue.texts) {
      if (text.shown <= 0) continue;
      text.shown = -1;
      text.words.forEach((word) => word.classList.remove('on'));
      text.sub?.classList.remove('on');
    }
  }

  /** A caption that is said in one language after another, each at once and whole. */
  function translate(cue, time) {
    const now = cue.starts.findLastIndex((start) => time >= start);
    if (now < 0 || now === cue.language) return;
    cue.language = now;
    cue.texts.forEach((text, i) => {
      text.element.classList.toggle('on', i === now);
      text.words.forEach((word) => word.classList.add('on'));
    });
    const text = cue.texts[now];
    const [own, whole] = [text.element, cue.element].map((element) => element.getBoundingClientRect());
    cue.box.firstChild.setAttribute('d', outline(text, false));
    cue.box.style.transform = `translate(${own.left - whole.left}px, ${own.top - whole.top}px)`;
  }

  function say(cue, time) {
    const [text] = cue.texts;
    const withSub = time >= text.subFrom;
    const shown = text.times.filter((at) => time >= at).length + (withSub ? 1 : 0);
    if (shown === text.shown) return;
    text.shown = shown;
    text.words.forEach((word, i) => word.classList.toggle('on', time >= (text.times[i] ?? cue.from)));
    text.sub?.classList.toggle('on', withSub);
    cue.box.firstChild.setAttribute('d', outline(text, withSub));
  }

  function show(time) {
    for (const cue of cues) {
      const on = time >= cue.from && time < cue.to;
      if (on !== cue.on) {
        cue.on = on;
        cue.element.classList.toggle('now', on);
      }
      if (!on) hush(cue);
      else if (cue.starts.length) translate(cue, time);
      else say(cue, time);
    }
  }

  return { measure, show };
}
