"use strict";

const byId = id => document.getElementById(id);
const {version, editions, modes, places, frames} = JSON.parse(byId("data").textContent);
const pages = Object.keys(places);
byId("version").textContent = version;
byId("board").style.setProperty("--columns", Math.min(5, Object.keys(editions).length));
const screenSelect = byId("screen");
const themeSelect = byId("edition");
const dialog = document.querySelector("dialog");
let page = 0;
let mode = Object.keys(modes)[0];

function button(parentId, label, callback) {
  const node = document.createElement("button");
  node.type = "button";
  node.setAttribute("aria-label", label);
  node.addEventListener("click", callback);
  byId(parentId).append(node);
  return node;
}

const modesList = Object.entries(modes).map(([key, label]) => {
  const control = button("modes", label, () => {
    mode = key;
    render();
  });
  control.textContent = label;
  control.dataset.mode = key;
  return control;
});

const steps = pages.map((key, index) => {
  const [name] = places[key];
  screenSelect.add(new Option(name, key));
  const step = button("progress", name, () => goTo(index));
  step.title = name;
  return step;
});

const phones = Object.entries(editions).map(([key, name]) => {
  themeSelect.add(new Option(name, key));
  const phone = button("board", "Enlarge " + name, () => {
    themeSelect.value = key;
    updateViewer();
    dialog.showModal();
    byId("close").focus();
  });
  phone.className = "phone";
  const image = new Image(390, 844);
  const caption = document.createElement("span");
  caption.textContent = name;
  phone.append(image, caption);
  return {key, image};
});

function display(image, key) {
  const place = pages[page];
  image.src = frames[key + "/" + mode + "/" + place];
  image.alt = [editions[key], modes[mode], places[place][0]].join(" · ");
}

function updateViewer() {
  display(byId("full"), themeSelect.value);
  byId("position").textContent = places[pages[page]][0];
}

function render() {
  const key = pages[page];
  const [heading, info] = places[key];
  document.body.dataset.mode = mode;
  byId("heading").textContent = heading;
  byId("info").textContent = info;
  screenSelect.value = key;
  byId("index").textContent = String(page + 1).padStart(2, "0") + " / " + pages.length;
  for (const control of modesList) {
    control.setAttribute("aria-pressed", control.dataset.mode === mode);
  }
  steps.forEach((node, index) => node.setAttribute("aria-pressed", index === page));
  for (const {key, image} of phones) display(image, key);
  if (dialog.open) updateViewer();
}

function goTo(index) {
  page = (index + pages.length) % pages.length;
  render();
}

screenSelect.onchange = () => goTo(screenSelect.selectedIndex);
themeSelect.onchange = updateViewer;
byId("previous").onclick = byId("left").onclick = () => goTo(page - 1);
byId("next").onclick = byId("right").onclick = () => goTo(page + 1);
byId("close").onclick = () => dialog.close();
dialog.addEventListener("click", event => {
  if (event.target === dialog) dialog.close();
});
document.addEventListener("keydown", event => {
  if (event.target.tagName === "SELECT" || event.altKey || event.ctrlKey || event.metaKey) return;
  if (event.key === "ArrowLeft") goTo(page - 1);
  if (event.key === "ArrowRight") goTo(page + 1);
});
render();
