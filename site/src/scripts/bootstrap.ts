import { observe } from '../contracts/preferences.ts';

let controller: AbortController;
function start() {
  controller = new AbortController();
  observe(controller.signal);
}
start();
addEventListener('pagehide', () => controller.abort());
addEventListener('pageshow', event => { if (event.persisted) start(); });
