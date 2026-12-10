"""btsnoop HCI log -> ATT trafik dökümü (QCY protokol analizi için).

Kullanım: python snoop_att.py <btsnoop_hci.log> [--since HH:MM]
Yalnızca ATT (L2CAP CID 0x0004) paketlerini gösterir; QCY çerçevelerini (FF len TLV...) çözer.
"""
import struct
import sys
import datetime

ATT_OPS = {
    0x02: "MTU_REQ", 0x03: "MTU_RSP", 0x0A: "READ_REQ", 0x0B: "READ_RSP",
    0x12: "WRITE_REQ", 0x13: "WRITE_RSP", 0x52: "WRITE_CMD", 0x1B: "NOTIFY",
    0x1D: "INDICATE", 0x01: "ERROR", 0x08: "RD_TYPE_REQ", 0x09: "RD_TYPE_RSP",
    0x10: "RD_GRP_REQ", 0x11: "RD_GRP_RSP", 0x04: "FIND_INFO_REQ", 0x05: "FIND_INFO_RSP",
}
EPOCH_DELTA = 0x00DCDDB30F2F8000  # btsnoop epoch (0 AD) -> unix, mikro saniye


def qcy_decode(b: bytes) -> str:
    if len(b) < 2 or b[0] != 0xFF or b[1] + 2 != len(b):
        return ""
    out, i = [], 2
    while i + 1 < len(b):
        cid, ln = b[i], b[i + 1]
        out.append(f"[{cid}:{b[i + 2:i + 2 + ln].hex()}]")
        i += 2 + ln
    return " QCY " + " ".join(out)


def main():
    path = sys.argv[1]
    since = None
    if "--since" in sys.argv:
        since = sys.argv[sys.argv.index("--since") + 1]
    data = open(path, "rb").read()
    assert data[:8] == b"btsnoop\0", "btsnoop değil"
    off = 16
    frag = {}
    while off + 24 <= len(data):
        olen, ilen, flags, _drops, ts = struct.unpack(">IIIIq", data[off:off + 24])
        pkt = data[off + 24:off + 24 + ilen]
        off += 24 + ilen
        if not pkt or pkt[0] != 0x02 or len(pkt) < 5:
            continue
        hdl, alen = struct.unpack("<HH", pkt[1:5])
        pb = (hdl >> 12) & 0x3
        hdl &= 0x0FFF
        body = pkt[5:5 + alen]
        rx = flags & 1
        key = (hdl, rx)
        if pb == 0x1:  # devam parçası
            if key in frag:
                frag[key] += body
                body = frag[key]
            else:
                continue
        else:
            frag[key] = body
        if len(body) < 4:
            continue
        l2len, cid = struct.unpack("<HH", body[:4])
        if len(body) - 4 < l2len:
            continue  # parça bekleniyor
        frag.pop(key, None)
        if cid != 0x0004:
            continue
        att = body[4:4 + l2len]
        op = att[0]
        t = datetime.datetime.fromtimestamp((ts - EPOCH_DELTA) / 1e6)
        tstr = t.strftime("%H:%M:%S.%f")[:-3]
        if since and tstr[:5] < since:
            continue
        name = ATT_OPS.get(op, f"OP_{op:02x}")
        d = "<-" if rx else "->"
        if op in (0x12, 0x52, 0x1B, 0x1D, 0x0A):
            h = struct.unpack("<H", att[1:3])[0]
            val = att[3:]
            print(f"{tstr} {d} acl{hdl:03x} {name:9} h=0x{h:04x} {val.hex()}{qcy_decode(val)}")
        else:
            print(f"{tstr} {d} acl{hdl:03x} {name:9} {att[1:].hex()}")


if __name__ == "__main__":
    main()
