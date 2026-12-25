// The film: what it shows and when, in seconds from its start. Its words, with their times, are in index.html.

export const LENGTH = 35.5;

/** Where the chapters start; their names are in index.html. */
export const CHAPTERS = [0, 5.1, 15, 26.9];
export const COVERS = [
  'photos/aurora-lake-dusk-card.webp',
  'photos/aurora-lake-shore-card.webp',
  'photos/aurora-lake-peak-card.webp',
  'photos/aurora-lake-ice-card.webp',
];

/** The part that viewers marked. Skip appears a moment into it, and a moment later presses itself. */
export const MARKED = { from: 18, to: 23.5, offered: 18.8, pressed: 22.1 };

/** The comments stand beside the video, and then the live chat does. After `last` the film leaves them no room. */
export const BESIDE = { from: 5.45, to: 14.7, chat: 10.25, last: 31.3 };

/** At the end the picture closes as an old TV does, and only black is left. */
export const CLOSING = 32.45;

/** The remote's three presses: the camera answers left and right, and the play button answers OK. */
export const PRESSES = { left: 0.4, right: 1.4, ok: 2.4 };

/** What a visitor with reduced motion sees before pressing play. */
export const POSTER = 3.5;

const move = (from, to) => ({ from, to });

/**
 * The shots. `sky` is how far down the picture its sky ends and `drift` how much the northern lights move; the camera
 * goes from one middle and zoom ([x, y, zoom]) to another.
 */
export const SHOTS = [
  {
    from: 0,
    to: 5.1,
    picture: 'photos/aurora-lake-dusk.webp',
    sky: 0.56,
    drift: 1,
    camera: move([0.48, 0.5, 1.3], [0.5, 0.5, 1.22]),
    pressed: true,
  },
  {
    from: 5.1,
    to: 15,
    picture: 'photos/aurora-lake-shore.webp',
    sky: 0.53,
    drift: 0.8,
    camera: move([0.5, 0.5, 1.05], [0.56, 0.5, 1.16]),
  },
  {
    from: 15,
    to: 18,
    picture: 'photos/aurora-lake-peak.webp',
    sky: 0.8,
    drift: 1.2,
    camera: move([0.52, 0.52, 1.02], [0.56, 0.5, 1.12]),
  },
  {
    // the marked part, cut as quickly as they are: three jumps, each `closer` by so much a second
    from: 18,
    to: 23.5,
    picture: 'photos/sourdough.webp',
    sky: 0,
    drift: 0,
    jumps: [
      { until: 1.25, at: [0.5, 0.5, 1], closer: 0.02 },
      { until: 2.6, at: [0.63, 0.52, 1.36], closer: 0.02 },
      { until: Infinity, at: [0.5, 0.5, 1], closer: 0.015 },
    ],
  },
  {
    from: 23.5,
    to: 26.9,
    picture: 'photos/aurora-lake-peak.webp',
    sky: 0.8,
    drift: 1.2,
    camera: move([0.6, 0.4, 1.3], [0.62, 0.4, 1.22]),
  },
  {
    from: 26.9,
    to: LENGTH,
    picture: 'photos/aurora-lake-ice.webp',
    sky: 0.57,
    drift: 1,
    camera: move([0.44, 0.5, 1.16], [0.5, 0.5, 1.04]),
  },
];

export const shotAt = (time) => SHOTS.findLast((shot) => time >= shot.from) ?? SHOTS[0];
export const chapterAt = (time) => Math.max(0, CHAPTERS.findLastIndex((start) => time >= start));

/** Seconds as the player writes them: 1:05. */
export const clock = (time) => `${Math.floor(time / 60)}:${String(Math.floor(time % 60)).padStart(2, '0')}`;
