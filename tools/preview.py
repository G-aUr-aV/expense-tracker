"""Build an offline gallery from synthetic Android renders. No network or external packages."""
import base64
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
FRAMES = ROOT / "app/build/reports/grove"
FONTS = ROOT / "app/src/main/res/font"
TOUR = ROOT / "docs/postcards"
PLACES = {
    "today": ["Today", "Browse the week and repeat a purchase."],
    "entry": ["Keypad", "Check the budget before saving."],
    "payment": ["Pay with", "Change accounts while keeping the draft amount."],
    "receipt": ["Receipt", "Edit, repeat or refund a purchase."],
    "review": ["Review", "Compare net spending with the previous month."],
    "calendar": ["Calendar", "Open a day and follow a refund to its purchase."],
    "year": ["Year in view", "Jump to another month and keep the active filters."],
    "recap": ["Recap", "See how purchases and refunds add up."],
    "categories": ["Categories", "Open a category to check its entries."],
    "patterns": ["Patterns", "See the busiest weekdays and frequent merchants."],
    "wallet": ["Wallet", "Use an account or inspect its monthly spending."],
    "routines": ["Routines", "Reuse a payment or check an upcoming renewal."],
    "budgets": ["Budgets", "Spot individual limits that need attention."],
    "settings": ["Settings", "Adjust appearance, feedback and privacy."],
    "backup": ["Backup & export", "Choose an encrypted backup or a readable spreadsheet."],
    "cloud": ["Google sync", "Backups and monthly reports are separate opt-ins."],
    "gallery": ["Appearance", "Pair any scene with the display mode you prefer."],
}


def embed(path, mime="image/png"):
    return f"data:{mime};base64," + base64.b64encode(path.read_bytes()).decode("ascii")


def build():
    manifest = FRAMES / "postcards.json"
    if not manifest.is_file():
        raise SystemExit("Run ThemeFlowTest and PostcardTest first to generate native frames.")
    catalog = json.loads(manifest.read_text())
    images = {}
    for key in catalog["editions"]:
        for mode in catalog["modes"]:
            for place in PLACES:
                if place == "gallery":
                    name = f"gallery-{key}-{mode}"
                else:
                    name = f"tour-{key}-{mode}-{place}"
                try:
                    images[f"{key}/{mode}/{place}"] = embed(FRAMES / f"{name}.png")
                except FileNotFoundError:
                    raise SystemExit(f"Missing {name}. Run ThemeFlowTest and PostcardTest first.") from None
    content = {
        **catalog, "places": PLACES, "frames": images,
    }
    fonts = ""
    for weight, name in [(500, "medium"), (700, "bold")]:
        url = embed(FONTS / f"dm_{name}.ttf", "font/ttf")
        fonts += f'@font-face{{font-family:DM;font-weight:{weight};src:url("{url}")}}\n'
    template = (TOUR / "template.html").read_text()
    page = template.replace("/* FONTS */", fonts)
    page = page.replace("/* STYLE */", (TOUR / "style.css").read_text())
    page = page.replace("/* SCRIPT */", (TOUR / "tour.js").read_text())
    page = page.replace("ICON_DATA", embed(ROOT / "docs/screenshots/icon.svg", "image/svg+xml"))
    page = page.replace("TOUR_DATA", json.dumps(content, ensure_ascii=False).replace("<", "\\u003c"))
    license_text = (ROOT / "app/src/main/assets/licenses/DM-Sans-LICENSE.txt").read_text()
    page = page.replace("FONT_LICENSE", license_text)
    target = ROOT / "local-review" / f"Cointrack-{catalog['version']}-preview.html"
    target.parent.mkdir(exist_ok=True)
    target.write_text(page)
    print(f"{target}  ·  {len(images)} frames")


if __name__ == "__main__":
    build()
