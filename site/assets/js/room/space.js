// The room's measures, in metres, as design/landing/room/scene.py models it: x to the right, z up from the floor.
// The visitor stands at the door. Everything is measured where it is seen on the TV's wall from there.

/** Where the visitor's eye is. */
export const EYE = { x: 0, z: 1.44 };

/** How far from the eye things stand. */
export const DISTANCE = { wall: 7, screen: 6.7, sofa: 3.7 };

/** The part of the wall that the room's pictures show. */
export const WALL = { left: -2.45, top: 3.45, width: 5.1, height: 4.1 };

/** The middle of the screen, which is 2 metres wide. */
export const SCREEN = { x: 0.75, z: 0.992, width: 2 };

/** The TV's picture, where it is seen on the wall. */
export const TV = (() => {
  const scale = DISTANCE.wall / DISTANCE.screen;
  const width = SCREEN.width * scale;
  const height = (width * 9) / 16;
  const left = SCREEN.x * scale - width / 2;
  const top = EYE.z + (SCREEN.z - EYE.z) * scale + height / 2;
  return { left, top, width, height };
})();

/** The black border round the picture; the foot holds the standby light. */
export const BORDER = { side: 0.024, foot: 0.034 };
