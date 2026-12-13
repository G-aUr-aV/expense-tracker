const $ = (s) => document.querySelector(s);
const modes = ["grove", "counter", "slip"];
const titles = ["Grove", "Counter", "Slip"];
const lead = [
  "Add from today’s ledger. The total stays in view while the sheet opens.",
  "Start on the keypad. Change category with one tap and save without opening a form.",
  "Open a pinned purchase. Check the amount on the receipt and save it again.",
];
const labels = ["Start", "Entry", "Saved", "All"];
const capture = location.search.includes("capture");
if (capture) document.body.classList.add("capture");
const icon = (name, size = 22) =>
  '<svg aria-hidden="true" width="' +
  size +
  '" height="' +
  size +
  '" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">' +
  icons[name] +
  "</svg>";
function button(content, cls, act, aria = "", more = "") {
  return (
    '<button type="button" class="' +
    cls +
    '" data-act="' +
    act +
    '" ' +
    (aria ? 'aria-label="' + aria + '"' : "") +
    " " +
    more +
    ">" +
    content +
    "</button>"
  );
}
const round = (id, action, aria) => button(icon(id), "round", action, aria);
const group = (s, cls = "group") => '<span class="' + cls + '">' + s + "</span>";
const sum = (n) => "₹" + Number(n).toLocaleString("en-IN", { maximumFractionDigits: 2 });
const num = (n, editing = false) =>
  '<div class="number" ' +
  (String(n).length > 5 ? 'style="font-size:48px;letter-spacing:-2px"' : "") +
  ">" +
  (editing ? "₹" + (n || 0) : sum(n)) +
  (editing ? '<div class="cursor"></div>' : "") +
  "</div>";
const primary = (text, id = "save", disabled = false) =>
  button(icon(id === "save" ? "Check" : "Plus", 24) + text, "save", id, "", disabled ? "disabled" : "");
const pad = () =>
  '<div class="pad">' +
  [1, 2, 3, 4, 5, 6, 7, 8, 9, ".", 0, "back"]
    .map((k) =>
      button(k === "back" ? icon("Delete", 27) : k, "key", "digit-" + k, k === "back" ? "Backspace" : ""),
    )
    .join("") +
  "</div>";
const meta = [
  ["Dining out", "Utensils", "#ffd2a3", "#321a0f"],
  ["Transport", "TrainFront", "#c7deff", "#203656"],
  ["Groceries", "ShoppingBasket", "#c6eacf", "#193c2e"],
  ["Coffee", "Coffee", "#edcbea", "#401c38"],
];
function row(cat, label, value, mode, method = "UPI") {
  const [, glyph, bg, fg] = meta[cat];
  const mark =
    '<span class="mark" style="background:' + bg + ";color:" + fg + '">' + icon(glyph, 21) + "</span>";
  return (
    '<div class="one">' +
    mark +
    '<div class="copy"><span>' +
    label +
    "</span><small>" +
    method +
    "</small></div><b>−" +
    sum(value) +
    "</b></div>"
  );
}
function rows(i, s) {
  let thing = s.title || meta[s.cat][0];
  return (
    '<div class="rows">' +
    (s.step === 2 ? row(s.cat, thing, s.amount, i, s.payment) : "") +
    row(2, "Groceries", 320, i) +
    row(1, "Metro", 60, i, "Card") +
    "</div>"
  );
}
function nav(i) {
  return (
    '<div class="nav">' +
    [
      [i ? "BookOpen" : "House", i ? "Journal" : "Today"],
      ["ChartNoAxesColumn", "Review"],
      ["WalletMinimal", "Budgets"],
    ]
      .map(
        ([name, title], j) =>
          '<div class="way ' + (!j ? "current" : "") + '">' + icon(name, 22) + title + "</div>",
      )
      .join("") +
    button(icon("Plus", 29), "round new", "open", "Add expense") +
    "</div>"
  );
}
function toast(s) {
  return (
    '<div class="toast" role="status">' +
    icon("CircleCheck", 21) +
    "<span>" +
    sum(s.amount) +
    " saved · " +
    s.payment +
    "</span>" +
    button("Undo", "", "undo") +
    "</div>"
  );
}
const brand = (i) =>
  '<div class="brand"><i>Cointrack</i>' +
  group(
    (i ? '<span class="round">' + icon("Search") + "</span>" : "") +
      '<span class="round">' +
      icon("SlidersHorizontal") +
      "</span>",
  ) +
  "</div>";
const total = (s) => 380 + (s.step === 2 ? Number(s.amount) : 0);
const save = (s) =>
  primary(Number(s.amount) ? "Save " + sum(s.amount) : "Save expense", "save", !Number(s.amount));
const field = (text, cls, id) => button(text + icon("ChevronDown", 16), cls, id);
function grove(s) {
  let inside = s.step === 1;
  return (
    '<div class="sky">' +
    brand(0) +
    "<p>Spent today</p>" +
    num(total(s)) +
    "</div>" +
    (inside
      ? '<div class="sheet"><div class="handle"></div><div class="titleline"><i>Add expense</i>' +
        round("X", "close", "Close") +
        "</div>" +
        num(s.amount, true) +
        group(
          field(icon(meta[s.cat][1], 17) + meta[s.cat][0], "pill chosen", "category") +
            field(s.payment, "pill", "method") +
            group("Today" + icon("ChevronDown", 16), "pill"),
        ) +
        '<div class="minor">' +
        icon("Plus", 17) +
        "Add details</div>" +
        pad() +
        save(s) +
        "</div>"
      : '<div class="daybook"><div class="titleline"><i>Sunday</i><span>13 December</span></div>' +
        rows(0, s) +
        button(
          group(icon("Repeat2", 19) + "Repeat lunch") + group("₹240" + icon("ChevronRight", 17)),
          "apart shortcut",
          "repeat",
        ) +
        '<div class="month">' +
        icon("CalendarDays", 19) +
        "December spending <b>" +
        sum(8620 + (s.step === 2 ? Number(s.amount) : 0)) +
        "</b>" +
        icon("ChevronRight", 17) +
        '</div><div class="bottom">' +
        (s.step === 2 ? toast(s) : "") +
        "</div></div>" +
        nav(0))
  );
}
function counter(s) {
  const header =
    '<div class="brand">' +
    group('<span class="dot"></span>Cointrack') +
    group("Today " + sum(total(s)) + icon("History", 19), "history pill") +
    "</div>";
  if (s.step === 2)
    return (
      header +
      '<div class="posted"><div class="tag">SPENT TODAY</div>' +
      num(total(s)) +
      toast(s) +
      "<h4>Sunday, 13 December</h4>" +
      rows(1, s) +
      '<div class="bottom"></div>' +
      primary("New expense", "open") +
      "</div>"
    );
  return (
    header +
    '<div class="switcher"><span class="active">Expense</span><span>Income</span></div>' +
    num(s.amount, true) +
    '<div class="minor">' +
    group("Today" + icon("ChevronDown", 16)) +
    '<span class="sep"></span>' +
    field(s.payment, "group", "method") +
    '<span class="sep"></span>' +
    group(icon("Plus", 16) + "Note") +
    "</div>" +
    '<div class="catrow">' +
    meta
      .slice(0, 3)
      .map(([title, id], j) =>
        button(
          group(icon(id, 25), "round") + title,
          "",
          "cat-" + j,
          "",
          'aria-pressed="' + (j === s.cat) + '"',
        ),
      )
      .join("") +
    button(group(icon("Ellipsis", 26), "round") + "More", "", "more") +
    '</div><div class="deck">' +
    pad() +
    save(s) +
    "</div>"
  );
}
const pins = [
  ["Lunch", 240, 0],
  ["Metro", 60, 1],
  ["Coffee", 120, 3],
];
function slip(s) {
  const exp = s.step === 1;
  return (
    brand(2) +
    '<div class="dateblock"><i>Sunday</i><span>13 Dec</span></div><div class="spent">' +
    sum(total(s)) +
    ' spent</div><div class="pinned">' +
    icon("Pin", 19) +
    'Pinned<div class="rule"></div></div><div class="pins">' +
    pins
      .map(([title, n], j) =>
        button(
          title + " <b>" + sum(n) + "</b>",
          "pin",
          "pin-" + j,
          "",
          'aria-pressed="' + (exp && title === s.title) + '"',
        ),
      )
      .join("") +
    "</div>" +
    (exp
      ? '<div class="ticket"><div class="titleline"><span class="tag">' +
        (s.title ? "REPEAT EXPENSE" : "NEW EXPENSE") +
        "</span>" +
        round("X", "close", "Close") +
        "</div>" +
        '<div class="purchase apart"><i>' +
        (s.title || "Expense") +
        "</i>" +
        button(sum(s.amount) + icon("Pencil", 19), "group", "price", "Edit amount") +
        "</div>" +
        '<div class="line">Category' +
        button(meta[s.cat][0] + icon("ChevronRight", 16), "group", "category") +
        "</div>" +
        '<div class="line">Payment' +
        button(s.payment + icon("ChevronRight", 16), "group", "method") +
        "</div>" +
        save(s) +
        '<div class="teeth"></div></div>'
      : '<i class="sub">Today’s entries</i>') +
    rows(2, s) +
    '<div class="bottom">' +
    (s.step === 2 ? toast(s) : "") +
    "</div>" +
    nav(2)
  );
}
const design = [grove, counter, slip];
const state = (i, step) => ({
  step,
  cat: 0,
  amount: step ? "240" : "",
  payment: "UPI",
  title: i === 2 && step ? "Lunch" : "",
});
const controls = $("#switch");
function paint(node, i, s) {
  node.innerHTML = design[i](s);
  node.s = s;
  node.dataset.phase = s.step;
  node.querySelectorAll("[data-act]").forEach((b) => (b.onclick = () => change(node, i, s, b.dataset.act)));
}
function change(node, i, s, a) {
  if (a === "save" && Number(s.amount)) s.step = 2;
  if (a === "undo" || a === "close") s = state(i, 0);
  if (a === "open") {
    s = state(i, 0);
    s.step = 1;
    if (i === 2) s.edit = "price";
  }
  if (a === "repeat") {
    s = state(i, 1);
    s.title = "Lunch";
  }
  if (a === "category" || a === "more") s.edit = "category";
  if (a === "price") s.edit = "price";
  if (a === "method") s.edit = "payment";
  if (a.startsWith("cat-")) s.cat = +a.slice(4);
  if (a.startsWith("pin-")) {
    const [title, n, c] = pins[+a.slice(4)];
    s = state(i, 1);
    s.cat = c;
    s.amount = String(n);
    s.title = title;
  }
  if (a.startsWith("digit-")) {
    let k = a.slice(6),
      v = k === "back" ? s.amount.slice(0, -1) : s.amount + k;
    if (/^\d{0,6}(\.\d{0,2})?$/.test(v)) s.amount = v.replace(/^0+(?=\d)/, "").replace(/^\./, "0.");
    s.step = 1;
  }
  if (s.edit) {
    const key = s.edit;
    delete s.edit;
    const panel = document.createElement("dialog");
    panel.className = "picker";
    node.append(panel);
    panel.innerHTML =
      '<form method="dialog"><h3>' +
      (key === "price" ? "Amount in INR" : key === "payment" ? "Payment method" : "Category") +
      "</h3>" +
      (key === "price"
        ? '<input aria-label="Amount" required type="number" min="0.01" step="0.01" max="999999.99" value="' +
          s.amount +
          '"><button value="apply">Apply</button>'
        : (key === "payment" ? ["UPI", "Cash", "Card"] : meta.slice(0, 3).map((m) => m[0]))
            .map((v, j) => '<button value="' + (key === "payment" ? v : j) + '">' + v + "</button>")
            .join("")) +
      '<button formnovalidate value="cancel">Cancel</button></form>';
    panel.onclose = () => {
      const v = panel.returnValue;
      if (v && v !== "cancel") {
        if (key === "price") s.amount = String(Number(panel.querySelector("input").value));
        else if (key === "payment") s.payment = v;
        else s.cat = +v;
      }
      paint(node, i, s);
    };
    panel.showModal();
    return;
  }
  paint(node, i, s);
  if (a === "save" || a === "undo" || a === "open" || a.startsWith("pin-")) {
    const dest = node.querySelector(
      a === "save"
        ? '[data-act="undo"]'
        : a === "undo"
          ? "button"
          : '[data-act="save"]:enabled, [data-act="digit-1"]',
    );
    dest?.focus({ preventScroll: true });
  } else node.querySelector('[data-act="' + a + '"]')?.focus({ preventScroll: true });
}
function render(view) {
  controls.innerHTML = labels
    .map((s, i) => button(s, "", String(i), "", 'aria-pressed="' + (view === i) + '"'))
    .join("");
  controls.querySelectorAll("button").forEach((b) => (b.onclick = () => render(+b.dataset.act)));
  $("#views").replaceChildren();
  for (let step of view === 3 ? [1, 0, 2] : [view]) {
    const el = document.createElement("section");
    el.className = "stage" + (view !== 3 ? " live" : "");
    el.innerHTML =
      (view === 3
        ? "<h3>" +
          [
            "Start &nbsp; / &nbsp; After setup",
            "Entry &nbsp; / &nbsp; Ready to save",
            "Saved &nbsp; / &nbsp; Undo is one tap away",
          ][step] +
          "</h3>"
        : "") + '<div class="trio"></div>';
    modes.forEach((m, i) => {
      const f = document.createElement("article");
      f.className = "phone " + m;
      f.setAttribute("aria-label", titles[i] + " · " + labels[step]);
      paint(f, i, state(i, step));
      const sample = document.createElement("div");
      sample.className = "sample";
      sample.dataset.name = titles[i];
      sample.append(f);
      el.querySelector(".trio").append(sample);
    });
    $("#views").append(el);
  }
}
$("#labels").innerHTML = titles
  .map((name, i) => "<div><h2><span>0" + (i + 1) + "</span>" + name + "</h2><p>" + lead[i] + "</p></div>")
  .join("");
$("#stops").innerHTML = [
  ["First use", "Check the suggested currency or restore a backup. Skip sign-in."],
  ["Record", "Add, repeat or edit a purchase. Log income or a linked refund."],
  ["Review", "Filter by date, merchant or category. Mark a purchase worth it or reconsider it."],
  ["Budgets", "Set monthly limits by category. Keep past budgets intact."],
  ["Data", "Export an Excel sheet, save an encrypted backup or opt in to Drive."],
]
  .map(([h, p]) => "<div><h4>" + h + "</h4><p>" + p + "</p></div>")
  .join("");
$("#notes").innerHTML = [
  [
    "Grove · 5 taps with defaults",
    "Tap +, type 240 and save. The sheet recedes and the new row appears below the updated total.",
  ],
  [
    "Counter · 4 taps with defaults",
    "Type 240 and save. The amount becomes a row in today’s list. The full ledger takes an extra tap to reach.",
  ],
  [
    "Slip · 2 taps with a pin",
    "Tap Lunch and save. The receipt folds into the journal. A new purchase still needs an amount and category.",
  ],
]
  .map(([h, p]) => "<div><strong>" + h + "</strong>" + p + "</div>")
  .join("");
render(capture ? 3 : 1);
