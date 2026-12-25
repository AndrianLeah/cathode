// What is on the TV in the first two parts of the page: Cathode's screens, and invented videos.
import { words } from './kit.js';

// A shot is a slow move over one picture. The part that shows is its middle and how much of its width is kept.
const WHOLE = { x: 0.5, y: 0.5, width: 1 };
const part = (x, y, width) => ({ x, y, width });
const shot = (picture, seconds, from = WHOLE, to = from, fade) => ({ picture, seconds, from, to, fade });

/** What the remote goes through, in the order of the names in index.html. */
export const VIDEOS = [
  { shots: [shot('screens/home.webp', 5)] },
  {
    shots: [
      shot('screens/player-seeking.webp', 3),
      shot('photos/aurora-lake.webp', 3.4, WHOLE, part(0.46, 0.42, 0.82), 0.35),
      shot('photos/aurora-lake-dusk.webp', 3.2, part(0.42, 0.5, 0.86), part(0.56, 0.5, 0.86)),
      shot('photos/aurora-lake-shore.webp', 3, part(0.56, 0.42, 0.8), part(0.5, 0.5, 0.98)),
      shot('photos/aurora-lake-peak.webp', 3.4, part(0.5, 0.56, 0.86), part(0.5, 0.44, 0.86)),
      shot('photos/aurora-lake-ice.webp', 3.2, part(0.6, 0.5, 0.82), part(0.46, 0.5, 0.92)),
    ],
  },
  { shots: [shot('photos/night-sky-meteors.webp', 9, part(0.34, 0.5, 0.62), part(0.68, 0.42, 0.62))] },
  {
    shots: [
      shot('screens/player.webp', 2.6),
      shot('photos/beach-noon.webp', 8, part(0.5, 0.5, 0.99), part(0.47, 0.56, 0.78), 0.35),
    ],
  },
  { shots: [shot('photos/synth-studio-live.webp', 9, part(0.4, 0.42, 0.74), part(0.62, 0.6, 0.74))] },
  { shots: [shot('photos/rain-window-live.webp', 10, part(0.36, 0.56, 0.68), part(0.64, 0.46, 0.68))] },
].map((video, i) => ({ ...video, name: words.videos[i] }));

/** The screen for each line of What it does. */
export const SCREENS = ['home', 'subscriptions', 'search', 'accounts'].map((name) => ({
  shots: [shot(`screens/${name}.webp`, 6)],
}));
