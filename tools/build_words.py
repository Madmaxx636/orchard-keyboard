#!/usr/bin/env python3
"""Adds names, places and hand-picked modern words to the bundled lists.

Usage: tools/build_words.py DATA_DIR
DATA_DIR holds the downloaded sources: count_1w.txt (Peter Norvig), dist.male.first, dist.female.first and dist.all.last
(US Census Bureau, 1990 names), cities15000.txt and countryInfo.txt (GeoNames, CC BY 4.0).

It rewrites, in app/src/main/assets/:
  names.txt       first names, common surnames, cities and countries: lowercase, letters only, byte-sorted. Never "corrected",
                  and only offered as a completion when you start typing with a capital letter.
  dictionary.txt  gains the hand-picked words in tools/extra_words.txt
  casing.txt      gains (after the "# --- first names" line) the commonest first names with a capital, minus the ordinary
                  words listed in tools/ambiguous_names.txt
  words.txt       the same words are inserted into the frequency ranking, placed by their count in Norvig's list
"""
import re, sys, pathlib

root = pathlib.Path(__file__).resolve().parent.parent
assets = root / "app/src/main/assets"
data = pathlib.Path(sys.argv[1])

def words_in(text):
    return [w for w in re.findall(r"[a-z]+", text.lower())]

def read_lines(p):
    return pathlib.Path(p).read_text(encoding="utf-8", errors="replace").split("\n")

def typo_shields(names, ranked, top=30000):
    """Names that are one slip (a deleted, added, changed or swapped letter) away from a common word with the same first letter. A typo like "alfter" or
    "abong" would otherwise count as a real word and never be corrected, so these are left out of names.txt."""
    common = {w for w in ranked[:top] if len(w) >= 4}
    letters = "abcdefghijklmnopqrstuvwxyz"
    out = set()
    for n in names:
        if len(n) < 4:
            continue
        near = {n[:i] + n[i + 1:] for i in range(len(n))}
        near |= {n[:i] + c + n[i:] for i in range(len(n) + 1) for c in letters}
        near |= {n[:i] + c + n[i + 1:] for i in range(len(n)) for c in letters}
        near |= {n[:i] + n[i + 1] + n[i] + n[i + 2:] for i in range(len(n) - 1)}
        near.discard(n)
        if any(w[0] == n[0] for w in near & common):     # the spell checker only tries words with the same first letter
            out.add(n)
    return out

if sys.argv[1] == "--refilter-names":
    # Re-apply the typo-shield filter to the existing names.txt, without the downloaded sources.
    dic0 = set(w for w in (assets / "dictionary.txt").read_text().split("\n") if w)
    ranked0 = [w for w in (assets / "words.txt").read_text().split("\n") if w]
    cur = [w for w in (assets / "names.txt").read_text().split("\n") if w]
    drop = typo_shields({n for n in cur if n not in dic0}, ranked0)
    (assets / "names.txt").write_text("\n".join(w for w in cur if w not in drop) + "\n", encoding="ascii")
    print(f"names: {len(cur)} -> {len(cur) - len(drop)} (dropped {len(drop)} that are one slip from a common word)")
    sys.exit(0)
# ---- names -------------------------------------------------------------------------------------------------------
names = set()
for f in ("dist.male.first", "dist.female.first"):
    for l in read_lines(data / f):
        if l.strip():
            names.add(l.split()[0].lower())
for l in read_lines(data / "dist.all.last")[:20000]:
    if l.strip():
        names.add(l.split()[0].lower())
for l in read_lines(data / "cities15000.txt"):
    cols = l.split("\t")
    if len(cols) > 2:
        names.update(words_in(cols[2]))          # the plain-ASCII form of the name
for l in read_lines(data / "countryInfo.txt"):
    if l and not l.startswith("#"):
        cols = l.split("\t")
        if len(cols) > 4:
            names.update(words_in(cols[4]))
names = {n for n in names if len(n) >= 3 and n.isascii() and n.isalpha()}
_dic = set(w for w in (assets / "dictionary.txt").read_text().split("\n") if w)
_ranked = [w for w in (assets / "words.txt").read_text().split("\n") if w]
names -= typo_shields({n for n in names if n not in _dic}, _ranked)
(assets / "names.txt").write_text("\n".join(sorted(names)) + "\n", encoding="ascii")

# ---- hand-picked words -------------------------------------------------------------------------------------------
extra = set()
for l in (root / "tools/extra_words.txt").read_text().split("\n"):
    if not l.startswith("#"):
        extra.update(w for w in l.split() if w.isalpha() and w.isascii())

dic = set(w for w in (assets / "dictionary.txt").read_text().split("\n") if w)
dic |= extra
(assets / "dictionary.txt").write_text("\n".join(sorted(dic)) + "\n", encoding="ascii")

counts = {}
for l in read_lines(data / "count_1w.txt"):
    if "\t" in l:
        w, c = l.split("\t")
        counts[w] = int(c)
ranked = [w for w in (assets / "words.txt").read_text().split("\n") if w]
have = set(ranked)
new = sorted((w for w in extra if w not in have), key=lambda w: -counts.get(w, 0))
FLOOR = 1_000_000        # a hand-picked word ranks at least like a word seen this often in Norvig's counts
for w in new:
    c = max(counts.get(w, 0), FLOOR)   # hand-picked words are everyday words, so never rank them below this
    # first index whose word is rarer than w (the list is close to count order, so scan from a bisect estimate)
    lo, hi = 0, len(ranked)
    while lo < hi:
        mid = (lo + hi) // 2
        if counts.get(ranked[mid], 0) >= c:
            lo = mid + 1
        else:
            hi = mid
    ranked.insert(lo, w)
(assets / "words.txt").write_text("\n".join(ranked) + "\n", encoding="ascii")
# ---- common first names, appended to casing.txt ------------------------------------------------------------------
deny = set()
for l in (root / "tools/ambiguous_names.txt").read_text().split("\n"):
    if not l.startswith("#"):
        deny.update(l.split())
first = []
for f, n in (("dist.male.first", 300), ("dist.female.first", 400)):
    first += [l.split()[0].lower() for l in read_lines(data / f)[:n] if l.strip()]
first = [w for w in dict.fromkeys(first) if w not in deny and len(w) >= 3]
casing = (assets / "casing.txt").read_text()
marker = "# --- first names"
casing = casing.split(marker)[0]
hand = {l.split("\t")[0] for l in casing.split("\n") if "\t" in l}
casing += marker + " (generated by tools/build_words.py; edit tools/ambiguous_names.txt instead)\n"
casing += "".join(f"{w}\t{w.capitalize()}\n" for w in sorted(first) if w not in hand)
(assets / "casing.txt").write_text(casing)
# ---- common surnames --------------------------------------------------------------------------------------------
# A surname goes in only if it is a dictionary word (the rest are already capitalised as names that are not ordinary words),
# is not on the ambiguous list, and is not a very common English word (rank under 6000) - except these, which are names first.
ALLOW_COMMON = set("smith johnson williams jones davis wilson anderson jackson harris thompson robinson clark walker wright adams roberts turner campbell parker evans edwards collins stewart rogers morgan murphy cooper hamilton graham foster murray simpson kennedy mills".split())
OIRISH = {"obrien": "O'Brien", "oconnor": "O'Connor", "oneill": "O'Neill", "odonnell": "O'Donnell", "oconnell": "O'Connell", "oleary": "O'Leary", "odell": "O'Dell"}
dic_now = set(w for w in (assets / "dictionary.txt").read_text().split("\n") if w)
rank = {w: i for i, w in enumerate((assets / "words.txt").read_text().split("\n")) if w}
sur = []
for l in read_lines(data / "dist.all.last")[:2000]:
    if not l.strip():
        continue
    w = l.split()[0].lower()
    if len(w) < 3 or w in deny or w not in dic_now:
        continue
    if rank.get(w, 10**9) < 6000 and w not in ALLOW_COMMON:
        continue
    sur.append(w)
def surname_form(w):
    if w in OIRISH:
        return OIRISH[w]
    if w.startswith("mc") and len(w) > 4:
        return "Mc" + w[2:].capitalize()
    return w.capitalize()
first_set = set(first)
casing += "# --- surnames\n"
casing += "".join(f"{w}\t{surname_form(w)}\n" for w in sorted(sur) if w not in hand and w not in first_set)
(assets / "casing.txt").write_text(casing)
print(f"surnames with capitals: {len(sur)}")
print(f"first names with capitals: {len(first)}")
print(f"names: {len(names)}, hand-picked: {len(extra)} ({len(new)} new to the ranking), dictionary: {len(dic)}, ranking: {len(ranked)}")
