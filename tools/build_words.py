#!/usr/bin/env python3
"""Adds names, places and hand-picked modern words to the bundled lists.

Usage: tools/build_words.py DATA_DIR
DATA_DIR holds the downloaded sources: count_1w.txt (Peter Norvig), dist.male.first, dist.female.first and dist.all.last
(US Census Bureau, 1990 names), cities15000.txt and countryInfo.txt (GeoNames, CC BY 4.0).

It rewrites, in app/src/main/assets/:
  names.txt       first names, common surnames, cities and countries: lowercase, letters only, byte-sorted. Never "corrected",
                  and only offered as a completion when you start typing with a capital letter.
  dictionary.txt  gains the hand-picked words in tools/extra_words.txt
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
print(f"names: {len(names)}, hand-picked: {len(extra)} ({len(new)} new to the ranking), dictionary: {len(dic)}, ranking: {len(ranked)}")
