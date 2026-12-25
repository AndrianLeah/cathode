// The page's tests use it as a visitor would, in the Chrome that is installed (GitHub's machines have one too).
//
//   npm test                                builds the page, then tests it
//   npx playwright test                     tests build/site as it is
//   SITE_DIR=../../site npx playwright test   tests another copy of the page
//   SOFTWARE=1 npx playwright test          without the graphics card, as on GitHub
//
// PORT changes the port, for two runs at the same time.
import { defineConfig } from '@playwright/test';

const PORT = Number(process.env.PORT ?? 4186);
const CI = Boolean(process.env.CI);

export default defineConfig({
  testDir: '.',
  fullyParallel: true,
  workers: 2, // each is a whole Chrome that draws all the time: more of them can take a computer down
  forbidOnly: CI,
  retries: CI ? 1 : 0,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: CI ? [['list'], ['github']] : 'list',
  use: {
    baseURL: `http://127.0.0.1:${PORT}/cathode/`,
    channel: 'chrome',
    locale: 'en-US',
    viewport: { width: 1440, height: 900 },
    trace: 'on-first-retry',
    launchOptions: {
      args: [
        '--force-color-profile=srgb',
        '--enable-unsafe-swiftshader', // the live room can be drawn on a machine without a graphics card
        ...(process.env.SOFTWARE ? ['--use-angle=swiftshader'] : []),
      ],
      // a scroll bar takes room, and Playwright would hide the sideways scroll that only it brings
      ignoreDefaultArgs: ['--hide-scrollbars'],
    },
  },
  webServer: {
    command: `node serve.mjs ${PORT}`,
    url: `http://127.0.0.1:${PORT}/cathode/`,
    reuseExistingServer: false,
  },
});
