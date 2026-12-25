// How finely the live room is drawn: coarser on a device that falls behind, until pictures of it are better.

const FRAMES = 40; // are judged together
const LATE = 27; // milliseconds: a device whose frames take longer falls behind
const HOPELESS = 45; // the same, for the coarsest room
const LONGEST = 100; // a hidden tab or a laptop that slept is one slow frame, not a slow device
const FASTER = 0.9; // of the time a frame took before

/** `densities` are the pixels drawn for each of the window's, finer to coarser. */
export function createPace(densities) {
  let step = 0;
  let late = LATE;
  let finest = 0; // how long a frame took when the first step was too much
  let frames = 0;
  let spent = 0;

  const pace = {
    density: densities[0],
    tooSlow: false,
    /** Takes how long a frame took, in milliseconds. Returns true when the room is to be drawn in another way. */
    count(milliseconds) {
      spent += Math.min(milliseconds, LONGEST);
      if (++frames < FRAMES) return false;
      const mean = spent / frames;
      frames = spent = 0;
      if (mean <= late || pace.tooSlow) return false;

      if (step < densities.length - 1) {
        if (!step) finest = mean;
        step++;
      } else if (mean > HOPELESS) {
        pace.tooSlow = true;
      } else if (mean > finest * FASTER) {
        // drawing less changed nothing: it is the screen that shows so few frames, or the browser, to save power
        step = 0;
        late = mean * 1.25;
      } else {
        return false;
      }
      pace.density = densities[step];
      return true;
    },
  };
  return pace;
}
