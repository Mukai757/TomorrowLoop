"""Read the project and one Forge probe snapshot, without launching the game.
python -B pack/qa/survival/check.py pack/qa/reference
This inspects native triggers and bounded storage, not FTB graphs or resource budgets.
"""
from pathlib import Path
import argparse
import csv
import json
import re
import sys


root = Path(__file__).resolve().parents[3]
mod = root / "mod/src/main"
rail = root / "pack/parts/railway/src/main"
ut = "underneathtime:"
cli = argparse.ArgumentParser(description=__doc__)
cli.add_argument("snapshot", type=Path)
dump = cli.parse_args().snapshot
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


def read(path):
    return path.read_text(encoding="utf-8-sig")


def first_column(name):
    return {line.split("\t")[0] for line in read(dump / name).splitlines() if line}


def java(base, name):
    return read(next((base / "java").rglob(name + ".java")))


items = first_column("items.txt")
advancements = first_column("advancements.txt")
dimensions = first_column("dimensions.txt")
recipes = []
for row in read(dump / "recipes.tsv").splitlines():
    parts = row.split("\t")
    if len(parts) >= 4 and parts[0].startswith(ut):
        recipes.append((*parts[:4], parts[4].split() if len(parts) > 4 else []))
failures = []


def check(condition, where):
    if not condition:
        failures.append(where)


def item(key, where):
    full = key if ":" in key else ut + key
    check(full in items and full != "minecraft:air", f"{where}  missing item {full}")
    return full


def advancement(key, where):
    check(key in advancements, f"{where}  missing advancement {key}")
    namespace, path = key.split(":")
    base = rail if namespace == "utline" else mod
    doc = json.loads(read(base / f"resources/data/{namespace}/advancements/{path}.json"))
    check("sealed" in doc["criteria"], f"{where}  no sealed criterion {key}")
    if "display" in doc:
        item(doc["display"]["icon"]["item"], key)


def fields(line):
    return next(csv.reader([line[line.index("(") + 1:line.rindex(")")]], skipinitialspace=True))


def count_group(name, rows, expected):
    check(len(rows) == expected, f"{name}  parsed {len(rows)}, expected {expected}. Review source or parser.")


# Bedrock of the economy and material progression. No dimension generation is attempted.
for name in ["minecraft:overworld", "minecraft:the_nether", "minecraft:the_end",
             ut + "world", ut + "world_normal", ut + "world_dev"]:
    check(name in dimensions, "missing dimension " + name)
chronicle = [line.split("|") for line in read(mod / "resources/underneathtime/chronicle.txt").splitlines()
             if line and not line.startswith("#")]
count_group("story", chronicle, 61)
seen = set()
source = "\n".join(read(f) for f in (mod / "java").rglob("*.java"))
story = java(mod, "Story")
native = set(re.findall(r'\bsignal\(\w+,\s*"(\w+)"\)', source))
native.update(re.findall(r'record\("(first_\w+)"\)', source))
if 'signal(p,"city"+w)' in source:
    native.update({"city1", "city2", "city3"})
for path, array, marker in [("Celestial", "KEYS", "KEYS[index]"), ("Eclipses", "FLAGS", "FLAGS[stage]")]:
    text = java(mod, path)
    if "signal(p," + marker + ")" in text:
        raw = re.search(array + r'\s*=\s*\{([^}]+)\}', text).group(1)
        native.update(re.findall(r'"(\w+)"', raw))

# Literal plans, the helper for pulverizing, and all expanded metal substitutions.
plans = []
book = java(mod, "Plans")
kind = java(mod, "Kind")
big = set(re.findall(r'this==(\w+)', re.search(r'boolean large\(\).*', kind).group()))
cap = [tuple(int(n.replace("_", "")) for n in pair)
       for pair in re.findall(r'return large\(\)\?([\d_]+):([\d_]+);', kind)]
count_group("buffer pairs", cap, 2)
metals = re.findall(r'"(\w+)"', re.search(r'for \(String metal:.*', book).group())
for raw in book.split("static {", 1)[1].splitlines():
    line = raw.strip()
    if line.startswith('grind("'):
        a, out, n, mb, fe = fields(line)
        plans.append(["TIME_PULVERIZER", a, 1, "", 0, out, n, 80, mb, fe, 0])
    elif line.startswith("add("):
        for metal in metals if "metal" in line or "base" in line else [None]:
            expanded = line
            if metal:
                expanded = expanded.replace('"+metal+"', metal).replace('"+metal', metal + '"')
                expanded = expanded.replace(",base,", ',"minecraft:' + metal + '_ingot",')
            row = fields(expanded)
            plans.append(row if len(row) == 11 else row + [0])
count_group("machine plans", plans, 73)
known = set()
products = set()
for machine, a, ac, b, bc, out, n, ticks, mb, fe, mode in plans:
    where = machine + " -> " + out
    item(machine.lower(), where)
    item(a, where)
    if int(bc):
        item(b, where)
    products.add(item(out, where))
    check(0 < int(ac) <= 64 and 0 <= int(bc) <= 64 and 0 < int(n) <= 64 and int(ticks) > 0, where)
    check(int(mode) in (range(3) if machine == "REVERSE_FURNACE" else [0]), where + " mode")
    for charge, limits, unit in zip([mb, fe], cap, ["mB", "FE"]):
        check(0 <= int(charge) <= limits[0 if machine in big else 1], where + " over capacity " + unit)
    # Plans.find takes the first match. A prior record without a second ingredient shadows any later one.
    signature = (machine, int(mode), a, b)
    check(signature not in known and (machine, int(mode), a, "") not in known, "overlapping " + where)
    known.add(signature)
    if 'record("work_"+kind.id)' in source:
        native.add("work_" + machine.lower())

rites = [fields(line) for line in java(mod, "Rites").splitlines() if line.strip().startswith('rite("')]
count_group("rites", rites, 20)
observed = set()
for name, aspect, focus, a, b, c, d, cost, out, n in rites:
    for part in [focus, a, b, c, d]:
        item(part, name)
    products.add(item(out, name))
    signature = (focus, *sorted([a, b, c, d]))
    check(signature not in observed, name + " ambiguous altar match")
    observed.add(signature)
    check(int(aspect) in range(3) and 0 < int(n) <= 64 and int(cost) > 0, name)

for chapter, flag, icon, title, hint, seconds, reward, count in chronicle:
    check(flag not in seen, "repeated flag " + flag)
    seen.add(flag)
    check(flag in native or ut + flag in items, "no native source " + flag)
    item(icon, title)
    item(reward, title)
    check(int(seconds) >= 0 and int(count) > 0, title)
    advancement(ut + "story/" + flag, title)
memories = re.findall(r'new Memory\("(\w+)"', story)
challenges = re.findall(r'challenge\(p,d,"(\w+)"', story)
count_group("memories", memories, 20)
count_group("challenges", challenges, 9)
for group, entries in [("memory", memories), ("challenge", challenges)]:
    for name in entries:
        advancement(ut + group + "/" + name, name)

# Ward against stale custom overrides, absent or misspelled parts, and inaccessible chapter items.
crafted = set()
containers = {ut + key for key in re.findall(r'case "(\w+)"->\d+', java(mod, "Relics").split("public static int capacity(", 1)[1].split("private static void activate", 1)[0])}
alerts = []
foreign = set()
for key, kind, out, count, parts in recipes:
    if key.startswith((ut + "chronicle/", ut + "gear/", ut + "line/")) and kind in {"crafting", "create:mechanical_crafting"}:
        crafted.add(item(out, key))
        for part in parts:
            item(part, key)
            if part in containers:
                alerts.append(key + " <- " + part)
        if key.startswith(ut + "chronicle/"):
            foreign.update(part for part in parts if part.startswith("kubejs:"))
check(bool(foreign), "no KubeJS chapter overrides detected")
count_group("time container types", containers, 5)
for _, flag, _, title, *_ in chronicle:
    if flag not in native:
        check(ut + flag in crafted | products, "no item production route listed " + flag + " " + title)

# MMC keeps its own machine table. The vanilla recipe dump alone cannot resolve those jumps.
outside = foreign - crafted - products
origins = {}
for _, kind, out, _, _ in recipes:
    if out in outside:
        origins.setdefault(out, set()).add(kind)
fluids = first_column("fluids.txt")
mmc = root / "pack/parts/machinery/overrides/config/modularmachinery/recipes"
for file in mmc.glob("ut_*.json"):
    process = json.loads(read(file))
    req = process["requirements"]
    direct = {entry.get("item") for entry in req if entry["io-type"] == "output"} & outside
    if not direct:
        continue
    name = process["registryName"]
    item("modularmachinery:" + process["machine"] + "_controller", name)
    for entry in req:
        if "item" in entry:
            item(entry["item"], name)
        if "fluid" in entry:
            check(entry["fluid"] in fluids, name + " missing fluid " + entry["fluid"])
    for output in direct:
        origins.setdefault(output, set()).add("MMC file " + name)
for name in sorted(outside):
    check(name in origins, "missing pack recipe for " + name)


# Freight consumes two different untagged items. Platform requires a fresh component per phase.
orders = [fields(line) for line in java(rail, "Freight").splitlines() if "new Order(" in line]
count_group("orders", orders, 24)
for title, a, ac, b, bc, seconds, hint in orders:
    check(item(a, title) != item(b, title), title + " two debits for the same ingredient")
    check(min(int(ac), int(bc), int(seconds)) > 0, title)
platform = java(rail, "Platform")
phases = [fields(line) for line in platform.splitlines() if "new Phase(" in line]
count_group("phases", phases, 6)
max_fe, max_mb = [int(re.search(rf"\b{label}=(\d+)", platform).group(1)) for label in ["FE_MAX", "M_MAX"]]
for index, (key, title, voice, fe, mb, seconds) in enumerate(phases, start=1):
    component = item("kubejs:line_" + key, title)
    check(component in crafted, title + " no loaded assembly recipe")
    check(0 < int(fe) <= max_fe and 0 < int(mb) <= max_mb and int(seconds) > 0, title + " capacity")
    advancement("utline:line/phase" + str(index), title)
for flag in ["first", "mine", "garden", "orbit", "licensed", "all", "last"]:
    advancement("utline:line/" + flag, flag)
for frame in ["star_inlay", "obsidian_bricks", "brass_casing", "rift_glass", "station_clock"]:
    check(item(frame, "platform") in crafted | products, "platform frame " + frame)
print(f"snapshot {dump.name} | 6 dimensions | {len(seen)} story flags | {len(memories)} memories | {len(challenges)} challenges")
print(f"{len(plans)} plans | {len(rites)} rites | {len(orders)} orders | {len(phases)} station phases")
print("Additional sources for direct journal jumps")
for name, origin in sorted(origins.items()):
    print(" ", name, ", ".join(sorted(origin)))
print("Time container inputs (check charged-item handling in game)")
for entry in alerts:
    print(" ", entry)
for issue in failures:
    print("FAIL", issue)
print("FAIL" if failures else "PASS", len(failures), "blocking static mismatches")
raise SystemExit(int(bool(failures)))
