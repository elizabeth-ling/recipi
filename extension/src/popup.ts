// Popup. M01: shows the wordmark and version.
// TODO(M05): connect / save states.

const versionElement = document.getElementById("version");
if (versionElement) {
  versionElement.textContent = chrome.runtime.getManifest().version;
}

export {};
