// MV3 service worker. M01: registers and does nothing else.
// TODO(M05): commands, context menu, message router and save flow.

chrome.runtime.onInstalled.addListener(() => {
  console.info("Recipi extension installed", chrome.runtime.getManifest().version);
});

export {};
