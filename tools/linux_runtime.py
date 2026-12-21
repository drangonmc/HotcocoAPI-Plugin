"""Build-time only. Select the two Linux servers and their private libraries.

No native program is run on the build machine. The output contains only
regular files. Do not unpack vendor archives directly into the project.
"""
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import tarfile
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parent.parent
CACHE = Path(os.environ.get("HOTCOCO_DOWNLOADS", ROOT / ".gradle" / "downloads"))
OUTPUT = ROOT / "build" / "linux"
PACKAGES = json.loads((ROOT / "tools/linux-packages.json").read_text(encoding="utf-8"))


def download(name):
    url, expected = PACKAGES[name]
    path = CACHE / url.rsplit("/", 1)[1]
    if not path.exists():
        tmp = path.with_suffix(".partial")
        print("Downloading", url, flush=True)
        with urllib.request.urlopen(url, timeout=120) as response, tmp.open("wb") as result:
            shutil.copyfileobj(response, result)
        if hashlib.sha256(tmp.read_bytes()).hexdigest() != expected:
            raise ValueError("Unexpected package checksum: " + name)
        tmp.replace(path)
    if hashlib.sha256(path.read_bytes()).hexdigest() != expected:
        raise ValueError("Unexpected package checksum: " + str(path))
    return path


def deb(name):
    # Debian packages are ar archives with a data.tar member.
    data = download(name).read_bytes()
    if not data.startswith(b"!<arch>\n"):
        raise ValueError(name)
    start = 8
    while start + 60 <= len(data):
        size = int(data[start+48:start+58])
        end = start + 60 + size
        if data[start:start+9] == b"data.tar.":
            return tarfile.open(fileobj=io.BytesIO(data[start+60:end]), mode="r:*")
        start = end + size % 2
    raise ValueError("No data archive: " + name)


def include(package, names, files):
    with deb(package) as archive:
        for source, target in names.items():
            files[target] = archive.extractfile("./" + source).read()
        notice = "./usr/share/doc/" + package + "/copyright"
        files["licenses/" + package + ".txt"] = archive.extractfile(notice).read()


def mysql():
    files = {}
    with tarfile.open(download("mysql"), "r:xz") as archive:
        for member in archive:
            name = member.name.partition("/")[2]
            if not member.isfile():
                continue
            if (name in {"LICENSE", "README", "bin/mysqld", "share/english/errmsg.sys",
                         "lib/plugin/component_reference_cache.so",
                         "lib/private/libssl.so.3", "lib/private/libcrypto.so.3"}
                    or name.startswith(("lib/private/libabsl_", "lib/private/libprotobuf-lite.",
                                        "lib/private/icudt", "share/charsets/"))):
                files[name] = archive.extractfile(member).read()
    include("libaio1", {"usr/lib/x86_64-linux-gnu/libaio.so.1.0.2": "lib/private/libaio.so.1"}, files)
    include("libnuma1", {"usr/lib/x86_64-linux-gnu/libnuma.so.1.0.0": "lib/private/libnuma.so.1"}, files)
    if not {"LICENSE", "bin/mysqld", "share/english/errmsg.sys",
            "lib/plugin/component_reference_cache.so"}.issubset(files):
        raise ValueError("MySQL package layout changed")
    return files


def redis():
    # The server executable is a symlink to the multi-call binary in redis-tools.
    with deb("redis-server") as archive:
        link = archive.getmember("./usr/bin/redis-server")
        if not link.issym() or link.linkname != "redis-check-rdb":
            raise ValueError("Unexpected Redis binary")
    files = {}
    include("redis-tools", {"usr/bin/redis-check-rdb": "bin/redis-server"}, files)
    libraries = {
        "libsystemd0": ["libsystemd.so.0"], "libcap2": ["libcap.so.2"],
        "libgcrypt20": ["libgcrypt.so.20"], "libgpg-error0": ["libgpg-error.so.0"],
        "liblzma5": ["liblzma.so.5"], "liblz4-1": ["liblz4.so.1"],
        "libzstd1": ["libzstd.so.1"], "libssl3": ["libcrypto.so.3", "libssl.so.3"],
    }
    for package, sonames in libraries.items():
        with deb(package) as archive:
            selected = {}
            for soname in sonames:
                found, = [m.name for m in archive if m.isfile() and Path(m.name).name.startswith(soname)]
                selected[found.removeprefix("./")] = "lib/private/" + soname
        include(package, selected, files)
    return files


def pack(name, files):
    manifest = []
    with zipfile.ZipFile(OUTPUT / (name + ".zip"), "w") as archive:
        for path, content in sorted(files.items()):
            if path.startswith("/") or ".." in Path(path).parts or "\\" in path:
                raise ValueError(path)
            entry = zipfile.ZipInfo(path, (2026, 1, 1, 0, 0, 0))
            entry.create_system = 3
            archive.writestr(entry, content, compress_type=zipfile.ZIP_DEFLATED, compresslevel=6)
            manifest.append(hashlib.sha256(content).hexdigest() + " " + path)
    (OUTPUT / (name + ".sha256")).write_bytes(("\n".join(manifest) + "\n").encode())
    print(name, len(files), "files", sum(map(len, files.values())), "bytes")


if __name__ == "__main__":
    CACHE.mkdir(parents=True, exist_ok=True)
    OUTPUT.mkdir(parents=True, exist_ok=True)
    pack("mysql", mysql())
    pack("redis", redis())
