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
