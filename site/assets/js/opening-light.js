// Written by design/opening/light.py with the rest of the opening: change it there, not here.

/** The screen these numbers are for, and how far the lights' pictures reach past it on every side. */
export const WIDTH = 1920;
export const HEIGHT = 1080;
export const PAD = 320;

/**
 * The opening's lights. The rays of each come from `x`, `y`, outside the screen. Its sharp side leaves from there at
 * `side` degrees, with the dark beside it, on the side the beam turns to: by `turn` degrees as the opening leaves.
 */
export const BEAMS = [
  { picture: 'opening/steep.webp', x: 353.5, y: -220.32, side: 90, turn: 58.07 },
  { picture: 'opening/flat.webp', x: 1824.57, y: 1191, side: -150, turn: 62 },
  { picture: 'opening/rising.webp', x: -192.1, y: 1053.32, side: -30, turn: 37.91 },
];
/** What is lit where the beams cross. */
export const CROSS = 'opening/cross.webp';
/** The play and the name, and where they stand. */
export const MARK = { picture: 'opening/mark.svg', x: 352, y: 340, width: 1170, height: 400 };
