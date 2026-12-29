import { chromium } from '@playwright/test';

// The headless shell can be installed without the full Chromium executable.
export async function launchBrowser() {
  try {
    return await chromium.launch();
  } catch (error) {
    if (error.message.includes("Executable doesn't exist at")) return null;
    throw error;
  }
}
