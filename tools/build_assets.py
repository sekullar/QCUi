"""Gömülü katalog + panel varlıklarını üretir (uygulama ilk açılışta internetsiz çalışsın diye).

Kullanım: python build_assets.py <qcy_products.json> <panels_klasörü> <assets_klasörü>
Çıktı:
  catalog.json.gz : [{vendorId, title, leftImg, rightImg, boxImg, icon, kind}]
  panels.json.gz  : {vendorId: controlPanel}
"""
import glob
import gzip
import json
import os
import sys


def main():
    products, panels_dir, out = sys.argv[1:4]
    os.makedirs(out, exist_ok=True)
    cat = json.load(open(products, encoding="utf-8"))
    items = []
    for kind in ("earphones", "speaker"):
        for e in cat.get(kind, []):
            items.append({
                "vendorId": e["vendorID"],
                "title": (e.get("title") or "").strip(),
                "leftImg": e.get("leftImg"),
                "rightImg": e.get("rightImg"),
                "boxImg": e.get("boxImg"),
                "icon": e.get("icon"),
                "kind": kind,
            })
    panels = {}
    for f in glob.glob(os.path.join(panels_dir, "*.json")):
        d = json.load(open(f, encoding="utf-8")).get("data") or {}
        if d.get("controlPanel"):
            panels[os.path.basename(f)[:-5]] = d["controlPanel"]
    for name, obj in (("catalog.json.gz", items), ("panels.json.gz", panels)):
        raw = json.dumps(obj, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
        with gzip.open(os.path.join(out, name), "wb", compresslevel=9) as g:
            g.write(raw)
        print(name, len(raw), "->", os.path.getsize(os.path.join(out, name)))
    print("model:", len(items), "panel:", len(panels))


if __name__ == "__main__":
    main()
