"""QCY ürün kataloğundaki tüm kulaklık modellerinin kontrol paneli JSON'larını indirir.

Kullanım: python fetch_panels.py <qcy_products.json> <çıktı_klasörü> [lang]
"""
import json
import os
import sys
import time
import urllib.parse
import urllib.request

API = "https://api.watch.qcy.com/product/findControlPanels"


def fetch(model_id: int, lang: str) -> dict:
    body = urllib.parse.urlencode({"modelId": str(model_id), "firmwareVersion": ""}).encode()
    req = urllib.request.Request(API, data=body, method="POST", headers={
        "lang": lang, "country": "TR", "sys_": "android",
        "Content-Type": "application/x-www-form-urlencoded",
    })
    with urllib.request.urlopen(req, timeout=20) as r:
        return json.loads(r.read().decode("utf-8"))


def main():
    products, out = sys.argv[1], sys.argv[2]
    lang = sys.argv[3] if len(sys.argv) > 3 else "tr"
    os.makedirs(out, exist_ok=True)
    cat = json.load(open(products, encoding="utf-8"))
    ids = sorted({e["vendorID"] for e in cat["earphones"]} | {e["vendorID"] for e in cat.get("speaker", [])})
    ok = empty = fail = 0
    for vid in ids:
        dst = os.path.join(out, f"{vid}.json")
        if os.path.exists(dst):
            ok += 1
            continue
        try:
            res = fetch(vid, lang)
            data = res.get("data") or {}
            if not data.get("controlPanel"):
                empty += 1
            with open(dst, "w", encoding="utf-8") as f:
                json.dump(res, f, ensure_ascii=False)
            ok += 1
        except Exception as e:  # ağ hatası: sonra tekrar denenir
            fail += 1
            print(f"{vid}: {e}", flush=True)
        time.sleep(0.3)
    print(f"tamam={ok} panelsiz={empty} hata={fail} toplam={len(ids)}")


if __name__ == "__main__":
    main()
