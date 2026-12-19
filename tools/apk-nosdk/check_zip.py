"""Checks that a built APK is a plain (non-zip64) zip that older Android installers open.

    python3 -I check_zip.py app.apk [entry expected_size]

Android 10 and 11 (libziparchive in system/core) refuse a zip of more than
0xffffffff bytes and read no zip64 records, so an APK that carries the Gemma
model must stay under 4 GiB and use plain 32-bit sizes. With an entry name
and size, that entry must also be stored (method 0), have that size, and its
data must start on a 4096-byte boundary (zipalign -p), so the installer
copies it out as is. Reads only the end of the file and the central directory.
"""
import os
import struct
import sys

EOCD = 0x06054B50
ZIP64_LOCATOR = 0x07064B50
CDH = 0x02014B50
LFH = 0x04034B50
MAX32 = 0xFFFFFFFF


def fail(msg):
    print("check_zip: " + msg, file=sys.stderr)
    sys.exit(1)


def main(argv):
    if len(argv) not in (2, 4):
        fail("usage: check_zip.py app.apk [entry expected_size]")
    path = argv[1]
    want = argv[2] if len(argv) == 4 else None
    want_size = int(argv[3]) if want else None
    size = os.path.getsize(path)
    if size > MAX32:
        fail("%s is %d bytes; Android 10/11 open no zip over %d bytes" % (path, size, MAX32))
    with open(path, "rb") as f:
        tail_len = min(size, 22 + 0xFFFF)
        f.seek(size - tail_len)
        tail = f.read(tail_len)
        at = tail.rfind(struct.pack("<I", EOCD))
        if at < 0:
            fail("no end-of-central-directory record")
        (_, disk, cd_disk, n_here, n_total, cd_size, cd_off, _) = struct.unpack("<IHHHHIIH", tail[at:at + 22])
        if at >= 20 and struct.unpack("<I", tail[at - 20:at - 16])[0] == ZIP64_LOCATOR:
            fail("zip64 end record found (older Android can't read it)")
        if 0xFFFF in (disk, cd_disk, n_here, n_total) or MAX32 in (cd_size, cd_off):
            fail("zip64 markers in the end record")
        f.seek(cd_off)
        cd = f.read(cd_size)
        pos = 0
        found = None
        for _ in range(n_total):
            if struct.unpack("<I", cd[pos:pos + 4])[0] != CDH:
                fail("bad central directory at entry offset %d" % pos)
            (method, crc, csize, usize, nlen, elen, clen, lho) = struct.unpack("<H4xIIIHHH8xI", cd[pos + 10:pos + 46])
            name = cd[pos + 46:pos + 46 + nlen].decode("utf-8", "replace")
            if MAX32 in (csize, usize, lho):
                fail("zip64 size or offset marker on %s" % name)
            if name == want:
                found = (method, csize, usize, lho)
            pos += 46 + nlen + elen + clen
        if want is None:
            print("check_zip: %s, %d bytes, %d entries, plain zip" % (path, size, n_total))
            return
        if found is None:
            fail("%s not in the APK" % want)
        method, csize, usize, lho = found
        if method != 0:
            fail("%s is compressed (method %d); it must be stored" % (want, method))
        if usize != want_size or csize != want_size:
            fail("%s holds %d bytes, expected %d" % (want, usize, want_size))
        f.seek(lho)
        lfh = f.read(30)
        if struct.unpack("<I", lfh[:4])[0] != LFH:
            fail("bad local header for %s" % want)
        nlen, elen = struct.unpack("<HH", lfh[26:30])
        data = lho + 30 + nlen + elen
        if data % 4096:
            fail("%s data starts at %d, not on a 4096-byte boundary" % (want, data))
        if data + usize > cd_off:
            fail("%s runs past the central directory" % want)
        print("check_zip: %s, %d bytes, %d entries, plain zip; %s stored, %d bytes at offset %d (4096-aligned)"
              % (path, size, n_total, want, usize, data))


if __name__ == "__main__":
    main(sys.argv)
