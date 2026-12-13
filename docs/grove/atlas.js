(() => {
  const root = document.querySelector("#atlas");
  if (location.search.includes("export")) {
    document.body.classList.add("exporting");
    root.classList.add("fixed");
  }
  const I = icon;
  const sample = (step, amount = "240") =>
    grove({ step, amount, cat: 0, payment: "UPI" })
      .replace("Add expense</i>", "Add expense</i>" + I("ChevronDown", 17))
      .replace(
        'class="titleline"><i>Add expense</i>',
        'class="titleline"><i style="margin-right:8px">Add expense</i>',
      )
      .replace('class="round" data-act="close"', 'style="margin-left:auto" class="round" data-act="close"');
  const wrap = (cls, s) => '<div class="' + cls + '">' + s + "</div>";
  const apart = (s, t) => wrap("apart", s + t);
  const top = (text, right = "") => apart(wrap("headline", "<i>" + text + "</i>"), I(right || "X"));
  const title = (t) => '<i class="title">' + t + "</i>";
  const info = (t) => wrap("info", t);
  const hint = (t) => wrap("caption", t);
  const surface = (t) => wrap("surface", t);
  const money = (t) => wrap("metric", t);
  const more = (t, glyph = "Plus") => wrap("bubble", I(glyph, 19) + t);
  const foot = (t) => wrap("bottom", t);
  const done = (t, g = "Check") => wrap("save", I(g) + t);
  const head = (t) => wrap("fine muted", t);
  const fieldBox = (t, v) => wrap("input", "<label>" + t + "</label>" + v);
  const toggle = (b) => wrap(b ? "on" : "off", "<u></u>");
  const segment = (labels, index = 0) =>
    wrap(
      "segment",
      labels
        .split("|")
        .map((s, i) => '<span class="' + (i == index ? "selected" : "") + '">' + s + "</span>")
        .join(""),
    );
  const menu = (id, t, sub = "", last = I("ChevronRight", 18)) =>
    wrap("opt", (id ? I(id, 21) : "") + wrap("name", t + (sub ? "<small>" + sub + "</small>" : "")) + last);
  const page = (s, index = -1) =>
    wrap("inset", s) +
    (index < 0
      ? ""
      : nav(0)
          .replace("way current", "way ")
          .replace(
            '<div class="way ">' + I(["House", "ChartNoAxesColumn", "WalletMinimal"][index]),
            '<div class="way current">' + I(["House", "ChartNoAxesColumn", "WalletMinimal"][index]),
          ));
  const modal = (behind, t, s) =>
    behind + wrap("faded", "") + wrap("modal", wrap("handle", "") + apart(title(t), I("X")) + s);
  const month = apart(
    group(I("ChevronLeft", 19) + "<b>December 2026</b>" + I("ChevronDown", 16)),
    I("ChevronRight", 19),
  );
  meta.push(
    ["Shopping", "ShoppingBag", "#eed1f7", "#492455"],
    ["Bills", "Lightbulb", "#ffdfa2", "#533815"],
    ["Health", "HeartPulse", "#ffcdc5", "#5e221e"],
    ["Leisure", "Clapperboard", "#d2ccff", "#352869"],
    ["Other", "CircleEllipsis", "#dbdfcf", "#243c28"],
  );
  const badge = (i) =>
    '<div class="mark" style="color:' +
    meta[i][3] +
    ";background:" +
    meta[i][2] +
    '">' +
    I(meta[i][1]) +
    "</div>";
  const grid = wrap(
    "matrix",
    meta.map(([s], i) => wrap("tile" + (i ? "" : " active"), badge(i) + s)).join(""),
  );
  const empty = (ico, t, desc) => wrap("empty", wrap("mark", I(ico, 32)) + title(t) + info(desc));
  const cover = wrap("art", "<i>Cointrack</i>");
  const pick = surface(menu("Coins", "Indian rupee", "INR · ₹"));
  const welcome =
    cover +
    page(
      '<i class="large">What did you<br>spend today?</i>' +
        info("Keep a private record on this device. Start by choosing your currency.") +
        pick +
        hint("Your currency stays the same once you start recording.") +
        foot(done("Get started", "ArrowRight") + more("Restore a backup", "FolderOpen")),
    );
  const first =
    sample(0).split('<div class="rows">')[0] +
    empty("Sprout", "A fresh start", "Your first expense will appear here.") +
    done("Add first expense", "Plus") +
    "</div>" +
    nav(0);
  const choices = modal(sample(1), "Category · ₹240", grid + more("New category"));
  const methods = modal(
    sample(1),
    "Payment method",
    surface(
      menu("Smartphone", "UPI", "", I("Check")) +
        menu("CreditCard", "Card", "", "") +
        menu("Banknote", "Cash", "", "") +
        menu("Landmark", "Bank transfer", "", ""),
    ),
  );
  const dates = modal(
    sample(1),
    "When did you pay?",
    month +
      wrap(
        "calendar",
        ["M", "T", "W", "T", "F", "S", "S", "", ...Array.from({ length: 31 }, (_, i) => i + 1)]
          .map(
            (n, i) =>
              '<span class="' + (i < 7 || n > 13 ? "muted" : n === 13 ? "sel" : "") + '">' + n + "</span>",
          )
          .join(""),
      ) +
      done("Today, 13 December"),
  );
  const details = modal(
    sample(1),
    "Add details",
    fieldBox("Merchant", "Indian Coffee House") +
      fieldBox("Note", "Lunch with friends") +
      menu("Pin", "Pin this purchase", "Repeat it from Today", toggle(true)) +
      done("Use details"),
  );
  const income = sample(1, "5000")
    .replace("Add expense", "Add income")
    .replace("Dining out", "Salary")
    .replace(I("Utensils", 17), I("BriefcaseBusiness", 17))
    .replace("UPI", "Bank");
  const detail = page(
    top("Expense", "Pencil") +
      wrap("summary", badge(0) + "Dining out") +
      money("−₹240") +
      info("Sunday, 13 December 2026 · UPI") +
      surface(
        menu("Store", "Indian Coffee House", "Lunch with friends", "") +
          menu("Pin", "Pin for next time", "", toggle(true)),
      ) +
      title("Was it worth it?") +
      segment("Worth it|Unsure|Skip next time") +
      more("Repeat expense", "Repeat2") +
      surface(menu("Undo2", "Record a refund") + menu("Trash2", "Delete expense")),
  );
  const refund = (bad = false) =>
    page(
      top("Refund") +
        surface(menu("Utensils", "Dining out", "13 Dec 2026 · UPI", "₹240")) +
        hint("Refunds reduce this category’s spending.") +
        money(bad ? "₹260" : "₹60") +
        (bad ? wrap("warn", "Enter ₹240 or less for this expense.") : info("₹180 left after this refund")) +
        apart(group(I("CalendarDays", 19) + "Today"), I("ChevronDown")) +
        pad() +
        (bad ? '<div class="save" style="opacity:0.5">Save refund</div>' : done("Save refund")),
    );
  const bars = wrap(
    "lineplot",
    [24, 46, 12, 71, 34, 50, 22, 88, 45, 73, 28, 63, 39]
      .map((n) => '<span style="height:' + n + '%"></span>')
      .join(""),
  );
  const spend = surface(
    apart("<b>Spent so far</b>", hint("1–13 Dec")) +
      money("₹8,860") +
      bars +
      apart(hint("1 Dec"), hint("13 Dec")),
  );
  const records =
    row(0, "Dining out", 240, 0, "Today · UPI") +
    row(2, "Groceries", 320, 0, "Today · UPI") +
    row(1, "Metro", 60, 0, "Today · Card") +
    row(3, "Blue Tokai", 180, 0, "12 Dec · UPI") +
    row(4, "Bookshop", 520, 0, "11 Dec · Card");
  const cats = [
    [2, "Groceries", 3420, 8],
    [0, "Dining out", 2160, 9],
    [1, "Transport", 1520, 12],
    [4, "Shopping", 1040, 2],
    [3, "Coffee", 720, 4],
  ];
  const rollup = (list) =>
    list
      .map(([i, name, n, c]) => row(i, name, n, 0, c + " entries · " + Math.round(n / 88.6) + "%"))
      .join("");
  const review = (i) =>
    page(
      top("Review", "Search") +
        month +
        spend +
        segment("Entries|Categories|Merchants", i) +
        wrap(
          "rows",
          i === 0
            ? records
            : i === 1
              ? rollup(cats)
              : rollup([
                  [2, "Local market", 3420, 8],
                  [0, "Indian Coffee House", 2160, 9],
                  [1, "Metro", 1520, 12],
                  [4, "Bookshop", 1040, 2],
                  [3, "Blue Tokai", 720, 4],
                ]),
        ),
      1,
    );
  const drill = page(
    top("Dining out", "ListFilter") +
      month +
      surface(apart(badge(0), hint("9 purchases")) + money("₹2,160") + info("24% of December spending")) +
      title("Indian Coffee House") +
      wrap("rows", [13, 12, 11, 9, 8, 7].map((d) => row(0, "Lunch", 240, 0, d + " Dec · UPI")).join("")),
  );
  const search = page(
    top("Search") +
      surface(apart(group(I("Search", 19) + "Metro"), I("X", 18))) +
      apart(hint("December 2026"), I("ListFilter")) +
      title("12 results") +
      wrap(
        "rows",
        [13, 10, 8, 7, 5, 4, 3]
          .map((d) => row(1, "Metro", d === 13 ? 60 : 120, 0, d + " Dec · Card"))
          .join(""),
      ),
  );
  const bar = (a, b, c) =>
    wrap("meter", '<div style="width:' + Math.min((a / b) * 100, 100) + "%;background:" + c + '"></div>');
  const budget = (i, a, b) =>
    wrap(
      "tally",
      apart(group(badge(i) + "<b>" + meta[i][0] + "</b>"), "<b>" + sum(a) + "</b>") +
        bar(a, b, a > b ? "var(--alert)" : "var(--accent)") +
        apart(
          hint("Limit " + sum(b)),
          wrap(a > b ? "warn" : "ink", sum(Math.abs(b - a)) + (a > b ? " over" : " left")),
        ),
    );
  const limits = page(
    top("Budgets", "CirclePlus") +
      month +
      surface(
        hint("Left in budgeted categories") +
          money("₹2,900") +
          bar(7100, 10000, "var(--accent)") +
          apart(hint("₹7,100 of ₹10,000"), hint("71% used")),
      ) +
      wrap("rows", budget(2, 3420, 5000) + budget(0, 2160, 2000) + budget(1, 1520, 3000)) +
      more("Add a budget"),
    2,
  );
  const edit = modal(
    limits,
    "Dining out",
    fieldBox("Monthly limit", "₹2,500") +
      segment("From December|From January", 1) +
      info("December keeps its ₹2,000 limit. The new amount applies from January until you change it.") +
      done("Save limit"),
  );
  const settings = page(
    top("Settings") +
      head("Everyday use") +
      surface(
        menu("Palette", "Appearance", "Night · Follow system off") +
          menu("Zap", "Open on keypad", "Skip Today on launch", toggle(true)) +
          menu("Vibrate", "Keypad feedback", "", toggle(true)) +
          menu("EyeOff", "Hide amounts on launch", "", toggle(false)),
      ) +
      head("Ledger") +
      surface(
        menu("Tags", "Categories", "9 expense categories") +
          menu("Coins", "Currency", "Indian rupee · INR", I("LockKeyhole", 18)) +
          menu("FolderLock", "Backup & export", "On this device"),
      ) +
      foot(hint("Cointrack   ·   Grove")),
  );
  const themes = page(
    top("Appearance") +
      wrap(
        "minis",
        wrap("day", wrap("postcard", "") + "Daylight") + wrap("", wrap("postcard", "") + "Night"),
      ) +
      segment("System|Daylight|Night", 2) +
      surface(
        menu("Feather", "Reduce motion", "Use instant transitions", toggle(false)) +
          menu("Sparkles", "Animate totals", "Show changes as you save", toggle(true)),
      ) +
      title("Preview") +
      surface(hint("Spent today") + money("₹620") + row(0, "Dining out", 240, 0)) +
      foot(done("Apply appearance")),
  );
  const data = page(
    top("Backup & export") +
      info("Your ledger lives on this device. Save a copy before moving to another phone.") +
      head("Encrypted copy") +
      surface(
        menu("FileLock2", "Create backup", "Protect it with a password") +
          menu("FolderOpen", "Restore backup", "Review before replacing your ledger"),
      ) +
      head("Spreadsheets") +
      surface(
        menu("FileSpreadsheet", "Export one month", "Excel workbook · unencrypted") +
          menu("CloudUpload", "Monthly copy to Drive", "Off"),
      ) +
      foot(hint("Last backup saved on 10 December 2026.")),
  );
  let count = 0;
  function chapter(heading, desc, items) {
    root.insertAdjacentHTML(
      "beforeend",
      "<section><span>0" +
        (count / 4 + 1) +
        " &nbsp; / &nbsp; " +
        heading.toUpperCase() +
        "</span><h2>" +
        desc +
        "</h2>" +
        wrap(
          "deck",
          items
            .map(
              ([name, content, day]) =>
                "<figure><figcaption><b>" +
                String(++count).padStart(2, "0") +
                "</b>" +
                name +
                '</figcaption><article inert aria-label="' +
                name +
                '" class="phone grove' +
                (day ? " day" : "") +
                '">' +
                content +
                "</article></figure>",
            )
            .join(""),
        ) +
        "</section>",
    );
  }
  chapter("Today", "One hand, five taps", [
    ["Before lunch", sample(0)],
    ["Add expense", sample(1, "")],
    ["Ready to save", sample(1)],
    ["Saved with undo", sample(2)],
  ]);
  chapter("Daylight", "From the first launch to a familiar purchase", [
    ["Choose a currency", welcome, true],
    ["First expense", first, true],
    ["Returning user", sample(0), true],
    ["Repeat lunch", sample(1).replace("Add expense", "Repeat lunch"), true],
  ]);
  chapter("Adjust a draft", "Change the details without retyping the amount", [
    ["Change category", choices],
    ["Payment method", methods],
    ["Choose date", dates, true],
    ["Note and pin", details, true],
  ]);
  chapter("Journal", "Keep the original purchase connected", [
    ["Income", income, true],
    ["Purchase and reflection", detail, true],
    ["Partial refund", refund()],
    ["Above the original amount", refund(true)],
  ]);
  chapter("Review", "Follow a total back to a receipt", [
    ["Entries", review(0)],
    ["Categories", review(1), true],
    ["Merchants", review(2)],
    ["Dining out", drill, true],
  ]);
  chapter("Find and correct", "Leave a clear way back", [
    ["Search history", search, true],
    ["Edit amount", sample(1, "280").replace("Add expense", "Edit expense").replace("₹380", "₹620")],
    [
      "Delete confirmation",
      modal(
        detail,
        "Delete this expense?",
        info("Dining out · ₹240 · 13 December") +
          info("Today’s spending will drop to ₹380. You can undo this right after deleting.") +
          done("Delete expense", "Trash2") +
          more("Keep expense", "X"),
      ),
      true,
    ],
    [
      "Write failed",
      sample(1)
        .replace(
          I("Plus", 17) + "Add details",
          '<span class="warn">Couldn’t save. Your draft is here.</span>',
        )
        .replace("Save ₹240", "Retry save"),
    ],
  ]);
  chapter("Budgets", "Let a new limit start next month", [
    [
      "No budgets",
      page(
        top("Budgets", "CirclePlus") +
          month +
          empty(
            "PiggyBank",
            "Set your first limit",
            "Choose one category and a monthly amount. Change it at any time.",
          ) +
          more("Add a budget"),
        2,
      ),
      true,
    ],
    ["Progress and overage", limits],
    ["Change a limit", edit],
    [
      "Review the overage",
      page(
        top("Dining out", "Pencil") +
          month +
          surface(budget(0, 2160, 2000)) +
          info("From January, your limit is ₹2,500.") +
          title("December purchases") +
          wrap("rows", [13, 12, 11, 9, 8].map((d) => row(0, "Lunch", 240, 0, d + " Dec · UPI")).join("")),
      ),
      true,
    ],
  ]);
  chapter("Personalise", "Choose how the ledger opens", [
    ["Settings", settings],
    ["Appearance", themes],
    [
      "Manage categories",
      page(
        top("Categories", "CirclePlus") +
          wrap(
            "rows",
            meta
              .map(([t], i) => apart(group(badge(i) + t), I("Pencil", 18)))
              .join('<div style="height:15px"></div>'),
          ) +
          foot(more("New category")),
      ),
      true,
    ],
    [
      "Custom category",
      modal(
        settings,
        "New category",
        fieldBox("Name", "Books") +
          wrap(
            "matrix",
            ["Book", "Store", "Plane", "ShoppingBag", "Heart", "Fuel"]
              .map((id, i) => wrap("tile" + (!i ? " active" : ""), I(id)))
              .join(""),
          ) +
          done("Create category"),
      ),
      true,
    ],
  ]);
  chapter("Local data", "Protect a copy and inspect it before restoring", [
    ["Backup and export", data],
    [
      "Create a backup",
      modal(
        data,
        "Create backup",
        info("Keep the password somewhere safe. You’ll need it to restore this file.") +
          fieldBox("Password", "••••••••••••") +
          fieldBox("Confirm password", "••••••••••••") +
          done("Choose file location", "FolderOpen"),
      ),
    ],
    [
      "Restore preview",
      modal(
        data,
        "Restore this backup?",
        surface(menu("FileLock2", "10 December 2026", "INR · 183 entries · 3 budgets", "")) +
          info(
            "Restoring replaces your current entries and settings. Changes after 10 December will be lost.",
          ) +
          more("Back up current ledger", "Download") +
          done("Replace ledger", "RotateCcw"),
      ),
      true,
    ],
    [
      "Monthly export",
      modal(
        data,
        "Export spreadsheet",
        month +
          info(
            "This workbook includes amounts, categories, payment methods, merchants and notes. Anyone with the file can read it.",
          ) +
          done("Save Excel file", "FileSpreadsheet"),
      ),
      true,
    ],
  ]);
  chapter("Optional cloud copy", "Make the destination and every failure visible", [
    [
      "Before connecting",
      modal(
        data,
        "Monthly copy to Drive",
        info(
          "An unencrypted Excel file with your entries and notes will be saved to your Google Drive. Anyone with access to the file can read it.",
        ) +
          info("Disconnecting stops new copies. Existing files stay in Drive.") +
          done("Choose Google account", "CloudUpload") +
          more("Stay offline", "X"),
      ),
      true,
    ],
    [
      "Waiting",
      modal(
        data,
        "Waiting for Wi-Fi",
        info("December’s workbook is ready. Your entries are safe on this device.") +
          done("Upload now", "Upload") +
          more("Disconnect", "CloudOff"),
      ),
    ],
    [
      "Failed upload",
      modal(
        data,
        "Copy failed",
        info("Drive is out of space. Free up storage and try again. Your local ledger is unchanged.") +
          done("Retry copy", "RotateCcw") +
          more("Disconnect", "CloudOff"),
      ),
    ],
    [
      "Connected",
      modal(
        data,
        "Saved to Drive",
        surface(menu("CloudCheck", "December 2026.xlsx", "Today · 6:30 pm", "")) +
          info("The next copy runs on 1 January over Wi-Fi.") +
          more("Disconnect", "CloudOff"),
      ),
      true,
    ],
  ]);
})();
