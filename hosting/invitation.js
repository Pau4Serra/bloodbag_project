const match = /^\/i\/([A-Za-z0-9_-]{22})\/?$/.exec(window.location.pathname);
if (match) {
  const field = document.querySelector("#code");
  field.value = match[1];
  field.addEventListener("focus", () => field.select());
  if (window.location.hostname === "bloodbag-project.web.app") {
    const openApp = document.querySelector("#open-app");
    openApp.href = `intent://invite/i/${match[1]}#Intent;scheme=bloodbag;package=cat.tecnocampus.bloodbag;end`;
    openApp.hidden = false;
  }
  document.querySelector("#invitation").hidden = false;
  document.querySelector("#invalid").hidden = true;
}
