# Minimal lttoolbox .dix expander: surface form -> analyses (analysis direction only)
import sys, xml.etree.ElementTree as ET, functools, collections
def side(el):
    """Return text with <tag> for an <l>/<r>/<i> element."""
    out = [el.text or ""]
    for c in el:
        if c.tag == "s": out.append("<" + c.get("n") + ">")
        elif c.tag == "b": out.append(" ")
        elif c.tag == "j": out.append("+")
        elif c.tag == "g": out.append("#" + side(c))
        elif c.tag == "a": pass
        out.append(c.tail or "")
    return "".join(out)
def load(path):
    root = ET.parse(path).getroot()
    pardefs = {p.get("n"): p for p in root.iter("pardef")}
    @functools.lru_cache(None)
    def expand_par(name):
        res = []
        for e in pardefs[name].findall("e"):
            if e.get("r") == "RL": continue
            res.extend(expand_entry(e))
        return tuple(res)
    def expand_entry(e):
        acc = [("", "")]
        for it in e:
            if it.tag == "p":
                l, r = side(it.find("l")), side(it.find("r"))
                acc = [(a + l, b + r) for a, b in acc]
            elif it.tag == "i":
                t = side(it); acc = [(a + t, b + t) for a, b in acc]
            elif it.tag == "par":
                sub = expand_par(it.get("n"))
                acc = [(a + l, b + r) for a, b in acc for l, r in sub]
            elif it.tag == "re":
                return []
            if len(acc) > 20000: acc = acc[:20000]
        return acc
    sections = [s for s in root.iter("section")]
    for s in sections:
        for e in s.findall("e"):
            if e.get("r") == "RL": continue
            for l, r in expand_entry(e):
                yield s.get("id"), l, r, e.get("lm") or ""
if __name__ == "__main__":
    cnt = collections.Counter(); n = 0
    with open(sys.argv[2], "w") as f:
        for sec, l, r, lm in load(sys.argv[1]):
            n += 1; cnt[sec] += 1
            f.write(f"{l}\t{r}\n")
    print(n, cnt)
