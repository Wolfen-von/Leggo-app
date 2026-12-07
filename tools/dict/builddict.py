# Build Leggo's offline Italian dictionary from Apertium data + frequency list.
# Output (in OUT dir): it-meta.json (tags, lemmas with es/en glosses), it-<shard>.txt (form\trank\tanalyses)
import sys, os, json, re, collections, unicodedata, xml.etree.ElementTree as ET
sys.path.insert(0, os.path.dirname(__file__))
from expand import load
D, OUT = sys.argv[1], sys.argv[2]
os.makedirs(OUT, exist_ok=True)
def side(el):
    out=[el.text or ""]
    for c in el:
        if c.tag=="s": out.append("<"+c.get("n")+">")
        elif c.tag=="b": out.append(" ")
        elif c.tag=="g": out.append(side(c))
        out.append(c.tail or "")
    return "".join(out)
def split(a):
    m=re.match(r"([^<]*)(.*)", a); return m.group(1), re.findall(r"<([^>]+)>", m.group(2))
POSMAP={"vbser":"vblex","vbhaver":"vblex","vbmod":"vblex"}
def bidix(path, other_left=True):
    """Return {(ita_lemma,pos): [other,...]} for ita->other direction."""
    root=ET.parse(path).getroot(); prim=collections.defaultdict(list); sec=collections.defaultdict(list)
    for section in root.iter("section"):
        for e in section.findall("e"):
            d=e.get("r") or ""
            p=e.find("p"); i=e.find("i")
            if p is not None: l=side(p.find("l")); r=side(p.find("r"))
            elif i is not None: l=r=side(i)
            else: continue
            o, it = (l, r) if other_left else (r, l)
            only_other_to_ita = (d=="LR") if other_left else (d=="RL")
            ol, ot = split(o); il, itg = split(it)
            if not il or not ol or " " in il: continue
            pos = POSMAP.get(itg[0], itg[0]) if itg else ""
            key=(il.lower(), pos)
            tgt = sec if only_other_to_ita else prim
            if ol not in tgt[key]: tgt[key].append(ol)
    res={}
    for key in set(prim)|set(sec):
        lst=list(prim.get(key,[]))
        for x in sec.get(key,[]):
            if x not in lst: lst.append(x)
        res[key]=lst
    return res
es = bidix(f"{D}/apertium-spa-ita_master_apertium-spa-ita.spa-ita.dix", other_left=True)
en = bidix(f"{D}/eng-ita.dix", other_left=True)
# frequency ranks
rank={}; count={}
for n,line in enumerate(open(f"{D}/it_50k.txt", encoding="utf-8")):
    parts=line.split(" "); w=parts[0].strip().lower()
    if w and w not in rank: rank[w]=n+1; count[w]=int(parts[1]) if len(parts)>1 and parts[1].strip().isdigit() else 0
tags=[]; tagidx={}; lemmas=[]; lemidx={}
forms=collections.defaultdict(list)
SKIP_POS={"np","guio","sent","cm","lpar","rpar","lquest","apos","lquot","quot","rquot","web","percent"}
for sec,l,r,lm in load(f"{D}/apertium-ita_master_apertium-ita.ita.dix"):
    if "<enc>" in r or " " in l or not l: continue
    if sec not in ("main","apostrophes"): continue
    parts=r.split("+")
    enc=[]
    for part in parts:
        lem,tg=split(part.replace("#",""))
        if not tg or tg[0] in SKIP_POS: enc=None; break
        pos=POSMAP.get(tg[0],tg[0])
        lk=(lem.lower(),pos)
        if lk not in lemidx: lemidx[lk]=len(lemmas); lemmas.append([lem, pos])
        ts=".".join(tg)
        if ts not in tagidx: tagidx[ts]=len(tags); tags.append(ts)
        enc.append(f"{lemidx[lk]:x}:{tagidx[ts]:x}")
    if enc is None: continue
    form=unicodedata.normalize("NFC", l.lower())
    a="+".join(enc)
    if a not in forms[form]: forms[form].append(a)
# lemma frequency = sum of the frequencies of all its forms (so "era" -> essere outranks the noun "era")
lsum=collections.Counter()
for f,an in forms.items():
    c=count.get(f,0)
    if not c: continue
    for a in an:
        for part in a.split("+"):
            lsum[int(part.split(":")[0],16)]+=c
lrank={li:i+1 for i,(li,_) in enumerate(lsum.most_common())}
# glosses
for idx,rec in enumerate(lemmas):
    k=(rec[0].lower(),rec[1])
    e1=es.get(k) or []; e2=en.get(k) or []
    rec.append("|".join(e1[:5])); rec.append("|".join(e2[:5])); rec.append(lrank.get(idx, 0))
def shard(f):
    c=unicodedata.normalize("NFD",f)[0]
    return c if "a"<=c<="z" else "_"
shards=collections.defaultdict(list)
for f,an in forms.items():
    shards[shard(f)].append(f"{f}\t{rank.get(f,'')}\t{';'.join(an)}")
total=0
for k,lines in shards.items():
    lines.sort()
    s="\n".join(lines)+"\n"; total+=len(s.encode())
    open(f"{OUT}/it-{k}.txt","w",encoding="utf-8").write(s)
meta={"v":1,"source":"Apertium (apertium-ita, apertium-spa-ita, apertium-eng-ita; GPL) + FrequencyWords it_50k (MIT, OpenSubtitles)","tags":tags,"lemmas":lemmas}
open(f"{OUT}/it-meta.json","w",encoding="utf-8").write(json.dumps(meta,ensure_ascii=False,separators=(",",":")))
# frequency list restricted to analysable words (for quick start)
fl=[w for w,_ in sorted(rank.items(), key=lambda x:x[1]) if w in forms][:20000]
open(f"{OUT}/it-freq.txt","w",encoding="utf-8").write("\n".join(fl)+"\n")
print("forms",len(forms),"lemmas",len(lemmas),"with es",sum(1 for x in lemmas if x[2]),"with en",sum(1 for x in lemmas if x[3]),"tags",len(tags),"bytes",total, "meta", os.path.getsize(f"{OUT}/it-meta.json"))
